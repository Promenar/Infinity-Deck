package com.promenar.infinity.data.production

import com.promenar.infinity.resources.Res
import java.util.Locale
import org.jetbrains.compose.resources.getString
import com.promenar.infinity.resources.production_review_message_field_title
import com.promenar.infinity.resources.production_review_message_field_size
import com.promenar.infinity.resources.production_review_message_field_durationseconds
import com.promenar.infinity.resources.production_review_message_field_camera
import com.promenar.infinity.resources.production_review_message_field_cameramovement
import com.promenar.infinity.resources.production_review_message_field_visual
import com.promenar.infinity.resources.production_review_message_field_performance
import com.promenar.infinity.resources.production_review_message_field_dialogue
import com.promenar.infinity.resources.production_review_message_field_sound
import com.promenar.infinity.resources.production_review_message_field_transition
import com.promenar.infinity.resources.production_review_message_field_continuity
import com.promenar.infinity.resources.production_review_message_field_appearances
import com.promenar.infinity.resources.production_review_message_field_locationassetid
import com.promenar.infinity.resources.production_review_message_field_propassetids
import com.promenar.infinity.resources.production_review_message_intro
import com.promenar.infinity.resources.production_review_message_title
import com.promenar.infinity.resources.production_review_message_approve
import com.promenar.infinity.resources.production_review_message_reject
import com.promenar.infinity.resources.production_review_message_suggest
import com.promenar.infinity.resources.production_review_message_open
import com.promenar.infinity.resources.production_review_message_overflow
import com.promenar.infinity.resources.production_review_message_episode
import com.promenar.infinity.resources.production_review_message_shot
import com.promenar.infinity.resources.production_review_message_take
import com.promenar.infinity.resources.production_review_message_asset
import com.promenar.infinity.resources.production_review_message_asset_look
import com.promenar.infinity.resources.production_review_message_asset_views
import com.promenar.infinity.resources.production_review_message_script
import com.promenar.infinity.resources.production_review_message_scene
import com.promenar.infinity.resources.production_review_message_cut
import com.promenar.infinity.resources.production_review_message_change
import com.promenar.infinity.resources.production_review_message_failed
import com.promenar.infinity.resources.production_review_message_canceled
import com.promenar.infinity.resources.production_review_message_rejected
import com.promenar.infinity.resources.production_review_message_cost
import com.promenar.infinity.resources.production_review_message_project
import com.promenar.infinity.resources.shot_plan_missing_project
import com.promenar.infinity.resources.shot_plan_missing_shot
import com.promenar.infinity.resources.shot_plan_unlocked
import com.promenar.infinity.resources.shot_plan_no_channel
import com.promenar.infinity.resources.shot_plan_no_channel_mode
import com.promenar.infinity.resources.shot_plan_missing_input
import com.promenar.infinity.resources.shot_plan_mode_mismatch_separate
import com.promenar.infinity.resources.shot_plan_overflow
import com.promenar.infinity.resources.shot_plan_invalid
import com.promenar.infinity.resources.shot_plan_backend
import com.promenar.infinity.resources.shot_plan_reference_review
import com.promenar.infinity.resources.shot_plan_missing_voice
import com.promenar.infinity.resources.shot_plan_workflow_timing
import com.promenar.infinity.resources.shot_plan_workflow_frames
import com.promenar.infinity.resources.shot_plan_derived_frames
import com.promenar.infinity.resources.shot_plan_override_frames
import com.promenar.infinity.resources.shot_plan_changed
import com.promenar.infinity.resources.shot_plan_candidate_capacity
import com.promenar.infinity.resources.shot_plan_audio_failed
import com.promenar.infinity.resources.shot_plan_failed

