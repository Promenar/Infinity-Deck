package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_path_copied
import com.promenar.infinity.resources.media_failure_no_app
import com.promenar.infinity.resources.media_failure_read
import com.promenar.infinity.resources.media_failure_unavailable
import com.promenar.infinity.resources.media_failure_write
import com.promenar.infinity.resources.media_open_failed
import com.promenar.infinity.resources.media_save_failed
import com.promenar.infinity.resources.media_saved_to
import com.promenar.infinity.resources.media_share_failed
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SnackbarType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** 媒体操作的结果提示通道；会话界面与查看器各自提供 Snackbar，未提供时退回全站通知或平台提示。 */
fun interface MediaMessenger {
    fun show(message: String, isError: Boolean)
}

val LocalMediaMessenger = staticCompositionLocalOf<MediaMessenger?> { null }

private class MediaSnackbarVisuals(
    override val message: String,
    val isError: Boolean,
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Short
}

/** 记住一个把提示投递到全站顶部通知胶囊的通道；无根宿主时回落到 [hostState]。 */
@Composable
fun rememberSnackbarMediaMessenger(hostState: SnackbarHostState): MediaMessenger {
    val globalNotice = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    return remember(globalNotice, hostState, scope) {
        MediaMessenger { message, isError ->
            if (globalNotice != null) {
                globalNotice.show(
                    severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                    message = message,
                    source = InfinityNoticeSource.MEDIA,
                )
            } else {
                scope.launch {
                    hostState.currentSnackbarData?.dismiss()
                    hostState.showSnackbar(MediaSnackbarVisuals(message, isError))
                }
            }
        }
    }
}

/** 媒体提示宿主：存在全站顶部通知宿主时直接退场，仅在无根宿主环境中保留底部 Snackbar 兜底。 */
@Composable
fun MediaSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    if (LocalInfinityNoticeController.current != null) return
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val isError = (data.visuals as? MediaSnackbarVisuals)?.isError == true
        InfinitySnackbar(
            data = InfinitySnackbarData(
                message = data.visuals.message,
                type = if (isError) SnackbarType.ERROR else SnackbarType.SUCCESS,
            ),
        )
    }
}

/** 媒体操作运行在应用级作用域：卡片滚出屏幕或查看器关闭不会中断正在进行的保存。 */
private val mediaActionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

/** 保存、分享、用其它应用打开、在文件管理器显示与复制路径，并把结果转为本地化提示。 */
@Stable
class MediaActionRunner internal constructor(
    private val actions: MediaFileActions,
    private val messenger: MediaMessenger,
) {
    fun save(available: MediaResolution.Available) = run(Res.string.media_save_failed) { actions.save(available) }
    fun share(available: MediaResolution.Available) = run(Res.string.media_share_failed) { actions.share(available) }
    fun openWith(available: MediaResolution.Available) = run(Res.string.media_open_failed) { actions.openWith(available) }
    fun revealInFileManager(available: MediaResolution.Available) = run(Res.string.media_open_failed) { actions.revealInFileManager(available) }
    fun copyPath(available: MediaResolution.Available) = run(Res.string.media_share_failed) { actions.copyPath(available) }

    private fun run(failureTemplate: StringResource, block: suspend () -> MediaActionResult) {
        mediaActionScope.launch {
            when (val result = block()) {
                is MediaActionResult.Saved -> messenger.show(getString(Res.string.media_saved_to, result.location), false)
                MediaActionResult.Launched -> Unit
                MediaActionResult.Cancelled -> Unit
                is MediaActionResult.Copied -> messenger.show(getString(Res.string.explorer_path_copied), false)
                is MediaActionResult.Failed -> {
                    val reason = getString(
                        when (result.failure) {
                            MediaActionFailure.UNAVAILABLE -> Res.string.media_failure_unavailable
                            MediaActionFailure.READ_FAILED -> Res.string.media_failure_read
                            MediaActionFailure.WRITE_FAILED -> Res.string.media_failure_write
                            MediaActionFailure.NO_APP -> Res.string.media_failure_no_app
                        },
                    )
                    messenger.show(getString(failureTemplate, reason), true)
                }
            }
        }
    }
}

@Composable
internal expect fun rememberPlatformFallbackMediaMessenger(): MediaMessenger

@Composable
fun rememberMediaActionRunner(environment: WorkspaceMediaEnvironment): MediaActionRunner {
    val actions = rememberPlatformMediaFileActions(environment)
    val messenger = LocalMediaMessenger.current
    val globalNotice = LocalInfinityNoticeController.current
    val fallbackMessenger = rememberPlatformFallbackMediaMessenger()
    return remember(actions, messenger, globalNotice, fallbackMessenger) {
        val resolvedMessenger = messenger
            ?: if (globalNotice != null) {
                MediaMessenger { message, isError ->
                    globalNotice.show(
                        severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                        message = message,
                        source = InfinityNoticeSource.MEDIA,
                    )
                }
            } else {
                fallbackMessenger
            }
        MediaActionRunner(
            actions = actions,
            messenger = resolvedMessenger,
        )
    }
}
