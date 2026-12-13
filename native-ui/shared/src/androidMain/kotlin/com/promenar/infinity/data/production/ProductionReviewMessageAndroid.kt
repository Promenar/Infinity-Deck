package com.promenar.infinity.data.production

import android.content.Context
import com.promenar.infinity.R

class AndroidReviewMessageStrings(private val context: Context) : ReviewMessageStrings {
    override fun text(key: String, vararg args: Any): String = context.getString(when (key) {
        "field_title" -> R.string.production_review_message_field_title
        "field_size" -> R.string.production_review_message_field_size
        "field_durationSeconds" -> R.string.production_review_message_field_durationseconds
        "field_camera" -> R.string.production_review_message_field_camera
        "field_cameraMovement" -> R.string.production_review_message_field_cameramovement
        "field_visual" -> R.string.production_review_message_field_visual
        "field_performance" -> R.string.production_review_message_field_performance
        "field_dialogue" -> R.string.production_review_message_field_dialogue
        "field_sound" -> R.string.production_review_message_field_sound
        "field_transition" -> R.string.production_review_message_field_transition
        "field_continuity" -> R.string.production_review_message_field_continuity
        "field_appearances" -> R.string.production_review_message_field_appearances
        "field_locationAssetId" -> R.string.production_review_message_field_locationassetid
        "field_propAssetIds" -> R.string.production_review_message_field_propassetids
        "intro" -> R.string.production_review_message_intro
        "title" -> R.string.production_review_message_title
        "approve" -> R.string.production_review_message_approve
        "reject" -> R.string.production_review_message_reject
        "suggest" -> R.string.production_review_message_suggest
        "open" -> R.string.production_review_message_open
        "overflow" -> R.string.production_review_message_overflow
        "episode" -> R.string.production_review_message_episode
        "shot" -> R.string.production_review_message_shot
        "take" -> R.string.production_review_message_take
        "asset" -> R.string.production_review_message_asset
        "asset_look" -> R.string.production_review_message_asset_look
        "asset_views" -> R.string.production_review_message_asset_views
        "script" -> R.string.production_review_message_script
        "scene" -> R.string.production_review_message_scene
        "cut" -> R.string.production_review_message_cut
        "change" -> R.string.production_review_message_change
        "failed" -> R.string.production_review_message_failed
        "canceled" -> R.string.production_review_message_canceled
        "rejected" -> R.string.production_review_message_rejected
        "cost" -> R.string.production_review_message_cost
        "project" -> R.string.production_review_message_project
        else -> throw IllegalArgumentException("未知审核消息类型：$key")
    }, *args)
}
