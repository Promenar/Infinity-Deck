package com.promenar.infinity.data.local.db

import com.promenar.infinity.data.backup.BackupSqlType
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteStatement
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

internal actual suspend fun <R> InfinityDatabase.withReadSql(
    sql: String,
    args: Array<out Any?>,
    block: (DatabaseReadRows) -> R,
): R = useReaderConnection { connection ->
    connection.usePrepared(sql) { statement ->
        statement.bindBackupSqlArguments(args)
        block(DesktopReadRows(statement))
    }
}

internal actual suspend fun InfinityDatabase.executeBoundSql(sql: String, args: Array<out Any?>) {
    useWriterConnection { connection ->
        connection.usePrepared(sql) { statement ->
            statement.bindBackupSqlArguments(args)
            statement.step()
        }
    }
}

internal fun SQLiteStatement.bindBackupSqlArguments(args: Array<out Any?>) {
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

private class DesktopReadRows(private val statement: SQLiteStatement) : DatabaseReadRows {
    override val columnNames: List<String> get() = (0 until columnCount).map(statement::getColumnName)
    override fun getBlob(index: Int): ByteArray = statement.getBlob(index)
    override fun columnType(index: Int): BackupSqlType = when (statement.getColumnType(index)) {
        1 -> BackupSqlType.INTEGER
        SQLITE_FLOAT -> BackupSqlType.FLOAT
        3 -> BackupSqlType.STRING
        4 -> BackupSqlType.BLOB
        5 -> BackupSqlType.NULL
        else -> error("未知的 SQLite 列类型")
    }
    override val columnCount: Int get() = statement.getColumnCount()
    override fun columnIndex(name: String): Int =
        (0 until columnCount).firstOrNull { statement.getColumnName(it) == name }
            ?: error("查询结果缺少列：$name")

    override fun step(): Boolean = statement.step()
    override fun isNull(index: Int): Boolean = statement.isNull(index)
    override fun getNullableString(index: Int): String? = when {
        statement.isNull(index) -> null
        statement.getColumnType(index) == SQLITE_FLOAT -> cursorWindowRealText(statement.getDouble(index))
        else -> statement.getText(index)
    }
    override fun getInt(index: Int): Int = statement.getLong(index).toInt()
    override fun getLong(index: Int): Long = statement.getLong(index)
    override fun getDouble(index: Int): Double = statement.getDouble(index)
}

/** Android CursorWindow 的实数文本使用 C 的 %g，快照指纹沿用该文本编码。 */
private fun cursorWindowRealText(value: Double): String {
    if (!value.isFinite()) return if (value > 0) "inf" else if (value < 0) "-inf" else "nan"
    if (value == 0.0) return if (value.toRawBits() < 0) "-0" else "0"
    val rounded = BigDecimal(value).round(MathContext(6, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    val exponent = rounded.precision() - rounded.scale() - 1
    if (exponent in -4..5) return rounded.toPlainString()
    val sign = if (exponent < 0) "-" else "+"
    val magnitude = kotlin.math.abs(exponent).toString().padStart(2, '0')
    return rounded.movePointLeft(exponent).toPlainString() + "e" + sign + magnitude
}
