package com.promenar.infinity.ui.common

import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ux2_unavailable_cloud_restore_none
import com.promenar.infinity.resources.ux2_unavailable_linux_channel
import com.promenar.infinity.resources.ux2_unavailable_pure_black_mode
import com.promenar.infinity.resources.ux2_unavailable_reasoning_no_model
import com.promenar.infinity.resources.ux2_unavailable_reasoning_unsupported
import com.promenar.infinity.resources.ux2_unavailable_ssh_forward
import com.promenar.infinity.resources.ux2_unavailable_ssh_public_key
import com.promenar.infinity.resources.ux2_unavailable_tailscale_logout
import com.promenar.infinity.resources.ux2_unavailable_termux_key
import com.promenar.infinity.resources.ux2_unavailable_text_scale_off
import com.promenar.infinity.resources.ux2_unavailable_tool_calling
import com.promenar.infinity.resources.ux2_unavailable_tools_off
import com.promenar.infinity.resources.ux2_unavailable_webdav_off
import com.promenar.infinity.ui.theme.InfinityThemeMode
import org.jetbrains.compose.resources.StringResource

/** 不生效原因的纯跨端语义键，作为双端文案映射的单一事实源。 */
internal enum class UnavailableReasonKey {
    TEXT_SCALE_OFF,
    PURE_BLACK_MODE,
    SSH_PUBLIC_KEY,
    SSH_FORWARD,
    TAILSCALE_LOGOUT,
    WEBDAV_OFF,
    CLOUD_RESTORE_NONE,
    TOOLS_OFF,
    TOOL_CALLING,
    REASONING_NO_MODEL,
    REASONING_UNSUPPORTED,
    LINUX_CHANNEL,
    TERMUX_KEY,
}

internal fun UnavailableReasonKey.toStringResource(): StringResource = when (this) {
    UnavailableReasonKey.TEXT_SCALE_OFF -> Res.string.ux2_unavailable_text_scale_off
    UnavailableReasonKey.PURE_BLACK_MODE -> Res.string.ux2_unavailable_pure_black_mode
    UnavailableReasonKey.SSH_PUBLIC_KEY -> Res.string.ux2_unavailable_ssh_public_key
    UnavailableReasonKey.SSH_FORWARD -> Res.string.ux2_unavailable_ssh_forward
    UnavailableReasonKey.TAILSCALE_LOGOUT -> Res.string.ux2_unavailable_tailscale_logout
    UnavailableReasonKey.WEBDAV_OFF -> Res.string.ux2_unavailable_webdav_off
    UnavailableReasonKey.CLOUD_RESTORE_NONE -> Res.string.ux2_unavailable_cloud_restore_none
    UnavailableReasonKey.TOOLS_OFF -> Res.string.ux2_unavailable_tools_off
    UnavailableReasonKey.TOOL_CALLING -> Res.string.ux2_unavailable_tool_calling
    UnavailableReasonKey.REASONING_NO_MODEL -> Res.string.ux2_unavailable_reasoning_no_model
    UnavailableReasonKey.REASONING_UNSUPPORTED -> Res.string.ux2_unavailable_reasoning_unsupported
    UnavailableReasonKey.LINUX_CHANNEL -> Res.string.ux2_unavailable_linux_channel
    UnavailableReasonKey.TERMUX_KEY -> Res.string.ux2_unavailable_termux_key
}

internal object UnavailableReasonRules {
    fun textScaleValue(textScaleEnabled: Boolean): UnavailableReasonKey? =
        if (textScaleEnabled) null else UnavailableReasonKey.TEXT_SCALE_OFF

    fun pureBlack(mode: InfinityThemeMode): UnavailableReasonKey? =
        if (mode == InfinityThemeMode.DARK) null else UnavailableReasonKey.PURE_BLACK_MODE

    fun sshCopyPublicKey(authType: SshAuthType): UnavailableReasonKey? =
        if (authType == SshAuthType.KEY) null else UnavailableReasonKey.SSH_PUBLIC_KEY

    fun sshForward(localForwardPort: Int?): UnavailableReasonKey? =
        if (localForwardPort != null) null else UnavailableReasonKey.SSH_FORWARD

    fun tailscaleLogout(phase: TailnetPhase): UnavailableReasonKey? =
        if (phase == TailnetPhase.RUNNING || phase == TailnetPhase.NEEDS_LOGIN) null else UnavailableReasonKey.TAILSCALE_LOGOUT

    fun webDavActions(webDavEnabled: Boolean): UnavailableReasonKey? =
        if (webDavEnabled) null else UnavailableReasonKey.WEBDAV_OFF

    fun cloudRestore(hasSelection: Boolean): UnavailableReasonKey? =
        if (hasSelection) null else UnavailableReasonKey.CLOUD_RESTORE_NONE

    fun executionMode(toolsEnabled: Boolean): UnavailableReasonKey? =
        if (toolsEnabled) null else UnavailableReasonKey.TOOLS_OFF

    fun keepWebSearch(toolCallingSupported: Boolean): UnavailableReasonKey? =
        if (toolCallingSupported) null else UnavailableReasonKey.TOOL_CALLING

    fun reasoningEffort(modelSelected: Boolean, reasoningAdjustable: Boolean): UnavailableReasonKey? = when {
        !modelSelected -> UnavailableReasonKey.REASONING_NO_MODEL
        !reasoningAdjustable -> UnavailableReasonKey.REASONING_UNSUPPORTED
        else -> null
    }

    fun linuxRunMode(linuxSupported: Boolean): UnavailableReasonKey? =
        if (linuxSupported) null else UnavailableReasonKey.LINUX_CHANNEL

    fun termuxKeyActions(hasKeyHosts: Boolean): UnavailableReasonKey? =
        if (hasKeyHosts) null else UnavailableReasonKey.TERMUX_KEY
}

/**
 * “不生效即灰显”的判定集中在这里：每个函数返回不生效原因的字符串资源，返回 null 表示该项当前可用。
 * 界面按返回值把设置项置灰并把原因写进副标题，不再因为场景不符而移除该项（规格 §3.5）。
 * 本文件只做判定，不触及提供给模型的工具清单。
 */
internal expect object UnavailableReasons {
    /** 提供商表单底部“删除”行的显示方式。 */
    enum class ProviderDeleteEntry {
        /** 尚未保存的新提供商没有可删除的对象，整行不出现。 */
        HIDDEN,
        ENABLED,
    }

    fun providerDeleteEntry(providerId: String?): ProviderDeleteEntry
    fun textScaleValueResource(textScaleEnabled: Boolean): StringResource?
    fun pureBlackResource(mode: InfinityThemeMode): StringResource?
    fun sshCopyPublicKeyResource(authType: SshAuthType): StringResource?
    fun sshForwardResource(localForwardPort: Int?): StringResource?
    fun tailscaleLogoutResource(phase: TailnetPhase): StringResource?
    fun webDavActionsResource(webDavEnabled: Boolean): StringResource?
    fun cloudRestoreResource(hasSelection: Boolean): StringResource?
    fun executionModeResource(toolsEnabled: Boolean): StringResource?
    fun keepWebSearchResource(toolCallingSupported: Boolean): StringResource?
    fun reasoningEffortResource(modelSelected: Boolean, reasoningAdjustable: Boolean): StringResource?
    fun linuxRunModeResource(linuxSupported: Boolean): StringResource?
    fun termuxKeyActionsResource(hasKeyHosts: Boolean): StringResource?
}
