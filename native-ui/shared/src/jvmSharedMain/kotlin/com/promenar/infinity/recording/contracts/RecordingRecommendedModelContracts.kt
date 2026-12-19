package com.promenar.infinity.recording.contracts

import kotlinx.coroutines.flow.Flow

/** 录音选型和文本预算所需的只读模型目录字段。 */
public data class RecordingRecommendedModelEntry(
    val id: String,
    val displayName: String,
    val filename: String,
    val revision: String = "",
    val supportsChat: Boolean = false,
    val supportsRecordingOrganization: Boolean = true,
    val balanced: Boolean = false,
    val engineCompatible: Boolean = true,
    val recordingBatchCharBudget: Int? = null,
    val recordingOverviewCharBudget: Int? = null,
    val recordingMaxOutputTokens: Int? = null,
)

public fun interface RecordingRecommendedModelCatalog {
    fun entries(): List<RecordingRecommendedModelEntry>
}

/** 推荐录音模型的下载状态和操作。具体安装、校验及下载任务由宿主负责。 */
public interface RecordingModelDownloadPort {
    val manifest: RecordingRecommendedModelEntry
    val state: Flow<RecordingModelAssetState>
    fun installed(): Boolean
    fun start()
    fun pause()
}
