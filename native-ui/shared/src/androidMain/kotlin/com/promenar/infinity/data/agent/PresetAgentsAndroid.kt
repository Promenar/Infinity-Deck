package com.promenar.infinity.data.agent

import android.content.Context
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.preset_agent_default_name
import com.promenar.infinity.resources.preset_agent_default_desc
import com.promenar.infinity.resources.preset_agent_coder_name
import com.promenar.infinity.resources.preset_agent_coder_desc
import com.promenar.infinity.resources.preset_agent_writer_name
import com.promenar.infinity.resources.preset_agent_writer_desc
import org.jetbrains.compose.resources.StringResource

internal actual fun legacyPresetStringId(resource: StringResource): Int = when (resource) {
    Res.string.preset_agent_default_name -> R.string.preset_agent_default_name
    Res.string.preset_agent_default_desc -> R.string.preset_agent_default_desc
    Res.string.preset_agent_coder_name -> R.string.preset_agent_coder_name
    Res.string.preset_agent_coder_desc -> R.string.preset_agent_coder_desc
    Res.string.preset_agent_writer_name -> R.string.preset_agent_writer_name
    Res.string.preset_agent_writer_desc -> R.string.preset_agent_writer_desc
    else -> 0
}

fun PresetAgents.name(context: Context, id: String): String =
    nameRes(id).takeIf { it != 0 }?.let { context.getString(it) } ?: fallbackName(id)

fun PresetAgents.description(context: Context, id: String): String =
    descRes(id).takeIf { it != 0 }?.let { context.getString(it) } ?: fallbackDescription(id)
