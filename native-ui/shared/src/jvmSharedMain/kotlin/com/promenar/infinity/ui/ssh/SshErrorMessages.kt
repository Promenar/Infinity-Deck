package com.promenar.infinity.ui.ssh

import androidx.compose.runtime.Composable
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ssh_error_alias_immutable
import com.promenar.infinity.resources.ssh_error_alias_invalid
import com.promenar.infinity.resources.ssh_error_alias_taken
import com.promenar.infinity.resources.ssh_error_auth_rejected
import com.promenar.infinity.resources.ssh_error_connection_failed
import com.promenar.infinity.resources.ssh_error_connection_limit
import com.promenar.infinity.resources.ssh_error_connection_refused
import com.promenar.infinity.resources.ssh_error_credential_missing
import com.promenar.infinity.resources.ssh_error_dns_failed
import com.promenar.infinity.resources.ssh_error_export_passphrase_required
import com.promenar.infinity.resources.ssh_error_foreground_service
import com.promenar.infinity.resources.ssh_error_forward_invalid
import com.promenar.infinity.resources.ssh_error_forward_not_configured
import com.promenar.infinity.resources.ssh_error_host_changed_retry
import com.promenar.infinity.resources.ssh_error_host_invalid
import com.promenar.infinity.resources.ssh_error_host_key_changed
import com.promenar.infinity.resources.ssh_error_host_key_untrusted
import com.promenar.infinity.resources.ssh_error_host_not_found
import com.promenar.infinity.resources.ssh_error_host_unavailable
import com.promenar.infinity.resources.ssh_error_host_unreachable
import com.promenar.infinity.resources.ssh_error_invalid_key_passphrase
import com.promenar.infinity.resources.ssh_error_invalid_private_key
import com.promenar.infinity.resources.ssh_error_key_clipboard_empty
import com.promenar.infinity.resources.ssh_error_key_empty
import com.promenar.infinity.resources.ssh_error_key_generation_failed
import com.promenar.infinity.resources.ssh_error_key_install_failed
import com.promenar.infinity.resources.ssh_error_key_login_failed
import com.promenar.infinity.resources.ssh_error_key_passphrase_required
import com.promenar.infinity.resources.ssh_error_key_read_failed
import com.promenar.infinity.resources.ssh_error_key_required
import com.promenar.infinity.resources.ssh_error_key_too_large
import com.promenar.infinity.resources.ssh_error_keychain_write_failed
import com.promenar.infinity.resources.ssh_error_password_required
import com.promenar.infinity.resources.ssh_error_port_invalid
import com.promenar.infinity.resources.ssh_error_timeout
import com.promenar.infinity.resources.ssh_error_unknown
import com.promenar.infinity.resources.ssh_error_unsupported_host_key
import com.promenar.infinity.resources.ssh_error_unsupported_key_format
import com.promenar.infinity.resources.ssh_error_unsupported_user_key
import com.promenar.infinity.resources.ssh_error_username_invalid
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** SSH 设置页把稳定错误码翻译成用户可读文案；未收录的代码显示通用文案并附代码，便于反馈。 */
internal object SshErrorMessages {
    /** 指向表单顶部字段（主机 ID、主机名、端口、用户名）的错误码。 */
    val CONNECTION_FIELD_CODES = setOf(
        "SSH_ALIAS_INVALID", "SSH_ALIAS_TAKEN", "SSH_ALIAS_IMMUTABLE",
        "SSH_HOST_INVALID", "SSH_PORT_INVALID", "SSH_USERNAME_INVALID",
    )
    val ALIAS_CODES = setOf("SSH_ALIAS_INVALID", "SSH_ALIAS_TAKEN", "SSH_ALIAS_IMMUTABLE")

