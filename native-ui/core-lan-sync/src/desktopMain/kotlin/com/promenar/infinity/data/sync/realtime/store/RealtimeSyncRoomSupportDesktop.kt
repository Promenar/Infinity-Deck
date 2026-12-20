package com.promenar.infinity.data.sync.realtime.store

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteStatement
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job

/**
 * Desktop 侧 Room 2.8 的 `useWriterConnection` 会切入 `RoomDatabase.coroutineScope`（含独立 `SupervisorJob`），
 * 此处通过挂在调用方 `Job` 下的桥接 `Job` 实时转发取消信号，保证取消时立即中断事务、回滚写入并释放写连接。
 */
actual suspend fun <T> RoomDatabase.runRealtimeSyncTransaction(block: suspend () -> T): T {
    val callerJob = coroutineContext[Job]
    callerJob?.ensureActive()
    return useWriterConnection { transactor ->
        transactor.immediateTransaction {
            coroutineScope {
                val txJob = coroutineContext.job
                val cancelBridge = callerJob?.let { Job(parent = it) }
                val registration = cancelBridge?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        val cancellation = cause as? CancellationException
                            ?: CancellationException("事务调用方协程已取消", cause)
                        txJob.cancel(cancellation)
                    }
                }
                try {
                    callerJob?.ensureActive()
                    block()
                } finally {
                    registration?.dispose()
                    cancelBridge?.complete()
                }
            }
        }
    }
}

actual suspend fun <T> RoomDatabase.withRealtimeSyncReadSql(
    sql: String,
    args: Array<out Any?>,
    block: (SyncSqlReadRows) -> T,
): T = useReaderConnection { connection ->
    connection.usePrepared(sql) { statement ->
        statement.bindSyncSqlArguments(args)
        block(DesktopSyncSqlReadRows(statement))
    }
}

internal fun SQLiteStatement.bindSyncSqlArguments(args: Array<out Any?>) {
    args.forEachIndexed { offset, value ->
        val index = offset + 1
        when (value) {
            null -> bindNull(index)
            is String -> bindText(index, value)
            is Boolean -> bindLong(index, if (value) 1L else 0L)
            is ByteArray -> bindBlob(index, value)
            is Float, is Double -> bindDouble(index, (value as Number).toDouble())
            is Number -> bindLong(index, value.toLong())
            else -> error("不支持的数据库参数类型")
        }
    }
}

private const val SQLITE_FLOAT = 2

internal class DesktopSyncSqlReadRows(private val statement: SQLiteStatement) : SyncSqlReadRows {
    override fun step(): Boolean = statement.step()
    override fun isNull(index: Int): Boolean = statement.isNull(index)
    override fun getInt(index: Int): Int = statement.getLong(index).toInt()
    override fun getLong(index: Int): Long = statement.getLong(index)
    override fun getBlob(index: Int): ByteArray = statement.getBlob(index)
    override fun getNullableString(index: Int): String? = when {
        statement.isNull(index) -> null
        statement.getColumnType(index) == SQLITE_FLOAT -> cursorWindowRealText(statement.getDouble(index))
        else -> statement.getText(index)
    }
}

private fun cursorWindowRealText(value: Double): String {
    if (!value.isFinite()) return if (value > 0) "inf" else if (value < 0) "-inf" else "nan"
    if (value == 0.0) return if (value.toRawBits() < 0) "-0" else "0"
    val rounded = BigDecimal(value).round(MathContext(6, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    val exponent = rounded.precision() - rounded.scale() - 1
    if (exponent in -4..5) return rounded.toPlainString()
    val sign = if (exponent < 0) "-" else "+"
    val magnitude = abs(exponent).toString().padStart(2, '0')
    return rounded.movePointLeft(exponent).toPlainString() + "e" + sign + magnitude
}
