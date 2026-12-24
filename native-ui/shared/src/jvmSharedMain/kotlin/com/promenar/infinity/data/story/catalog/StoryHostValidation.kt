package com.promenar.infinity.data.story.catalog

import kotlinx.serialization.json.JsonPrimitive

internal const val STORY_HOST_PROFILE_ERROR =
    "戏外主持人不支持自定义名称或人设，剧情中的“系统”或“GM”请作为普通角色配置"

internal fun StoryParticipantDraft.validateHost(path: String) {
    validateHost(
        path, name, present,
        "character_id" to (characterCardId != null),
        "source_agent_id" to (sourceAgentId != null),
        "save_to_library" to saveToLibrary,
        "avatar_path" to !avatarPath.isNullOrBlank(),
        "portrait_manifest" to (portraitManifest != null),
        "avatar_icon" to !avatarIcon.isNullOrBlank(),
        "avatar_color" to !avatarColor.isNullOrBlank(),
        "appearance" to (appearance.isNotBlank()),
        "speech_style" to (speechStyle.isNotBlank()),
        "mannerisms" to (mannerisms.isNotBlank()),
        "boundaries" to (boundaries.isNotBlank()),
        "description" to description.isNotBlank(),
        "personality" to personality.isNotBlank(),
        "scenario" to scenario.isNotBlank(),
        "message_examples" to messageExamples.isNotBlank(),
        "post_history_instructions" to postHistoryInstructions.isNotBlank(),
        "system_prompt" to prompt.isNotBlank(),
        "secret_notes" to secretNotes.isNotBlank(),
        "absence_note" to absenceNote.isNotBlank(),
    )
}

internal fun StoryParticipantPatch.validateHost(writeBackToLibrary: Boolean) {
    validateHost(
        "", displayName, present != false,
        "write_back_to_library" to writeBackToLibrary,
        "avatar_path" to (updateAvatarPath || !avatarPath.isNullOrBlank()),
        "room_portrait_override" to (updateRoomPortraitOverride || roomPortraitOverride != null),
        "room_portrait_override_label" to !roomPortraitOverrideLabel.isNullOrBlank(),
        "appearance" to (appearance?.isNotBlank() == true),
        "speech_style" to (speechStyle?.isNotBlank() == true),
        "mannerisms" to (mannerisms?.isNotBlank() == true),
        "boundaries" to (boundaries?.isNotBlank() == true),
        "description" to !description.isNullOrBlank(),
        "personality" to !personality.isNullOrBlank(),
        "scenario" to !scenario.isNullOrBlank(),
        "message_examples" to !messageExamples.isNullOrBlank(),
        "post_history_instructions" to !postHistoryInstructions.isNullOrBlank(),
        "system_prompt" to !systemPrompt.isNullOrBlank(),
        "secret_notes" to !secretNotes.isNullOrBlank(),
        "absence_note" to !absenceNote.isNullOrBlank(),
    )
}

private fun validateHost(path: String, name: String?, present: Boolean, vararg fields: Pair<String, Boolean>) {
    if (!name.isNullOrBlank() && name.trim() != STORY_HOST_DISPLAY_NAME) {
        throw StoryRoomValidationException("$path/name", STORY_HOST_PROFILE_ERROR, JsonPrimitive(STORY_HOST_DISPLAY_NAME))
    }
    if (!present) {
        throw StoryRoomValidationException("$path/present", "主持人席位不可设为暂离", JsonPrimitive(true))
    }
    fields.firstOrNull { it.second }?.let { (field) ->
        throw StoryRoomValidationException("$path/$field", STORY_HOST_PROFILE_ERROR)
    }
}
