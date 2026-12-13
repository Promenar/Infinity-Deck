package com.promenar.infinity.data.agent

import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.preset_agent_default_name
import com.promenar.infinity.resources.preset_agent_default_desc
import com.promenar.infinity.resources.preset_agent_coder_name
import com.promenar.infinity.resources.preset_agent_coder_desc
import com.promenar.infinity.resources.preset_agent_writer_name
import com.promenar.infinity.resources.preset_agent_writer_desc
import org.jetbrains.compose.resources.StringResource

/**
 * 预置 Agent 身份表：把稳定的预置 id 映射到本地化资源 key。
 *
 * 仅服务于「未定制」预置 Agent 的显示叠加层（见 [PresetAgentDisplay]）。
 * Room 同一行保存 name/description 原文与字段级定制标记，
 * 显示层仅在对应字段未定制时叠加当前 Locale 资源。
 */
object PresetAgents {
    /** 预置 Agent 的稳定 id 集合。 */
    val IDS: Set<String> = setOf("default", "coder", "writer")

    fun isPreset(id: String): Boolean = id in IDS

    /** 两端保存相同的稳定字段；本地化在实际显示时叠加。 */
    val defaults: List<Agent> by lazy {
        listOf(
            Agent("default", fallbackName("default"), fallbackDescription("default"),
                icon = "sym:all_inclusive", color = "#6366F1", isPinned = true),
            Agent("coder", fallbackName("coder"), fallbackDescription("coder"),
                systemPrompt = PresetAgentPrompts.forAgentId("coder"), icon = "sym:terminal", color = "#3B82F6"),
            Agent("writer", fallbackName("writer"), fallbackDescription("writer"),
                systemPrompt = PresetAgentPrompts.forAgentId("writer"), icon = "sym:ink_pen", color = "#10B981"),
        )
    }

    /** 与 Locale 无关的 Room 新装稳定 fallback；实际显示始终走当前 Activity 资源。 */
    fun fallbackName(id: String): String = when (id) {
        "default" -> "General Agent"
        "coder" -> "Coding Expert"
        "writer" -> "Creative Writer"
        else -> id
    }

    fun fallbackDescription(id: String): String = when (id) {
        "default" -> "General agent with streaming chat and knowledge retrieval"
        "coder" -> "Full-stack development and software architecture specialist"
        "writer" -> "Creative writing, translation, and editing specialist"
        else -> ""
    }

    fun nameResource(id: String): StringResource? = when (id) {
        "default" -> Res.string.preset_agent_default_name
        "coder" -> Res.string.preset_agent_coder_name
        "writer" -> Res.string.preset_agent_writer_name
        else -> null
    }

    fun descriptionResource(id: String): StringResource? = when (id) {
        "default" -> Res.string.preset_agent_default_desc
        "coder" -> Res.string.preset_agent_coder_desc
        "writer" -> Res.string.preset_agent_writer_desc
        else -> null
    }

    /** Android 旧显示层仍通过资源 ID 在当前 Locale 下取值。 */
    fun nameRes(id: String): Int = nameResource(id)?.let(::legacyPresetStringId) ?: 0
    fun descRes(id: String): Int = descriptionResource(id)?.let(::legacyPresetStringId) ?: 0
}

internal expect fun legacyPresetStringId(resource: StringResource): Int
