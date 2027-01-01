package com.promenar.infinity.ui.hub

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.data.update.AppUpdateChecker
import com.promenar.infinity.domain.update.AppUpdateResult
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.settings_diagnostics_export
import com.promenar.infinity.resources.ux2_settings_version_copied
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.developer.DeveloperModeStore
import com.promenar.infinity.ui.keychain.rememberKeychainCount
import com.promenar.infinity.ui.settings.EnvironmentConnectionRows
import com.promenar.infinity.ui.settings.EnvironmentConnectionState
import com.promenar.infinity.ui.settings.SettingsAsyncErrorCode
import com.promenar.infinity.ui.settings.SettingsViewModel
import com.promenar.infinity.ui.settings.rememberEnvironmentConnectionState
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Android 兼容入口：保留原有 2 参数签名并注入 Linux/Termux/Tailscale/内置代理实时状态与更新/导出桥接。 */
@Composable
fun UserSettingsHomeScreen(
    onNavigateToSecondary: (String) -> Unit,
    selectedRoute: String? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val noticeController = LocalInfinityNoticeController.current
    val viewModel = viewModel<SettingsViewModel>(
        factory = SettingsViewModel.factory(context.applicationContext as Application),
    )
    val userName by viewModel.userName.collectAsState()
    val userAvatar by viewModel.userAvatar.collectAsState()
    val profilePrefersBrand by viewModel.profilePrefersBrand.collectAsState()
    val language by viewModel.language.collectAsState()
    val settingsError by viewModel.settingsError.collectAsState()
    val mcpServers by viewModel.mcpServers.collectAsState()
    val environment = rememberEnvironmentConnectionState()
    val keychainCount = rememberKeychainCount()
    val developerModeStore = remember(context) { DeveloperModeStore.get(context) }
    val developerModeEnabled by developerModeStore.enabled.collectAsState()
    val diagnosticsChooserTitle = stringResource(Res.string.settings_diagnostics_export)
    val copiedToast = stringResource(Res.string.ux2_settings_version_copied)
    val coroutineScope = rememberCoroutineScope()
    val updateChecker = remember { AppUpdateChecker() }
    var activeToast by remember { mutableStateOf<Toast?>(null) }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = { viewModel.updateUserAvatar(it.toString()) },
        onFailure = viewModel::reportAvatarImportFailure,
    )

    val mappedError = when (settingsError) {
        SettingsAsyncErrorCode.AVATAR_IMPORT_FAILED -> UserSettingsErrorCode.AVATAR_IMPORT_FAILED
        null -> null
    }

    val state = remember(
        userName,
        userAvatar,
        profilePrefersBrand,
        mappedError,
        selectedRoute,
        language,
        mcpServers.size,
        keychainCount,
        environment.sshHostCount,
        developerModeEnabled,
    ) {
        UserSettingsHomeScreenState(
            userName = userName,
            selectedRoute = selectedRoute,
            userAvatar = userAvatar,
            profilePrefersBrand = profilePrefersBrand,
            error = mappedError,
            localInferenceAvailable = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
            language = language,
            mcpServerCount = mcpServers.size,
            keychainCount = keychainCount,
            sshHostCount = environment.sshHostCount,
            developerModeEnabled = developerModeEnabled,
        )
    }

    val exportDiagnostics: () -> Unit = {
        coroutineScope.launch {
            val file = InfinityLogger.prepareDiagnosticExport(context)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-ndjson"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, diagnosticsChooserTitle),
            )
        }
    }

    UserSettingsHomeScreenRoute(
        state = state,
        developerModeStore = developerModeStore,
        onNavigateToSecondary = onNavigateToSecondary,
        onChangeAvatar = { avatarCropLauncher.launch() },
        onSaveUserName = viewModel::updateUserName,
        onToggleProfileDisplay = { viewModel.setProfilePrefersBrand(!profilePrefersBrand) },
        onSelectLanguage = { lang ->
            viewModel.setLanguage(lang)
            activity?.recreate()
        },
        onRetryError = viewModel::retryLastError,
        onExportDiagnostics = exportDiagnostics,
        onCheckUpdate = { currentVersionName ->
            when (val result = updateChecker.check(currentVersionName)) {
                is AppUpdateResult.Available ->
                    AppUpdateUiState.Available(result.release.versionName, result.release.pageUrl)
                AppUpdateResult.UpToDate -> AppUpdateUiState.UpToDate
                AppUpdateResult.Failed -> AppUpdateUiState.Failed
            }
        },
        onOpenExternalUrl = { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        },
        onCopyVersion = { label, text ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.SUCCESS, copiedToast, source = InfinityNoticeSource.SETTINGS)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
            }
        },
        onNotify = { message ->
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.SETTINGS)
            } else {
                // 连点时新提示顶掉旧提示，避免排队弹很久。
                activeToast?.cancel()
                activeToast = Toast.makeText(context, message, Toast.LENGTH_SHORT).also { it.show() }
            }
        },
        environmentSectionSlot = {
            EnvironmentConnectionRows(
                state = environment,
                onOpen = onNavigateToSecondary,
                selectedRoute = selectedRoute,
            )
        },
    )
}

@Composable
internal actual fun ColumnScope.DefaultUserSettingsEnvironmentRows(
    sshHostCount: Int?,
    onOpen: (String) -> Unit,
    selectedRoute: String?,
) {
    EnvironmentConnectionRows(
        state = EnvironmentConnectionState(sshHostCount = sshHostCount),
        onOpen = onOpen,
        selectedRoute = selectedRoute,
    )
}
