package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

@Entity(
    tableName = "story_lore_embeddings",
    primaryKeys = ["binding_id", "binding_revision", "entry_id", "embedding_model_key"],
    foreignKeys = [
        ForeignKey(
            entity = SessionLorebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["binding_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StoryLoreEmbeddingEntity(
    @ColumnInfo(name = "binding_id")
    val bindingId: String,
    @ColumnInfo(name = "binding_revision")
    val bindingRevision: Long,
    @ColumnInfo(name = "entry_id")
    val entryId: String,
    @ColumnInfo(name = "embedding_model_key")
    val embeddingModelKey: String,
    val embedding: ByteArray,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
