package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "character_cards",
    indices = [
        Index(value = ["updated_at", "id"]),
    ],
)
data class CharacterCardEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    @ColumnInfo(name = "description_short")
    val descriptionShort: String = "",
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String? = null,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    @ColumnInfo(name = "first_message")
    val firstMessage: String = "",
    @ColumnInfo(name = "alternate_greetings_json")
    val alternateGreetingsJson: String = "[]",
    @ColumnInfo(name = "message_examples")
    val messageExamples: String = "",
    @ColumnInfo(name = "system_prompt")
    val systemPrompt: String = "",
    @ColumnInfo(name = "post_history_instructions")
    val postHistoryInstructions: String = "",
    @ColumnInfo(name = "secret_notes")
    val secretNotes: String = "",
    @ColumnInfo(name = "tags_json")
    val tagsJson: String = "[]",
    @ColumnInfo(name = "model_id")
    val modelId: String? = null,
    @ColumnInfo(name = "sampling_json")
    val samplingJson: String? = null,
    @ColumnInfo(name = "speech_model_id")
    val speechModelId: String? = null,
    @ColumnInfo(name = "voice_id")
    val voiceId: String? = null,
    @ColumnInfo(name = "raw_extensions_json")
    val rawExtensionsJson: String = "{}",
    @ColumnInfo(name = "raw_spec_json")
    val rawSpecJson: String = "{}",
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
