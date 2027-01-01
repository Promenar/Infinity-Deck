package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.ui.chat.LedMorphWordmark
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

@Composable
private fun CanvasPreview(dark: Boolean = false, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            appearance = InfinityAppearance.SILVER,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@PreviewTest
@Preview(name = "菜单 窄屏大字", widthDp = 320, heightDp = 300, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun actionsNarrow() = CanvasPreview {
    StaticMenuPanel {
        InfinityMenuItem({ Text("复制") }, {}, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, shortcut = "⌘C")
        InfinityMenuItem({ Text("重命名") }, {}, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
        InfinityMenuDivider()
        InfinityMenuItem({ Text("删除") }, {}, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, destructive = true)
    }
}

@PreviewTest
@Preview(name = "灯珠字标 深", widthDp = 390, heightDp = 360, locale = "zh-rCN")
@Composable
fun ledWordmarkDark() = CanvasPreview(dark = true) {
    LedMorphWordmark(Modifier.fillMaxSize(), centerFraction = .5f)
}

@PreviewTest
@Preview(name = "资料无结果", widthDp = 320, heightDp = 380, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun emptyFileResults() = CanvasPreview {
    InfinityPageState(PageStateScene.Files, PageStateKind.NoResults, "没有匹配的文件")
}

@PreviewTest
@Preview(name = "内屏 技能离线", widthDp = 840, heightDp = 560, locale = "zh-rCN")
@Composable
fun offlineSkillsFold() = CanvasPreview(dark = true) {
    InfinityPageState(PageStateScene.Skills, PageStateKind.Offline, "网络连接不可用")
}

@PreviewTest
@Preview(name = "剧场空列表 横向短窗", widthDp = 680, heightDp = 182, locale = "zh-rCN")
@Composable
fun emptyTheaterCompact() = CanvasPreview {
    InfinityPageState(PageStateScene.Theater, PageStateKind.Empty, "暂无房间")
}
