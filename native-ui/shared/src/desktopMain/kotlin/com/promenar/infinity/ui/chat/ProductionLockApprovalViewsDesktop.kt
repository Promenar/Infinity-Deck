package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.chat.diff.ApprovalProductionLockPreflight

internal actual fun ApprovalProductionLockPreflight.toPreflightView(): ProductionLockPreflightView =
    ProductionLockPreflightView(
        reason = reason,
        lockedItems = emptyList(),
        unlockedSummaries = unlockedSummaries,
    )
