package com.promenar.infinity.onboarding

import com.promenar.infinity.data.local.db.InfinityDatabase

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
