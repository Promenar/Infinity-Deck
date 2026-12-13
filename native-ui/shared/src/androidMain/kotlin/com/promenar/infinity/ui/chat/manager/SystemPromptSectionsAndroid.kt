package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.SkillStatus

internal fun DiscoveredSkill.toSkillPromptEntry() = SkillPromptEntry(
    id, name, scope.name.lowercase(), scope.ordinal, status == SkillStatus.ENABLED,
    description, shortDescription, virtualDir, allowImplicitInvocation,
)

internal actual fun platformSkillPromptEntry(candidate: Any): SkillPromptEntry? =
    (candidate as? DiscoveredSkill)?.toSkillPromptEntry()
