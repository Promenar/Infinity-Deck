package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.store.OutboundMutationNormalizer

/**
 * Infinity Deck 专属遗留同步变更规范化器：
 * 将旧版会话私有根字段（`workspace_root_uuid`）及不可跨端移植的本机外部工作区（`shared` / `linux_home`）
 * 从通用 `:core-lan-sync` 操作日志引擎中解耦注入。
 */
internal object DeckOutboundMutationNormalizer : OutboundMutationNormalizer {
    override fun isValidLocalCommit(mutation: Mutation): Boolean =
        (mutation.domain != SyncDomain.SESSION || mutation.recordKey != LEGACY_SESSION_ROOT_COLUMN) &&
            !mutation.isLegacyExternalWorkspace()

    override fun isIgnoredLegacyRecord(mutation: Mutation): Boolean =
        mutation.domain == SyncDomain.SESSION && mutation.recordKey == LEGACY_SESSION_ROOT_COLUMN

    override fun normalizeAccepted(mutation: Mutation): Mutation? =
        mutation.withoutLegacySessionRoot()

    override fun normalizeOutbound(mutation: Mutation): Mutation? =
        mutation.toPortableOutbound()

    override val ignoredBaselineRecordKeys: Set<Pair<SyncDomain, String>> =
        setOf(SyncDomain.SESSION to LEGACY_SESSION_ROOT_COLUMN)

    override val baselineFilterDomains: Set<SyncDomain> =
        setOf(SyncDomain.WORKSPACE)
}
