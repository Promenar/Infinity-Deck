package com.promenar.infinity.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal const val INFINITY_SCHEMA_V40_IDENTITY_HASH = "abe1ee31a3b22cd8e10b21836384e325"

/** 共享表只追加可空列，保留消息树与所有旧数据的 rowid。 */
val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        applyStorySchema(db::execSQL)
    }
}

/** 恢复探测在隔离的空库里复用同一份 DDL 推导 v40 增量合同。 */
internal fun applyStorySchema(execSql: (String) -> Unit) {
    storyTableStatements.forEach(execSql)
    storySharedColumns.forEach { (table, name, declaration) ->
        execSql("ALTER TABLE `$table` ADD COLUMN `$name` $declaration")
    }
    storySharedIndices.forEach(execSql)
}

internal val storySharedColumns = listOf(
    Triple("sessions", "session_mode", "TEXT"),
    Triple("messages", "story_author_kind", "TEXT"),
    Triple("messages", "story_participant_id", "TEXT REFERENCES `session_participants`(`id`)"),
    Triple("messages", "visible_to_json", "TEXT"),
)

private val storySharedIndices = listOf(
    "CREATE INDEX IF NOT EXISTS `index_sessions_session_mode_updated_at` ON `sessions` (`session_mode`, `updated_at`)",
    "CREATE INDEX IF NOT EXISTS `index_messages_story_participant_id` ON `messages` (`story_participant_id`)",
)

