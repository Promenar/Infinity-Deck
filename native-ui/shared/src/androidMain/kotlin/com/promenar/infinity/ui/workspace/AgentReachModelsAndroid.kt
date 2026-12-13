package com.promenar.infinity.ui.workspace

import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.tool.LinuxExecRouting
import com.promenar.infinity.ui.settings.TermuxEntryStatus
import com.promenar.infinity.ui.settings.termuxEntryStatus

internal actual typealias ReachTermuxAvailability = com.promenar.infinity.data.termux.TermuxAvailability

internal actual fun defaultReachLinuxState(): LinuxRuntimeState = LinuxExecRouting.state

internal actual fun defaultReachLinuxAgentEnabled(): Boolean = LinuxExecRouting.agentEnabled

internal actual fun termuxReachStatus(enabled: Boolean, availability: ReachTermuxAvailability?): ReachBackendStatus =
    if (!enabled) ReachBackendStatus.DISABLED else when (termuxEntryStatus(availability)) {
        TermuxEntryStatus.Loading -> ReachBackendStatus.LOADING
        TermuxEntryStatus.NotInstalled -> ReachBackendStatus.NOT_INSTALLED
        TermuxEntryStatus.UnsupportedVersion -> ReachBackendStatus.UNSUPPORTED_VERSION
        TermuxEntryStatus.PermissionRequired -> ReachBackendStatus.PERMISSION_REQUIRED
        TermuxEntryStatus.Available -> ReachBackendStatus.READY
    }
