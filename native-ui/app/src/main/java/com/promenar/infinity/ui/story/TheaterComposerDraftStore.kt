package com.promenar.infinity.ui.story

import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class TheaterQueuedSyncActionDraft(
    val id: String,
    val channel: String,
    val content: String,
    val privateTargetIds: List<String> = emptyList(),
    val settleWorldEffects: Boolean = false,
    val expandIntent: Boolean = false,
)

@Serializable
internal data class TheaterComposerDraftSnapshot(
    val version: Int = CURRENT_VERSION,
    val draftText: String = "",
    val composerMode: String = TheaterComposerMode.PUBLIC.name,
    val privateTargetIds: List<String> = emptyList(),
    val settleWorldEffects: Boolean = false,
    val queuedSyncActions: List<TheaterQueuedSyncActionDraft> = emptyList(),
) {
    val isEmptyDefault: Boolean
        get() = draftText.isEmpty() &&
            composerMode == TheaterComposerMode.PUBLIC.name &&
            privateTargetIds.isEmpty() &&
            !settleWorldEffects &&
            queuedSyncActions.isEmpty()

    fun parsedMode(): TheaterComposerMode =
        TheaterComposerMode.entries.firstOrNull { it.name == composerMode } ?: TheaterComposerMode.PUBLIC

    fun parsedQueuedActions(): List<TheaterQueuedSyncAction> = queuedSyncActions.mapNotNull { item ->
        val channel = StorySyncActionChannel.entries.firstOrNull { it.name == item.channel }
            ?: StorySyncActionChannel.PUBLIC
        val content = if (channel == StorySyncActionChannel.NARRATOR) item.content else item.content.trim()
        if (content.isBlank()) return@mapNotNull null
        TheaterQueuedSyncAction(
            id = item.id,
            channel = channel,
            content = content,
            privateTargetIds = item.privateTargetIds.distinct(),
            settleWorldEffects = item.settleWorldEffects && channel == StorySyncActionChannel.PRIVATE,
            expandIntent = item.expandIntent && channel != StorySyncActionChannel.NARRATOR,
        )
    }

    companion object {
        const val CURRENT_VERSION = 1

        fun fromInputs(
            draftText: String,
            composerMode: TheaterComposerMode,
            privateTargetIds: Set<String>,
            settleWorldEffects: Boolean,
            queuedSyncActions: List<TheaterQueuedSyncAction>,
        ): TheaterComposerDraftSnapshot = TheaterComposerDraftSnapshot(
            version = CURRENT_VERSION,
            draftText = draftText,
            composerMode = composerMode.name,
            privateTargetIds = privateTargetIds.toList(),
            settleWorldEffects = settleWorldEffects && composerMode == TheaterComposerMode.PRIVATE,
            queuedSyncActions = queuedSyncActions.map { action ->
                TheaterQueuedSyncActionDraft(
                    id = action.id,
                    channel = action.channel.name,
                    content = action.content,
                    privateTargetIds = action.privateTargetIds,
                    settleWorldEffects = action.settleWorldEffects,
                    expandIntent = action.expandIntent,
                )
            },
        )
    }
}

/**
 * 剧场输入框与同步队列的进程级草稿镜像与 Room `sessions.draft` 编解码器。
 * 折叠屏开合重建 Activity 或切换单/双栏 ViewModelStoreOwner 时同步读取本镜像，零闪烁还原输入状态；
 * 冷重启后回退解码 `sessions.draft`，且落库不触碰 `sessions.updated_at` 以免打乱房间排序。
 */
internal class TheaterComposerDraftStore {
    private val cache = ConcurrentHashMap<String, TheaterComposerDraftSnapshot>()

    fun get(sessionId: String): TheaterComposerDraftSnapshot? = cache[sessionId]

    fun put(sessionId: String, snapshot: TheaterComposerDraftSnapshot) {
        if (snapshot.isEmptyDefault) {
            cache.remove(sessionId)
        } else {
            cache[sessionId] = snapshot
        }
    }

    fun clear(sessionId: String) {
        cache.remove(sessionId)
    }

    companion object {
        private val codec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encode(snapshot: TheaterComposerDraftSnapshot): String? {
            if (snapshot.isEmptyDefault) return null
            return codec.encodeToString(snapshot)
        }

        fun decode(raw: String?): TheaterComposerDraftSnapshot? {
            if (raw.isNullOrEmpty()) return null
            val trimmed = raw.trimStart()
            if (trimmed.startsWith("{")) {
                val parsed = runCatching { codec.decodeFromString<TheaterComposerDraftSnapshot>(raw) }.getOrNull()
                if (parsed != null) return parsed.takeUnless { it.isEmptyDefault }
            }
            return TheaterComposerDraftSnapshot(draftText = raw)
        }
    }
}
