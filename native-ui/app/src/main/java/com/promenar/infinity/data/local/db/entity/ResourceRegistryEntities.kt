package com.promenar.infinity.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "resources", primaryKeys = ["scheme", "resource_id"])
data class ResourceEntity(
    val scheme: String,
    @ColumnInfo(name = "resource_id") val resourceId: String,
    @ColumnInfo(name = "source_type") val sourceType: String,
    val locator: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "availability_state") val availabilityState: String,
    val generation: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "resource_legacy_refs", primaryKeys = ["legacy_table", "legacy_id"])
data class ResourceLegacyRefEntity(
    @ColumnInfo(name = "legacy_table") val legacyTable: String,
    @ColumnInfo(name = "legacy_id") val legacyId: String,
    @ColumnInfo(name = "canonical_scheme") val canonicalScheme: String,
    @ColumnInfo(name = "canonical_resource_id") val canonicalResourceId: String,
)

@Entity(
    tableName = "resource_source_claims",
    primaryKeys = ["canonical_scheme", "canonical_resource_id"],
    indices = [Index(value = ["provider_namespace", "verified_key"], unique = true)],
)
data class ResourceSourceClaimEntity(
    @ColumnInfo(name = "provider_namespace") val providerNamespace: String,
    @ColumnInfo(name = "verified_key") val verifiedKey: String,
    @ColumnInfo(name = "canonical_scheme") val canonicalScheme: String,
    @ColumnInfo(name = "canonical_resource_id") val canonicalResourceId: String,
    @ColumnInfo(name = "verified_at") val verifiedAt: Long,
)

@Entity(tableName = "session_resource_bindings", primaryKeys = ["session_id", "slot"])
data class SessionResourceBindingEntity(
    @ColumnInfo(name = "session_id") val sessionId: String,
    val slot: String,
    @ColumnInfo(name = "canonical_scheme") val canonicalScheme: String,
    @ColumnInfo(name = "canonical_resource_id") val canonicalResourceId: String,
    val role: String,
    @ColumnInfo(name = "access_mode") val accessMode: String,
    val alias: String,
    @ColumnInfo(name = "grant_epoch") val grantEpoch: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "resource_file_ops", indices = [Index(value = ["session_id"], unique = true)])
data class ResourceFileOpEntity(
    @PrimaryKey @ColumnInfo(name = "operation_id") val operationId: String,
    @ColumnInfo(name = "op_type") val opType: String,
    val phase: String,
    @ColumnInfo(name = "source_uri") val sourceUri: String,
    @ColumnInfo(name = "target_uri") val targetUri: String,
    @ColumnInfo(name = "session_id") val sessionId: String?,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
