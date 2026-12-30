package com.promenar.infinity.data.local.db


/** v27 → v28：用户级长期记忆仅记录来源，不与会话或消息级联。 */
val MIGRATION_27_28 = sqlMigration(27, 28) { db ->
    db.execSql("""CREATE TABLE IF NOT EXISTS `long_term_memories` (
            `id` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL,
            `source_agent_id` TEXT, `source_session_id` TEXT, `source_message_id` TEXT,
            `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`)
        )""".trimIndent())
    db.execSql("CREATE INDEX IF NOT EXISTS `index_long_term_memories_updated_at` ON `long_term_memories` (`updated_at`)")
}

internal const val INFINITY_SCHEMA_V44_IDENTITY_HASH = "3e01584fe2894273da52b9c0d8216825"

/** 历史记忆保持启用，停用仅影响助手可见性。 */
val MIGRATION_43_44 = sqlMigration(43, 44) { db ->
    db.execSql("ALTER TABLE long_term_memories ADD COLUMN paused INTEGER NOT NULL DEFAULT 0")
}
