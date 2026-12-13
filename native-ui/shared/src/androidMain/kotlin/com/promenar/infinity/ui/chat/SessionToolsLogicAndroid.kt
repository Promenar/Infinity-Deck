package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.ui.skills.SkillCatalogUiState

/** 首次扫描完成前返回 null，摘要行暂不显示。 */
internal fun sessionSkillsSummary(state: SkillCatalogUiState): SessionSkillsSummary? {
    val snapshot = state.snapshot
    return sessionSkillsSummary(
        loading = state.loading,
        hasSnapshot = snapshot != null,
        enabledUserSkills = snapshot?.user?.count { it.status == SkillStatus.ENABLED } ?: 0,
        projectAvailable = state.projectAvailable,
        projectSkillsCount = snapshot?.project?.size ?: 0,
        workspaceName = snapshot?.workspace?.root?.name,
    )
}
