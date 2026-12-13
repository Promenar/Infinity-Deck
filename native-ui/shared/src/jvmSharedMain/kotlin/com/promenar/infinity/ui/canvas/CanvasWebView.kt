package com.promenar.infinity.ui.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_scripts_unavailable
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.stringResource

internal const val CANVAS_VISUAL_READY_TIMEOUT_MS = 1_200L
internal const val CANVAS_VEIL_FADE_DURATION_MS = 120

/** 根据宿主生命周期同步暂停或恢复画布 WebView，避免含 `requestAnimationFrame` 的画布退后台后继续空转 GPU。 */
internal fun dispatchCanvasWebViewLifecycleEvent(
    event: Lifecycle.Event,
    onPause: () -> Unit,
    onResume: () -> Unit,
) {
    when (event) {
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> onPause()
        Lifecycle.Event.ON_RESUME -> onResume()
        else -> Unit
    }
}

internal expect fun platformDefaultCanvasScriptsAllowed(): Boolean

/** 进程级缓存当前平台 WebView 是否满足画布原生连接隔离要求，避免每张画布卡片重复查询。 */
object CanvasWebViewSupport {
    @Volatile
    private var cachedScriptsAllowed: Boolean? = null

    @Volatile
    private var testPackageInfoProvider: (() -> Pair<String?, String?>?)? = null

    fun scriptsAllowed(): Boolean {
        cachedScriptsAllowed?.let { return it }
        synchronized(this) {
            cachedScriptsAllowed?.let { return it }
            val override = testPackageInfoProvider
            val supported = runCatching {
                if (override != null) {
                    val info = override()
                    supportsCanvasNetworkIsolation(info?.first, info?.second)
                } else {
                    platformDefaultCanvasScriptsAllowed()
                }
            }.getOrDefault(false)
            cachedScriptsAllowed = supported
            return supported
        }
    }

    internal fun setPackageInfoProviderForTesting(provider: () -> Pair<String?, String?>?) {
        synchronized(this) {
            testPackageInfoProvider = provider
            cachedScriptsAllowed = null
        }
    }

    internal fun resetForTesting() {
        synchronized(this) {
            testPackageInfoProvider = null
            cachedScriptsAllowed = null
        }
    }
}

/** 画布独占实例，不借用富内容池；预览完全让出触摸，只有全屏可交互。 */
@Composable
fun CanvasWebView(
    html: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    readOnly: Boolean = false,
    onInsertText: (String) -> Unit = {},
    /** 原型屏间链接（`infinity-screen:<屏幕 ID>`）被点按时回调；为空时这类链接与其它导航一样被拦下。 */
    onScreenLink: ((String) -> Unit)? = null,
    /** 首帧揭幕前的遮罩幕布是否居中显示柔和加载态，适用于全屏查看衔接文档加载过渡。 */
    showLoadingIndicator: Boolean = false,
) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
        return
    }
    val scriptsAllowed = remember { CanvasWebViewSupport.scriptsAllowed() }
    val palette = rememberRichContentPalette()
    val bridgeEnabled = scriptsAllowed && interactive && !readOnly
    val prepareKey = Triple(html, palette, bridgeEnabled)
    val cachedPrepared = remember(html, palette, bridgeEnabled) {
        peekPreparedCanvasDocument(html, palette, bridgeEnabled)
    }
    val asyncPrepared by produceState<Pair<Triple<String, RichContentPalette, Boolean>, PreparedCanvasDocument>?>(
        initialValue = null,
        html,
        palette,
        bridgeEnabled,
    ) {
        if (cachedPrepared == null) {
            val computed = prepareCanvasDocument(html, palette, bridgeEnabled)
            value = prepareKey to computed
        }
    }
    val prepared = cachedPrepared ?: asyncPrepared?.takeIf { it.first == prepareKey }?.second

    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        if (!scriptsAllowed) {
            Text(
                text = stringResource(Res.string.canvas_scripts_unavailable),
                style = InfinityTypography.bodySmall,
                modifier = Modifier.padding(12.dp),
            )
        }
        PlatformCanvasWebView(
            prepared = prepared,
            palette = palette,
            scriptsAllowed = scriptsAllowed,
            interactive = interactive,
            onInsertText = onInsertText,
            onScreenLink = onScreenLink,
            showLoadingIndicator = showLoadingIndicator,
            modifier = Modifier.fillMaxSize().weight(1f),
        )
    }
}

@Composable
internal expect fun PlatformCanvasWebView(
    prepared: PreparedCanvasDocument?,
    palette: RichContentPalette,
    scriptsAllowed: Boolean,
    interactive: Boolean,
    onInsertText: (String) -> Unit,
    onScreenLink: ((String) -> Unit)?,
    showLoadingIndicator: Boolean,
    modifier: Modifier,
)
