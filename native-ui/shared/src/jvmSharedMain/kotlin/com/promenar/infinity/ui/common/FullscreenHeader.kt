package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.shared_btn_close
import org.jetbrains.compose.resources.stringResource

/** 只给覆盖整个窗口的桌面顶栏留出原生控制区，嵌入式面板仍沿用自己的边距。 */
@Composable
internal fun Modifier.desktopFullscreenPadding(): Modifier =
    padding(start = if (LocalPlatformCapabilities.current.supportsNativeMacWindowChrome) 84.dp else 16.dp, end = 8.dp)

@Composable
internal fun FullscreenExitButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = stringResource(Res.string.shared_btn_close),
    navigateUp: Boolean = false,
) {
    val desktop = LocalPlatformCapabilities.current.isDesktop
    InfinityIconButton(
        icon = if (navigateUp) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
        contentDescription = contentDescription,
        variant = InfinityIconButtonVariant.Surface,
        size = InfinityIconButtonSize.Compact,
        modifier = modifier.size(if (desktop) 40.dp else 48.dp),
        enabled = enabled,
        onClick = onClick,
    )
}

/** 安全区由 Compose 逐层消费，父级已避让的部分不重复添加。 */
@Composable
internal fun Modifier.fullscreenTopInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))

/** 位于屏幕两侧的工具避让横屏挖孔和系统导航，图片和视频仍可铺满背景。 */
@Composable
internal fun Modifier.fullscreenSideInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

/** 正文在顶栏下方，只处理侧边挖孔和底部导航区。 */
@Composable
internal fun Modifier.fullscreenBodyInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))

private val mobileHeaderHeight: Dp
    @Composable get() = if (LocalDensity.current.fontScale >= 1.25f) 64.dp else 56.dp

/** 无标题的沉浸窗口也沿用同一条关闭按钮中心线。 */
@Composable
internal fun Modifier.mobileFullscreenExitPadding(): Modifier =
    fullscreenTopInsets().padding(start = 6.dp, top = (mobileHeaderHeight - 48.dp) / 2)

/** 移动端左侧关闭或返回，桌面端右侧关闭。窗口保留原有的退出确认。 */
@Composable
internal fun FullscreenHeader(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    closeLabel: String = stringResource(Res.string.shared_btn_close),
    closeModifier: Modifier = Modifier,
    closeEnabled: Boolean = true,
    desktopHeight: Dp = 56.dp,
    desktopGap: Dp = 0.dp,
    immersive: Boolean = false,
    mobileBack: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val minimum = if (desktop) desktopHeight else mobileHeaderHeight
    val background = when {
        desktop -> Color.Transparent
        immersive -> MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Row(
        modifier = modifier.fillMaxWidth().background(background).fullscreenTopInsets().heightIn(min = minimum)
            .then(if (desktop) Modifier.desktopFullscreenPadding() else Modifier.padding(start = 6.dp, end = 10.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (desktop) desktopGap else 4.dp),
    ) {
        if (!desktop) {
            FullscreenExitButton(
                onClick = mobileBack ?: onClose,
                modifier = closeModifier,
                enabled = closeEnabled,
                contentDescription = closeLabel,
                navigateUp = mobileBack != null,
            )
        }
        content()
        if (desktop) FullscreenExitButton(onClose, closeModifier, closeEnabled, closeLabel)
    }
}
