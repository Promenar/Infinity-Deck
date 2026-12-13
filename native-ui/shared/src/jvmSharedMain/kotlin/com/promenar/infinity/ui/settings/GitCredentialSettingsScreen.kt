package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.git_credentials_delete_failed
import com.promenar.infinity.resources.git_credentials_deleted
import com.promenar.infinity.resources.git_credentials_host_label
import com.promenar.infinity.resources.git_credentials_invalid_host
import com.promenar.infinity.resources.git_credentials_invalid_token
import com.promenar.infinity.resources.git_credentials_invalid_username
import com.promenar.infinity.resources.git_credentials_load_failed
import com.promenar.infinity.resources.git_credentials_save_failed
import com.promenar.infinity.resources.git_credentials_saved
import com.promenar.infinity.resources.git_credentials_saving
import com.promenar.infinity.resources.git_credentials_token_hint
import com.promenar.infinity.resources.git_credentials_token_label
import com.promenar.infinity.resources.git_credentials_username_label
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.SecretKeyboardOptions
import com.promenar.infinity.ui.common.SecretTextInput
import com.promenar.infinity.ui.common.excludeFromAutofill
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import java.net.URI
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_GITHUB_DEVICE_URL = "https://github.com/login/device"

/** 校验验证页地址：只允许无用户信息的 https://github.com 地址，其余一律回退默认设备验证页。 */
internal fun sanitizeGitHubVerificationUrl(verificationUri: String): String {
    val parsed = runCatching { URI(verificationUri.trim()) }.getOrNull() ?: return DEFAULT_GITHUB_DEVICE_URL
    val valid = parsed.scheme.equals("https", ignoreCase = true) &&
        parsed.host.equals("github.com", ignoreCase = true) &&
        parsed.userInfo == null
    return if (valid) parsed.toASCIIString() else DEFAULT_GITHUB_DEVICE_URL
}

/** 复制设备码并用系统浏览器打开验证页；只接受 https 的 github.com 地址。 */
internal fun openGitHubVerification(
    uiActions: PlatformUiActions,
    verificationUri: String,
    userCode: String,
) {
    uiActions.copyToClipboard(userCode)
    uiActions.openExternalUrl(sanitizeGitHubVerificationUrl(verificationUri))
}

/** 凭据编辑面板：主机、用户名与始终遮蔽的令牌；更换令牌时主机不可改。 */
@Composable
internal fun GitCredentialEditor(
    host: String,
    onHostChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    token: String,
    onTokenChange: (String) -> Unit,
    hostLocked: Boolean,
    operation: GitCredentialOperation,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
        GitCredentialField(
            host,
            onHostChange,
            Res.string.git_credentials_host_label,
            "git_credential_host",
            placeholder = "github.com",
            keyboardType = KeyboardType.Uri,
            enabled = !hostLocked,
        )
        GitCredentialField(username, onUsernameChange, Res.string.git_credentials_username_label, "git_credential_username")
        GitCredentialField(token, onTokenChange, Res.string.git_credentials_token_label, "git_credential_token", secret = true)
        Text(
            stringResource(Res.string.git_credentials_token_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GitCredentialStatus(operation)
        InfinityPillRow(Modifier.fillMaxWidth()) {
            InfinityPillButton(text = stringResource(Res.string.common_cancel), onClick = onCancel)
            InfinityPillButton(
                text = stringResource(Res.string.shared_btn_save),
                onClick = onSave,
                enabled = host.isNotBlank() && username.isNotBlank() && token.isNotEmpty() &&
                    operation != GitCredentialOperation.Saving,
                tone = InfinityPillTone.PRIMARY,
                modifier = Modifier.testTag("git_credential_save"),
            )
        }
    }
}

@Composable
private fun GitCredentialStatus(operation: GitCredentialOperation) {
    val (text, error) = when (operation) {
        GitCredentialOperation.Idle -> return
        GitCredentialOperation.Saving -> stringResource(Res.string.git_credentials_saving) to false
        is GitCredentialOperation.Saved -> stringResource(Res.string.git_credentials_saved, operation.host) to false
        is GitCredentialOperation.Deleted -> stringResource(Res.string.git_credentials_deleted, operation.host) to false
        is GitCredentialOperation.Error -> stringResource(
            when (operation.code) {
                GitCredentialErrorCode.INVALID_HOST -> Res.string.git_credentials_invalid_host
                GitCredentialErrorCode.INVALID_USERNAME -> Res.string.git_credentials_invalid_username
                GitCredentialErrorCode.INVALID_TOKEN -> Res.string.git_credentials_invalid_token
                GitCredentialErrorCode.LOAD_FAILED -> Res.string.git_credentials_load_failed
                GitCredentialErrorCode.SAVE_FAILED -> Res.string.git_credentials_save_failed
                GitCredentialErrorCode.DELETE_FAILED -> Res.string.git_credentials_delete_failed
            },
        ) to true
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("git_credential_status"),
    )
}

@Composable
private fun GitCredentialField(
    value: String,
    onValueChange: (String) -> Unit,
    label: StringResource,
    tag: String,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    enabled: Boolean = true,
) {
    val field = @Composable {
        InfinityTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(label)) },
            placeholder = if (placeholder != null) {
                { Text(placeholder) }
            } else null,
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().testTag(tag).then(if (secret) Modifier.excludeFromAutofill() else Modifier),
            textStyle = MaterialTheme.typography.bodyLarge.forInput(),
            shape = MaterialTheme.shapes.medium,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (secret) SecretKeyboardOptions else KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false),
        )
    }
    if (secret) SecretTextInput(field) else field()
}
