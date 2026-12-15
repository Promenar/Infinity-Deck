package com.promenar.infinity.onboarding

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import kotlinx.coroutines.flow.first

/**
 * 业务界面出现前结算已提交的恢复。向导发起的恢复使用持久化事务回执，
 * 完成后把向导所选语言写回设置。其它入口发起的恢复沿用备份语言。
 */
fun settleOnboardingRestore(
    store: OnboardingStateStore,
    committed: Boolean,
    persistLanguage: (String) -> Boolean,
): Boolean {
    val startedFromOnboarding = store.stagedRestoreTxId != null
    if (!store.settleRestore(committed)) return false
    if (startedFromOnboarding) store.state.value.languageCode?.let(persistLanguage)
    return true
}

/** 只有可信对端和已落盘的业务数据同时存在，实时同步才能完成引导。 */
internal suspend fun settleOnboardingFromRealtimeSync(
    store: OnboardingStateStore,
    database: InfinityDatabase,
    providerManager: ProviderManager,
): Boolean {
    if (store.state.value.step == OnboardingStep.COMPLETED) return false

    val hasUserData = providerManager.providers.value.any { it.protocolType != ProtocolType.Local } ||
        providerManager.providerModels.value.any { it.enabled } ||
        database.agentDao().getAll().any { it.id.isNotBlank() && !it.id.startsWith("__") && it.id != "system" } ||
        database.sessionDao().getAll().any {
            it.id != "__library__" && !it.id.startsWith("__") && it.agentId != "__system__" && it.agentId != "system"
        } ||
        database.storyRoomDao().observeRooms().first().isNotEmpty()
    if (!hasUserData) return false

    val hasTrustedPeer = database.realtimeSyncDao().observePairedPeers().first().any {
        it.state == PeerTrustState.ACTIVE.code || it.state == PeerTrustState.PAUSED.code
    }
    return hasTrustedPeer && store.settleRealtimeSync()
}

/** 启动时根据恢复后的数据库检查存量首聊检查点。 */
internal suspend fun settleStaleOnboardingFirstChat(
    store: OnboardingStateStore,
    database: InfinityDatabase,
): Boolean {
    val checkpoint = store.state.value
    if (checkpoint.step != OnboardingStep.FIRST_CHAT) return false

    val sessionId = checkpoint.sessionId
    val agentId = checkpoint.agentId
    val stale = sessionId.isNullOrBlank() || agentId.isNullOrBlank() ||
        !database.sessionDao().existsById(sessionId) ||
        database.agentDao().getById(agentId) == null ||
        database.messageDao().hasSuccessfulAssistantReply()
    return stale && store.completeStaleFirstChat()
}
