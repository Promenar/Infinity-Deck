package com.promenar.infinity.ui.common

import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.ui.theme.InfinityThemeMode
import org.jetbrains.compose.resources.StringResource

internal actual object UnavailableReasons {
    actual enum class ProviderDeleteEntry {
        HIDDEN,
        ENABLED,
    }

    actual fun providerDeleteEntry(providerId: String?): ProviderDeleteEntry = when (providerId) {
        null -> ProviderDeleteEntry.HIDDEN
        else -> ProviderDeleteEntry.ENABLED
    }

    actual fun textScaleValueResource(textScaleEnabled: Boolean): StringResource? =
        UnavailableReasonRules.textScaleValue(textScaleEnabled)?.toStringResource()

    actual fun pureBlackResource(mode: InfinityThemeMode): StringResource? =
        UnavailableReasonRules.pureBlack(mode)?.toStringResource()

    actual fun sshCopyPublicKeyResource(authType: SshAuthType): StringResource? =
        UnavailableReasonRules.sshCopyPublicKey(authType)?.toStringResource()

    actual fun sshForwardResource(localForwardPort: Int?): StringResource? =
        UnavailableReasonRules.sshForward(localForwardPort)?.toStringResource()

    actual fun tailscaleLogoutResource(phase: TailnetPhase): StringResource? =
        UnavailableReasonRules.tailscaleLogout(phase)?.toStringResource()

    actual fun webDavActionsResource(webDavEnabled: Boolean): StringResource? =
        UnavailableReasonRules.webDavActions(webDavEnabled)?.toStringResource()

    actual fun cloudRestoreResource(hasSelection: Boolean): StringResource? =
        UnavailableReasonRules.cloudRestore(hasSelection)?.toStringResource()

    actual fun executionModeResource(toolsEnabled: Boolean): StringResource? =
        UnavailableReasonRules.executionMode(toolsEnabled)?.toStringResource()

    actual fun keepWebSearchResource(toolCallingSupported: Boolean): StringResource? =
        UnavailableReasonRules.keepWebSearch(toolCallingSupported)?.toStringResource()

    actual fun reasoningEffortResource(modelSelected: Boolean, reasoningAdjustable: Boolean): StringResource? =
        UnavailableReasonRules.reasoningEffort(modelSelected, reasoningAdjustable)?.toStringResource()

    actual fun linuxRunModeResource(linuxSupported: Boolean): StringResource? =
        UnavailableReasonRules.linuxRunMode(linuxSupported)?.toStringResource()

    actual fun termuxKeyActionsResource(hasKeyHosts: Boolean): StringResource? =
        UnavailableReasonRules.termuxKeyActions(hasKeyHosts)?.toStringResource()
}
