package com.promenar.infinity.data.local.db

internal const val INFINITY_SCHEMA_V43_IDENTITY_HASH = "29bfab0f555385dc53cae304d89a6ba9"

/** 场景库和房间场景快照独立保存，画室与活动场景引用允许为空。 */
val MIGRATION_42_43 = sqlMigration(42, 43) { db ->
    applyStoryStudioSchema(
        execSql = db::execSql,
        columnExists = db::columnExists,
    )
}

/** 迁移与恢复探测可复用同一份增量 DDL。 */
internal fun applyStoryStudioSchema(
    execSql: (String) -> Unit,
    columnExists: (table: String, column: String) -> Boolean = { _, _ -> false },
) {
    execSql("""
        CREATE TABLE IF NOT EXISTS `story_scene_assets` (
            `id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL,
            `atmosphere` TEXT NOT NULL, `tags_json` TEXT NOT NULL, `linked_lorebook_id` TEXT,
            `manifest_json` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`id`),
            FOREIGN KEY(`linked_lorebook_id`) REFERENCES `lorebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
        )
    """.trimIndent())
    execSql("CREATE INDEX IF NOT EXISTS `index_story_scene_assets_linked_lorebook_id` ON `story_scene_assets` (`linked_lorebook_id`)")
    execSql("""
        CREATE TABLE IF NOT EXISTS `session_scene_assets` (
            `id` TEXT NOT NULL, `session_id` TEXT NOT NULL, `source_scene_id` TEXT,
            `name` TEXT NOT NULL, `description` TEXT NOT NULL, `atmosphere` TEXT NOT NULL,
            `manifest_json` TEXT NOT NULL, `sort_index` INTEGER NOT NULL,
            `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`id`),
            FOREIGN KEY(`session_id`) REFERENCES `story_rooms`(`session_id`) ON UPDATE NO ACTION ON DELETE CASCADE,
            FOREIGN KEY(`source_scene_id`) REFERENCES `story_scene_assets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
        )
    """.trimIndent())
    execSql("CREATE INDEX IF NOT EXISTS `index_session_scene_assets_session_id` ON `session_scene_assets` (`session_id`)")
    execSql("CREATE INDEX IF NOT EXISTS `index_session_scene_assets_source_scene_id` ON `session_scene_assets` (`source_scene_id`)")
    execSql("CREATE INDEX IF NOT EXISTS `index_session_scene_assets_session_id_sort_index` ON `session_scene_assets` (`session_id`, `sort_index`)")
    if (!columnExists("story_rooms", "studio_session_id")) {
        execSql("ALTER TABLE `story_rooms` ADD COLUMN `studio_session_id` TEXT")
    }
    if (!columnExists("story_rooms", "active_scene_binding_id")) {
        execSql("ALTER TABLE `story_rooms` ADD COLUMN `active_scene_binding_id` TEXT")
    }
    execSql("CREATE INDEX IF NOT EXISTS `index_story_rooms_studio_session_id` ON `story_rooms` (`studio_session_id`)")
    execSql("CREATE INDEX IF NOT EXISTS `index_story_rooms_active_scene_binding_id` ON `story_rooms` (`active_scene_binding_id`)")
}
