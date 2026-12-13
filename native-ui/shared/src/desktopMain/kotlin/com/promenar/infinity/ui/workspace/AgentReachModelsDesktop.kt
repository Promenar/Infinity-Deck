package com.promenar.infinity.ui.workspace

import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.linux.LinuxUnavailableReason

internal actual data class ReachTermuxAvailability actual constructor(
    actual val installed: Boolean,
    actual val versionName: String?,
    actual val permissionGranted: Boolean,
)

internal actual fun defaultReachLinuxState(): LinuxRuntimeState =
    LinuxRuntimeState.Unavailable(LinuxUnavailableReason.DISTRIBUTION)

internal actual fun defaultReachLinuxAgentEnabled(): Boolean = false

internal actual fun termuxReachStatus(enabled: Boolean, availability: ReachTermuxAvailability?): ReachBackendStatus =
    ReachBackendStatus.DISABLED
