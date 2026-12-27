package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.workspace.LinuxSessionPaths
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class StoryStageMediaKind {
    @SerialName("image") IMAGE,
    @SerialName("video") VIDEO,
}

@Serializable
enum class StoryStageMediaPurpose {
    @SerialName("illustration") ILLUSTRATION,
    @SerialName("scene_backdrop") SCENE_BACKDROP,
}

@Serializable
enum class StoryStageMediaStatus {
    @SerialName("queued") QUEUED,
    @SerialName("running") RUNNING,
    @SerialName("waiting_approval") WAITING_APPROVAL,
    @SerialName("completed") COMPLETED,
    @SerialName("failed") FAILED,
    @SerialName("cancelled") CANCELLED,
}

@Serializable
data class StoryStageMediaPayload(
    val id: String,
    val kind: StoryStageMediaKind,
    val status: StoryStageMediaStatus,
    val prompt: String,
    val aspectRatio: String = "16:9",
    val durationSeconds: Int? = null,
    val studioSessionId: String,
    val studioMessageId: String? = null,
    val studioTaskId: String? = null,
    /** 位于画室会话工作区内的虚拟路径。 */
    val mediaPath: String? = null,
    /** 视频的可选封面工作区虚拟路径。 */
    val posterPath: String? = null,
    val mimeType: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val referenceLabels: List<String> = emptyList(),
    val sceneBindingId: String? = null,
    val participantIds: List<String> = emptyList(),
    val selected: Boolean = true,
    val errorMessage: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val purpose: StoryStageMediaPurpose = StoryStageMediaPurpose.ILLUSTRATION,
    val replaceActiveScene: Boolean = false,
    val targetSceneName: String? = null,
)

@Serializable
data class StoryMediaSuggestionPayload(
    val id: String,
    val kind: StoryStageMediaKind,
    val title: String,
    val prompt: String,
    val sceneBindingId: String? = null,
    val participantIds: List<String> = emptyList(),
    val dismissed: Boolean = false,
    val createdAt: Long = 0L,
    val purpose: StoryStageMediaPurpose = StoryStageMediaPurpose.ILLUSTRATION,
    val sceneName: String? = null,
)

/** 用户确认建议后，由画室任务把换景意图带入已有产物生命周期。 */
fun StoryStageMediaPayload.withSuggestionIntent(suggestion: StoryMediaSuggestionPayload): StoryStageMediaPayload =
    copy(
        purpose = suggestion.purpose,
        replaceActiveScene = suggestion.purpose == StoryStageMediaPurpose.SCENE_BACKDROP,
        targetSceneName = suggestion.sceneName,
    )

object StoryStageMediaCodec {
    fun encode(payload: StoryStageMediaPayload): String = storySnapshotJson.encodeToString(payload)
    fun decode(json: String): StoryStageMediaPayload? =
        runCatching {
            val payload = storySnapshotJson.decodeFromString<StoryStageMediaPayload>(json)
            payload.copy(
                mediaPath = payload.mediaPath?.let(LinuxSessionPaths::restoreMediaPath),
                posterPath = payload.posterPath?.let(LinuxSessionPaths::restoreMediaPath),
            )
        }.getOrNull()
}

object StoryMediaSuggestionCodec {
    fun encode(payload: StoryMediaSuggestionPayload): String = storySnapshotJson.encodeToString(payload)
    fun decode(json: String): StoryMediaSuggestionPayload? =
        runCatching { storySnapshotJson.decodeFromString<StoryMediaSuggestionPayload>(json) }.getOrNull()
}
