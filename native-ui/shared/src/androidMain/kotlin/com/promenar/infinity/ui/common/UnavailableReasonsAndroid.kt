package com.promenar.infinity.ui.common

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.ui.theme.InfinityThemeMode
import org.jetbrains.compose.resources.StringResource

@StringRes
private fun UnavailableReasonKey.toAndroidStringRes(): Int = when (this) {
    UnavailableReasonKey.TEXT_SCALE_OFF -> R.string.ux2_unavailable_text_scale_off
    UnavailableReasonKey.PURE_BLACK_MODE -> R.string.ux2_unavailable_pure_black_mode
    UnavailableReasonKey.SSH_PUBLIC_KEY -> R.string.ux2_unavailable_ssh_public_key
    UnavailableReasonKey.SSH_FORWARD -> R.string.ux2_unavailable_ssh_forward
    UnavailableReasonKey.TAILSCALE_LOGOUT -> R.string.ux2_unavailable_tailscale_logout
    UnavailableReasonKey.WEBDAV_OFF -> R.string.ux2_unavailable_webdav_off
    UnavailableReasonKey.CLOUD_RESTORE_NONE -> R.string.ux2_unavailable_cloud_restore_none
    UnavailableReasonKey.TOOLS_OFF -> R.string.ux2_unavailable_tools_off
    UnavailableReasonKey.TOOL_CALLING -> R.string.ux2_unavailable_tool_calling
    UnavailableReasonKey.REASONING_NO_MODEL -> R.string.ux2_unavailable_reasoning_no_model
    UnavailableReasonKey.REASONING_UNSUPPORTED -> R.string.ux2_unavailable_reasoning_unsupported
    UnavailableReasonKey.LINUX_CHANNEL -> R.string.ux2_unavailable_linux_channel
    UnavailableReasonKey.TERMUX_KEY -> R.string.ux2_unavailable_termux_key
}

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

    // 下列方法保留 Android @StringRes Int? 返回值，兼容尚未迁移的 Android 设置页与单测。

    @StringRes
    fun textScaleValue(textScaleEnabled: Boolean): Int? =
        UnavailableReasonRules.textScaleValue(textScaleEnabled)?.toAndroidStringRes()

    @StringRes
    fun pureBlack(mode: InfinityThemeMode): Int? =
        UnavailableReasonRules.pureBlack(mode)?.toAndroidStringRes()

    @StringRes
    fun sshCopyPublicKey(authType: SshAuthType): Int? =
        UnavailableReasonRules.sshCopyPublicKey(authType)?.toAndroidStringRes()

    @StringRes
    fun sshForward(localForwardPort: Int?): Int? =
        UnavailableReasonRules.sshForward(localForwardPort)?.toAndroidStringRes()

    @StringRes
    fun tailscaleLogout(phase: TailnetPhase): Int? =
        UnavailableReasonRules.tailscaleLogout(phase)?.toAndroidStringRes()

    @StringRes
    fun webDavActions(webDavEnabled: Boolean): Int? =
        UnavailableReasonRules.webDavActions(webDavEnabled)?.toAndroidStringRes()

    @StringRes
    fun cloudRestore(hasSelection: Boolean): Int? =
        UnavailableReasonRules.cloudRestore(hasSelection)?.toAndroidStringRes()

    @StringRes
    fun executionMode(toolsEnabled: Boolean): Int? =
        UnavailableReasonRules.executionMode(toolsEnabled)?.toAndroidStringRes()

    @StringRes
    fun keepWebSearch(toolCallingSupported: Boolean): Int? =
        UnavailableReasonRules.keepWebSearch(toolCallingSupported)?.toAndroidStringRes()

    @StringRes
    fun reasoningEffort(modelSelected: Boolean, reasoningAdjustable: Boolean): Int? =
        UnavailableReasonRules.reasoningEffort(modelSelected, reasoningAdjustable)?.toAndroidStringRes()

    @StringRes
    fun linuxRunMode(linuxSupported: Boolean): Int? =
        UnavailableReasonRules.linuxRunMode(linuxSupported)?.toAndroidStringRes()

    @StringRes
    fun termuxKeyActions(hasKeyHosts: Boolean): Int? =
        UnavailableReasonRules.termuxKeyActions(hasKeyHosts)?.toAndroidStringRes()
}