private val storyTableStatements = listOf(
    """CREATE TABLE IF NOT EXISTS `character_cards` (
        `id` TEXT NOT NULL,
        `name` TEXT NOT NULL,
        `description_short` TEXT NOT NULL,
        `avatar_path` TEXT,
        `description` TEXT NOT NULL,
        `personality` TEXT NOT NULL,
        `scenario` TEXT NOT NULL,
        `first_message` TEXT NOT NULL,
        `alternate_greetings_json` TEXT NOT NULL,
        `message_examples` TEXT NOT NULL,
        `system_prompt` TEXT NOT NULL,
        `post_history_instructions` TEXT NOT NULL,
        `secret_notes` TEXT NOT NULL,
        `tags_json` TEXT NOT NULL,
        `model_id` TEXT,
        `sampling_json` TEXT,
        `speech_model_id` TEXT,
        `voice_id` TEXT,
        `raw_extensions_json` TEXT NOT NULL,
        `raw_spec_json` TEXT NOT NULL,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`)
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_character_cards_updated_at_id` ON `character_cards` (`updated_at`, `id`)",
    """CREATE TABLE IF NOT EXISTS `player_personas` (
        `id` TEXT NOT NULL,
        `name` TEXT NOT NULL,
        `avatar_path` TEXT,
        `description` TEXT NOT NULL,
        `secret_notes` TEXT NOT NULL,
        `default_slot` INTEGER,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`)
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_player_personas_default_slot` ON `player_personas` (`default_slot`)",
    """CREATE TABLE IF NOT EXISTS `lorebooks` (
        `id` TEXT NOT NULL,
        `name` TEXT NOT NULL,
        `description` TEXT NOT NULL,
        `scan_depth` INTEGER NOT NULL DEFAULT 20,
        `semantic_enabled` INTEGER NOT NULL DEFAULT 0,
        `semantic_token_budget` INTEGER NOT NULL DEFAULT 0,
        `raw_extensions_json` TEXT NOT NULL,
        `raw_spec_json` TEXT NOT NULL,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`)
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_lorebooks_updated_at_id` ON `lorebooks` (`updated_at`, `id`)",
    """CREATE TABLE IF NOT EXISTS `lorebook_entries` (
        `id` TEXT NOT NULL,
        `lorebook_id` TEXT NOT NULL,
        `name` TEXT NOT NULL,
        `content` TEXT NOT NULL,
        `enabled` INTEGER NOT NULL DEFAULT 1,
        `constant` INTEGER NOT NULL DEFAULT 0,
        `selective` INTEGER NOT NULL DEFAULT 0,
        `secondary_logic` TEXT NOT NULL DEFAULT 'AND_ANY',
        `primary_keys_json` TEXT NOT NULL,
        `secondary_keys_json` TEXT NOT NULL,
        `match_options_json` TEXT NOT NULL,
        `scan_depth` INTEGER,
        `priority` INTEGER NOT NULL DEFAULT 0,
        `insertion_order` INTEGER NOT NULL DEFAULT 0,
        `insertion_position` TEXT NOT NULL DEFAULT 'BEFORE_HISTORY',
        `visible_roles_json` TEXT,
        `raw_extensions_json` TEXT NOT NULL,
        `raw_spec_json` TEXT NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`lorebook_id`) REFERENCES `lorebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_lorebook_entries_lorebook_id_enabled_priority_insertion_order_id` ON `lorebook_entries` (`lorebook_id`, `enabled`, `priority`, `insertion_order`, `id`)",
    """CREATE TABLE IF NOT EXISTS `session_participants` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `kind` TEXT NOT NULL,
        `character_card_id` TEXT,
        `source_agent_id` TEXT,
        `display_name` TEXT NOT NULL,
        `avatar_path` TEXT,
        `character_snapshot_json` TEXT NOT NULL,
        `secret_notes` TEXT NOT NULL,
        `prompt_override` TEXT,
        `model_id` TEXT,
        `sampling_json` TEXT,
        `speech_model_id` TEXT,
        `voice_id` TEXT,
        `presence` TEXT NOT NULL,
        `sort_index` INTEGER NOT NULL,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(`character_card_id`) REFERENCES `character_cards`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
        FOREIGN KEY(`source_agent_id`) REFERENCES `agents`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_session_participants_session_id_presence_sort_index_id` ON `session_participants` (`session_id`, `presence`, `sort_index`, `id`)",
    "CREATE INDEX IF NOT EXISTS `index_session_participants_character_card_id` ON `session_participants` (`character_card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_session_participants_source_agent_id` ON `session_participants` (`source_agent_id`)",
    """CREATE TABLE IF NOT EXISTS `story_rooms` (
        `session_id` TEXT NOT NULL,
        `source_player_persona_id` TEXT,
        `player_avatar_path` TEXT,
        `player_snapshot_json` TEXT NOT NULL,
        `perspective_mode` TEXT NOT NULL,
        `spoiler_locked` INTEGER NOT NULL DEFAULT 0,
        `concluded_at` INTEGER,
        `unlocked_at` INTEGER,
        `scheduling_mode` TEXT NOT NULL,
        `max_auto_replies` INTEGER NOT NULL DEFAULT 3,
        `allow_backstage_actions` INTEGER NOT NULL DEFAULT 0,
        `allow_self_state_write` INTEGER NOT NULL DEFAULT 0,
        `active_head_message_id` TEXT,
        `head_revision` INTEGER NOT NULL DEFAULT 0,
        `policy_revision` INTEGER NOT NULL DEFAULT 0,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`session_id`),
        FOREIGN KEY(`session_id`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(`source_player_persona_id`) REFERENCES `player_personas`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_story_rooms_source_player_persona_id` ON `story_rooms` (`source_player_persona_id`)",
    "CREATE INDEX IF NOT EXISTS `index_story_rooms_active_head_message_id` ON `story_rooms` (`active_head_message_id`)",
    """CREATE TABLE IF NOT EXISTS `session_lorebooks` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `source_lorebook_id` TEXT,
        `sort_index` INTEGER NOT NULL,
        `binding_revision` INTEGER NOT NULL DEFAULT 1,
        `book_snapshot_json` TEXT NOT NULL,
        `entry_acl_map_json` TEXT NOT NULL,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`) REFERENCES `story_rooms`(`session_id`) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(`source_lorebook_id`) REFERENCES `lorebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
    )""".trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_session_lorebooks_session_id_sort_index_id` ON `session_lorebooks` (`session_id`, `sort_index`, `id`)",
    "CREATE INDEX IF NOT EXISTS `index_session_lorebooks_source_lorebook_id` ON `session_lorebooks` (`source_lorebook_id`)",
    """CREATE TABLE IF NOT EXISTS `story_lore_embeddings` (
        `binding_id` TEXT NOT NULL,
        `binding_revision` INTEGER NOT NULL,
        `entry_id` TEXT NOT NULL,
        `embedding_model_key` TEXT NOT NULL,
        `embedding` BLOB NOT NULL,
        `created_at` INTEGER NOT NULL,
        PRIMARY KEY(`binding_id`, `binding_revision`, `entry_id`, `embedding_model_key`),
        FOREIGN KEY(`binding_id`) REFERENCES `session_lorebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    """CREATE TABLE IF NOT EXISTS `story_runs` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `request_key` TEXT NOT NULL,
        `request_json` TEXT NOT NULL,
        `kind` TEXT NOT NULL,
        `status` TEXT NOT NULL,
        `active_slot` TEXT,
        `owner_token` TEXT,
        `fence` INTEGER NOT NULL DEFAULT 0,
        `expected_head_revision` INTEGER NOT NULL,
        `expected_policy_revision` INTEGER NOT NULL,
        `base_message_id` TEXT,
        `target_message_id` TEXT,
        `checkpoint_json` TEXT NOT NULL,
        `committed_steps` INTEGER NOT NULL DEFAULT 0,
        `created_at` INTEGER NOT NULL,
        `updated_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`) REFERENCES `story_rooms`(`session_id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_runs_session_id_request_key` ON `story_runs` (`session_id`, `request_key`)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_runs_active_slot` ON `story_runs` (`active_slot`)",
    "CREATE INDEX IF NOT EXISTS `index_story_runs_session_id_status_updated_at` ON `story_runs` (`session_id`, `status`, `updated_at`)",
    """CREATE TABLE IF NOT EXISTS `story_turn_commits` (
        `message_id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `run_id` TEXT,
        `step_index` INTEGER,
        `speech_model_id` TEXT,
        `voice_id` TEXT,
        `created_at` INTEGER NOT NULL,
        PRIMARY KEY(`message_id`),
        FOREIGN KEY(`run_id`) REFERENCES `story_runs`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
        FOREIGN KEY(`session_id`, `message_id`) REFERENCES `messages`(`session_id`, `id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_turn_commits_run_id_step_index` ON `story_turn_commits` (`run_id`, `step_index`)",
    "CREATE INDEX IF NOT EXISTS `index_story_turn_commits_session_id_message_id` ON `story_turn_commits` (`session_id`, `message_id`)",
    "CREATE INDEX IF NOT EXISTS `index_story_turn_commits_run_id` ON `story_turn_commits` (`run_id`)",
    """CREATE TABLE IF NOT EXISTS `story_state_board_versions` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `anchor_message_id` TEXT NOT NULL,
        `source` TEXT NOT NULL,
        `snapshot_json` TEXT NOT NULL,
        `created_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`, `anchor_message_id`) REFERENCES `messages`(`session_id`, `id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_state_board_versions_session_id_anchor_message_id` ON `story_state_board_versions` (`session_id`, `anchor_message_id`)",
    """CREATE TABLE IF NOT EXISTS `story_dice_rolls` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `anchor_message_id` TEXT NOT NULL,
        `call_key` TEXT NOT NULL,
        `actor_kind` TEXT NOT NULL,
        `participant_id` TEXT,
        `input_json` TEXT NOT NULL,
        `result_json` TEXT NOT NULL,
        `visible_to_json` TEXT,
        `created_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`, `anchor_message_id`) REFERENCES `messages`(`session_id`, `id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_dice_rolls_session_id_anchor_message_id_call_key` ON `story_dice_rolls` (`session_id`, `anchor_message_id`, `call_key`)",
    "CREATE INDEX IF NOT EXISTS `index_story_dice_rolls_participant_id` ON `story_dice_rolls` (`participant_id`)",
    """CREATE TABLE IF NOT EXISTS `story_artifacts` (
        `id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `anchor_message_id` TEXT NOT NULL,
        `kind` TEXT NOT NULL,
        `scope_key` TEXT NOT NULL,
        `item_key` TEXT NOT NULL,
        `visible_to_json` TEXT,
        `payload_json` TEXT NOT NULL,
        `embedding` BLOB,
        `embedding_model_key` TEXT,
        `created_at` INTEGER NOT NULL,
        PRIMARY KEY(`id`),
        FOREIGN KEY(`session_id`, `anchor_message_id`) REFERENCES `messages`(`session_id`, `id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_artifacts_session_id_kind_anchor_message_id_scope_key_item_key` ON `story_artifacts` (`session_id`, `kind`, `anchor_message_id`, `scope_key`, `item_key`)",
    "CREATE INDEX IF NOT EXISTS `index_story_artifacts_session_id_kind_created_at_id` ON `story_artifacts` (`session_id`, `kind`, `created_at`, `id`)",
    """CREATE TABLE IF NOT EXISTS `story_artifact_sources` (
        `artifact_id` TEXT NOT NULL,
        `session_id` TEXT NOT NULL,
        `message_id` TEXT NOT NULL,
        `ordinal` INTEGER NOT NULL,
        PRIMARY KEY(`artifact_id`, `message_id`),
        FOREIGN KEY(`artifact_id`) REFERENCES `story_artifacts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(`session_id`, `message_id`) REFERENCES `messages`(`session_id`, `id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )""".trimIndent(),
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_story_artifact_sources_artifact_id_ordinal` ON `story_artifact_sources` (`artifact_id`, `ordinal`)",
    "CREATE INDEX IF NOT EXISTS `index_story_artifact_sources_session_id_message_id` ON `story_artifact_sources` (`session_id`, `message_id`)",
)
