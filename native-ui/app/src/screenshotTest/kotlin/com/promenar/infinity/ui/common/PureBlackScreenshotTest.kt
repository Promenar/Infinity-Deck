package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.ui.settings.PureBlackToggle
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/** 同一组正式组件核对系统明暗与用户纯黑偏好相互独立。 */
@Composable
internal fun SystemSurfaceSample(
    appearance: InfinityAppearance,
    dark: Boolean,
    black: Boolean,
    change: (Boolean) -> Unit = {},
) {
    InfinityTheme(
        darkTheme = dark,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.SYSTEM, appearance = appearance, pureBlack = black),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PureBlackToggle(black, change)
                InfinityTextField("日常协作", {}, Modifier.fillMaxWidth())
                InfinityActionMenuSurface(modifier = Modifier.fillMaxWidth()) {
                    InfinityMenuItem({ Text("跟随系统") }, {}, selected = true)
                    InfinityMenuItem({ Text("浅色") }, {}, selected = false)
                    InfinityMenuItem({ Text("深色") }, {}, selected = false)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, androidx.compose.ui.Alignment.End)) {
                    InfinityButton("取消", {})
                    InfinityButton("保存", {}, variant = InfinityButtonVariant.Primary)
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "经典 跟随系统 纯黑", widthDp = 360, heightDp = 446, locale = "zh-rCN")
@Composable
fun systemBlackClassic() = SystemSurfaceSample(InfinityAppearance.CLASSIC, dark = true, black = true)

@PreviewTest
@Preview(name = "云银 跟随系统 纯黑", widthDp = 360, heightDp = 446, locale = "zh-rCN")
@Composable
fun systemBlackSilver() = SystemSurfaceSample(InfinityAppearance.SILVER, dark = true, black = true)

@PreviewTest
@Preview(name = "云银 跟随系统 深色", widthDp = 360, heightDp = 446, locale = "zh-rCN")
@Composable
fun systemDarkSilver() = SystemSurfaceSample(InfinityAppearance.SILVER, dark = true, black = false)

@PreviewTest
@Preview(name = "经典 跟随系统 浅色保留纯黑偏好", widthDp = 360, heightDp = 446, locale = "zh-rCN")
@Composable
fun systemDayClassic() = SystemSurfaceSample(InfinityAppearance.CLASSIC, dark = false, black = true)