    fun resource(code: String): StringResource? = when (code) {
        "SSH_ALIAS_INVALID" -> Res.string.ssh_error_alias_invalid
        "SSH_ALIAS_TAKEN" -> Res.string.ssh_error_alias_taken
        "SSH_ALIAS_IMMUTABLE" -> Res.string.ssh_error_alias_immutable
        "SSH_HOST_INVALID" -> Res.string.ssh_error_host_invalid
        "SSH_PORT_INVALID" -> Res.string.ssh_error_port_invalid
        "SSH_USERNAME_INVALID" -> Res.string.ssh_error_username_invalid
        "SSH_FORWARD_INVALID" -> Res.string.ssh_error_forward_invalid
        "SSH_KEY_REQUIRED" -> Res.string.ssh_error_key_required
        "SSH_PASSWORD_REQUIRED" -> Res.string.ssh_error_password_required
        "SSH_KEY_READ_FAILED" -> Res.string.ssh_error_key_read_failed
        "SSH_KEY_TOO_LARGE" -> Res.string.ssh_error_key_too_large
        "SSH_KEY_EMPTY" -> Res.string.ssh_error_key_empty
        "SSH_KEY_CLIPBOARD_EMPTY" -> Res.string.ssh_error_key_clipboard_empty
        "SSH_CREDENTIAL_MISSING", "CREDENTIAL_MISSING" -> Res.string.ssh_error_credential_missing
        "SSH_HOST_CHANGED_RETRY", "HOST_CONFIGURATION_CHANGED" -> Res.string.ssh_error_host_changed_retry
        "SSH_HOST_NOT_FOUND", "HOST_NOT_FOUND" -> Res.string.ssh_error_host_not_found
        "UNSUPPORTED_KEY_FORMAT" -> Res.string.ssh_error_unsupported_key_format
        "INVALID_PRIVATE_KEY" -> Res.string.ssh_error_invalid_private_key
        "INVALID_KEY_PASSPHRASE" -> Res.string.ssh_error_invalid_key_passphrase
        "UNSUPPORTED_USER_KEY", "UNSUPPORTED_KEY_CIPHER", "KEY_KDF_LIMIT" -> Res.string.ssh_error_unsupported_user_key
        "KEY_GENERATION_FAILED" -> Res.string.ssh_error_key_generation_failed
        "AUTH_REJECTED" -> Res.string.ssh_error_auth_rejected
        "AUTH_OR_CONNECTION_FAILED", "CONNECTION_FAILED", "SSH_IO_FAILED" -> Res.string.ssh_error_connection_failed
        "CONNECTION_REFUSED" -> Res.string.ssh_error_connection_refused
        "HOST_UNREACHABLE" -> Res.string.ssh_error_host_unreachable
        "DNS_FAILED" -> Res.string.ssh_error_dns_failed
        "TIMEOUT" -> Res.string.ssh_error_timeout
        "HOST_KEY_CHANGED" -> Res.string.ssh_error_host_key_changed
        "HOST_KEY_UNTRUSTED" -> Res.string.ssh_error_host_key_untrusted
        "UNSUPPORTED_HOST_KEY", "INVALID_HOST_KEY" -> Res.string.ssh_error_unsupported_host_key
        "CONNECTION_LIMIT", "SESSION_LIMIT" -> Res.string.ssh_error_connection_limit
        "FOREGROUND_SERVICE_UNAVAILABLE" -> Res.string.ssh_error_foreground_service
        "FORWARD_NOT_CONFIGURED" -> Res.string.ssh_error_forward_not_configured
        "HOST_UNAVAILABLE", "RUNTIME_CLOSED" -> Res.string.ssh_error_host_unavailable
        "KEY_INSTALL_FAILED" -> Res.string.ssh_error_key_install_failed
        "KEY_LOGIN_FAILED" -> Res.string.ssh_error_key_login_failed
        "KEY_PASSPHRASE_REQUIRED" -> Res.string.ssh_error_key_passphrase_required
        "EXPORT_PASSPHRASE_REQUIRED" -> Res.string.ssh_error_export_passphrase_required
        "KEYCHAIN_WRITE_FAILED", "KEYCHAIN_ROLLBACK_FAILED" -> Res.string.ssh_error_keychain_write_failed
        else -> null
    }

    suspend fun message(code: String): String {
        val res = resource(code)
        return if (res != null) getString(res) else getString(Res.string.ssh_error_unknown, code)
    }
}

@Composable
internal fun sshErrorText(code: String): String {
    val res = SshErrorMessages.resource(code)
    return if (res != null) stringResource(res) else stringResource(Res.string.ssh_error_unknown, code)
}
