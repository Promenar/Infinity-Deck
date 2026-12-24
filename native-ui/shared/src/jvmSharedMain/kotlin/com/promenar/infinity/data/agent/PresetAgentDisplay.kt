package com.promenar.infinity.data.agent

import com.promenar.infinity.domain.model.Agent
import org.jetbrains.compose.resources.StringResource

/**
 * 预置 Agent 显示叠加层（纯函数，无 Android 依赖，可纯 JVM 单测）。
 *
 * 判别规则：
 * - 剧场助手的名称固定使用当前语言资源；
 * - 预置 id 且字段未定制 → [TextSource.Resource]（UI 按当前 Locale 实时资源化）；
 * - 字段已定制或非预置 → [TextSource.Literal]（显示 DB 原文，用户内容不被覆盖）。
 *
 * 真正的 `Context.getString(...` 求值放在 UI 层（`AgentHubScreen`），此处只决定数据来源，
 * 从而保持本对象可测性与 Compose 重组友好。
 */
object PresetAgentDisplay {

    sealed interface TextSource {
        data class Resource(val res: Int) : TextSource
        data class Literal(val value: String) : TextSource
    }

    data class Fields(val name: TextSource, val description: TextSource)

    fun nameResource(agent: Agent): StringResource? =
        PresetAgents.nameResource(agent.id).takeUnless {
            agent.nameCustomized && !PresetAgents.isTheaterAssistant(agent.id)
        }

    fun descriptionResource(agent: Agent): StringResource? =
        PresetAgents.descriptionResource(agent.id).takeUnless { agent.descriptionCustomized }

    fun resolve(agent: Agent): Fields = Fields(
        nameResource(agent)?.let { TextSource.Resource(legacyPresetStringId(it)) } ?: TextSource.Literal(agent.name),
        descriptionResource(agent)?.let { TextSource.Resource(legacyPresetStringId(it)) } ?: TextSource.Literal(agent.description),
    )
}