/** 每次构建文案时读取当前资源，制作逻辑随后只做本地格式化。 */
suspend fun loadReviewMessageStrings(): ReviewMessageStrings {
    val strings = mapOf(
        "field_title" to getString(Res.string.production_review_message_field_title),
        "field_size" to getString(Res.string.production_review_message_field_size),
        "field_durationSeconds" to getString(Res.string.production_review_message_field_durationseconds),
        "field_camera" to getString(Res.string.production_review_message_field_camera),
        "field_cameraMovement" to getString(Res.string.production_review_message_field_cameramovement),
        "field_visual" to getString(Res.string.production_review_message_field_visual),
        "field_performance" to getString(Res.string.production_review_message_field_performance),
        "field_dialogue" to getString(Res.string.production_review_message_field_dialogue),
        "field_sound" to getString(Res.string.production_review_message_field_sound),
        "field_transition" to getString(Res.string.production_review_message_field_transition),
        "field_continuity" to getString(Res.string.production_review_message_field_continuity),
        "field_appearances" to getString(Res.string.production_review_message_field_appearances),
        "field_locationAssetId" to getString(Res.string.production_review_message_field_locationassetid),
        "field_propAssetIds" to getString(Res.string.production_review_message_field_propassetids),
        "intro" to getString(Res.string.production_review_message_intro),
        "title" to getString(Res.string.production_review_message_title),
        "approve" to getString(Res.string.production_review_message_approve),
        "reject" to getString(Res.string.production_review_message_reject),
        "suggest" to getString(Res.string.production_review_message_suggest),
        "open" to getString(Res.string.production_review_message_open),
        "overflow" to getString(Res.string.production_review_message_overflow),
        "episode" to getString(Res.string.production_review_message_episode),
        "shot" to getString(Res.string.production_review_message_shot),
        "take" to getString(Res.string.production_review_message_take),
        "asset" to getString(Res.string.production_review_message_asset),
        "asset_look" to getString(Res.string.production_review_message_asset_look),
        "asset_views" to getString(Res.string.production_review_message_asset_views),
        "script" to getString(Res.string.production_review_message_script),
        "scene" to getString(Res.string.production_review_message_scene),
        "cut" to getString(Res.string.production_review_message_cut),
        "change" to getString(Res.string.production_review_message_change),
        "failed" to getString(Res.string.production_review_message_failed),
        "canceled" to getString(Res.string.production_review_message_canceled),
        "rejected" to getString(Res.string.production_review_message_rejected),
        "cost" to getString(Res.string.production_review_message_cost),
        "project" to getString(Res.string.production_review_message_project),
    )
    return object : ReviewMessageStrings {
        override fun text(key: String, vararg args: Any): String =
            String.format(Locale.getDefault(), strings.getValue(key), *args)
    }
}

suspend fun loadShotPlanningMessages(): ShotPlanningMessages {
    val strings = mapOf(
        "missing_project" to getString(Res.string.shot_plan_missing_project),
        "missing_shot" to getString(Res.string.shot_plan_missing_shot),
        "unlocked" to getString(Res.string.shot_plan_unlocked),
        "no_channel" to getString(Res.string.shot_plan_no_channel),
        "no_channel_mode" to getString(Res.string.shot_plan_no_channel_mode),
        "missing_input" to getString(Res.string.shot_plan_missing_input),
        "mode_mismatch_separate" to getString(Res.string.shot_plan_mode_mismatch_separate),
        "overflow" to getString(Res.string.shot_plan_overflow),
        "invalid_plan" to getString(Res.string.shot_plan_invalid),
        "unavailable_backend" to getString(Res.string.shot_plan_backend),
        "reference_review" to getString(Res.string.shot_plan_reference_review),
        "missing_voice" to getString(Res.string.shot_plan_missing_voice),
        "workflow_timing" to getString(Res.string.shot_plan_workflow_timing),
        "workflow_timing_frames" to getString(Res.string.shot_plan_workflow_frames),
        "derived_frames" to getString(Res.string.shot_plan_derived_frames),
        "override_frames" to getString(Res.string.shot_plan_override_frames),
        "plan_changed" to getString(Res.string.shot_plan_changed),
        "candidate_capacity" to getString(Res.string.shot_plan_candidate_capacity),
        "audio_failed" to getString(Res.string.shot_plan_audio_failed),
        "failed" to getString(Res.string.shot_plan_failed),
    )
    return ShotPlanningMessages { key, detail ->
        String.format(Locale.getDefault(), strings[key] ?: strings.getValue("failed"), detail)
    }
}
