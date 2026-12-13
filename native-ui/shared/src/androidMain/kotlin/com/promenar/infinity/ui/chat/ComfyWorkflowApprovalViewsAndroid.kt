package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.chat.diff.ApprovalComfyFixedOverridePreflight

internal actual fun ApprovalComfyFixedOverridePreflight.toPreflightView(): ComfyFixedOverridePreflightView =
    ComfyFixedOverridePreflightView(
        workflowName = workflowName,
        reason = reason,
        diffs = diffs.map { ComfyFixedOverrideFieldDiffView(it.key, it.label, it.oldValue, it.newValue) },
    )
