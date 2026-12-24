package com.promenar.infinity.data.agent

import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.preset_agent_default_name
import com.promenar.infinity.resources.preset_agent_default_desc
import com.promenar.infinity.resources.preset_agent_coder_name
import com.promenar.infinity.resources.preset_agent_coder_desc
import com.promenar.infinity.resources.preset_agent_theater_desc
import com.promenar.infinity.resources.preset_agent_theater_name
import com.promenar.infinity.resources.preset_agent_writer_name
import com.promenar.infinity.resources.preset_agent_writer_desc
import org.jetbrains.compose.resources.StringResource

/**
 * 预置 Agent 身份表：把稳定的预置 id 映射到本地化资源 key。
 *
 * Room 同一行保存 name/description 原文与字段级定制标记，
 * 显示层按 [PresetAgentDisplay] 使用当前语言资源。
 */
object PresetAgents {
    const val THEATER_ASSISTANT_ID = "theater_assistant"
    const val THEATER_ASSET_WORKSHOP_SESSION_ID = "theater_asset_workshop"

    /** 随新库初始化的预置智能体。 */
    val IDS: Set<String> = setOf("default", "coder", "writer")

    fun isTheaterAssistant(id: String?): Boolean = id == THEATER_ASSISTANT_ID
    fun isHiddenUntilActive(id: String?): Boolean = isTheaterAssistant(id)
    fun isUndeletable(id: String?): Boolean = isTheaterAssistant(id)
    fun isAgentModeLocked(id: String?): Boolean = isTheaterAssistant(id)
    fun isPreset(id: String): Boolean = id in IDS || isTheaterAssistant(id)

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
        THEATER_ASSISTANT_ID -> "Theater Assistant"
        else -> id
    }

    fun fallbackDescription(id: String): String = when (id) {
        "default" -> "General agent with streaming chat and knowledge retrieval"
        "coder" -> "Full-stack development and software architecture specialist"
        "writer" -> "Creative writing, translation, and editing specialist"
        THEATER_ASSISTANT_ID -> "Theater studio and asset collaborator"
        else -> ""
    }

    fun nameResource(id: String): StringResource? = when (id) {
        "default" -> Res.string.preset_agent_default_name
        "coder" -> Res.string.preset_agent_coder_name
        "writer" -> Res.string.preset_agent_writer_name
        THEATER_ASSISTANT_ID -> Res.string.preset_agent_theater_name
        else -> null
    }

    fun descriptionResource(id: String): StringResource? = when (id) {
        "default" -> Res.string.preset_agent_default_desc
        "coder" -> Res.string.preset_agent_coder_desc
        "writer" -> Res.string.preset_agent_writer_desc
        THEATER_ASSISTANT_ID -> Res.string.preset_agent_theater_desc
        else -> null
    }

    /** Android 旧显示层仍通过资源 ID 在当前 Locale 下取值。 */
    fun nameRes(id: String): Int = nameResource(id)?.let(::legacyPresetStringId) ?: 0
    fun descRes(id: String): Int = descriptionResource(id)?.let(::legacyPresetStringId) ?: 0
}

internal expect fun legacyPresetStringId(resource: StringResource): Int
