package com.promenar.infinity.data.local.db

/** 只读语句在调用方已有事务中读取同一快照，行读取器仅在 block 内有效。 */
internal expect suspend fun <R> InfinityDatabase.withReadSql(
    sql: String,
    args: Array<out Any?> = emptyArray(),
    block: (DatabaseReadRows) -> R,
): R

internal interface DatabaseReadRows {
    val columnCount: Int
    val columnNames: List<String>
    fun columnType(index: Int): com.promenar.infinity.data.backup.BackupSqlType
    fun getBlob(index: Int): ByteArray
    fun columnIndex(name: String): Int
    fun step(): Boolean
    fun isNull(index: Int): Boolean
    fun getNullableString(index: Int): String?
    fun getString(index: Int): String = checkNotNull(getNullableString(index)) { "数据库必填文本列为空" }
    fun getInt(index: Int): Int
    fun getLong(index: Int): Long
    fun getDouble(index: Int): Double
}

internal expect suspend fun InfinityDatabase.executeBoundSql(sql: String, args: Array<out Any?> = emptyArray())
