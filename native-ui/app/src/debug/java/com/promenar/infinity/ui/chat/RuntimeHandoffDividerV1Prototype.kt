package com.promenar.infinity.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography

/*
 * 跨平台/跨运行环境时间线分割线高保真隔离原型 v1.1（仅显示平台与运行环境，不暴露 PKH110 等原始设备型号）：
 * 1. 复用现有 CompactionTimelineDividerFrame（36dp 居中细轨 + 0.5dp 左右发丝分割线），与上下文压缩分割线保持统一极简语言；
 * 2. 图标采用 13dp 单色矢量 Icons.Rounded.Devices（零 Emoji），仅展示简洁平台切换标签：
 *    - 跨平台切换：macOS → Android Linux / Android Linux → macOS
 *    - 同平台换设备（如两台 Android 手机互切）：切换设备 · Android Linux
 *    - 同设备切换运行模式：运行环境已切换 · Android 内置
 * 3. 在 360dp 窄屏与 1.3x 大字号下均完整单行零截断；纯由 turn_context 中的 TurnRuntimeSnapshot 派生，零额外数据库消息行。
 */

@Composable
private fun RuntimeHandoffTimelineDividerProto(
    segments: List<String>,
    modifier: Modifier = Modifier,
) {
    CompactionTimelineDividerFrame(
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Devices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp),
            )
            InfinityMetaLine(
                segments = segments,
                style = InfinityTypography.labelSmall.copy(
                    fontSize = 12.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProtoUserBubble(text: String) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .widthIn(max = 276.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ProtoAssistantReply(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    )
}

@Composable
private fun RuntimeHandoffProtoCanvas(
    darkTheme: Boolean,
    english: Boolean = false,
) {
    val prefs = InfinityThemePreferences(
        mode = if (darkTheme) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = darkTheme,
        colorSource = InfinityColorSource.INFINITY,
    )
    InfinityTheme(darkTheme = darkTheme, preferences = prefs) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProtoAssistantReply(
                if (english) {
                    "Verified Homebrew ffmpeg, rg and TMPDIR on macOS Seatbelt sandbox. Ready for the next step."
                } else {
                    "已在 macOS Seatbelt 沙箱完成工具链、TMPDIR 与 Git 直连核验，可以继续处理后续素材。"
                },
            )

            // 1) 跨平台切换：macOS → Android Linux
            RuntimeHandoffTimelineDividerProto(
                segments = listOf("macOS → Android Linux"),
            )

            ProtoUserBubble(
                if (english) {
                    "Continue checking the remote backup script from my phone."
                } else {
                    "在手机上顺手帮我核对一下刚才那份备份脚本。"
                },
            )

            ProtoAssistantReply(
                if (english) {
                    "Switched to Android Linux (/workspace). Checking the script with local tools now."
                } else {
                    "已切回 Android Linux（/workspace），按手机端环境直接核对脚本并沿用原有任务进度。"
                },
            )

            // 2) 跨平台切回：Android Linux → macOS
            RuntimeHandoffTimelineDividerProto(
                segments = listOf("Android Linux → macOS"),
            )

            ProtoUserBubble(
                if (english) {
                    "Back on Mac now, run the full export build."
                } else {
                    "回到电脑前了，开始跑完整导出构建。"
                },
            )

            // 3) 同平台换设备（例如两台 Android 手机间同步续作）
            RuntimeHandoffTimelineDividerProto(
                segments = if (english) {
                    listOf("Device switched", "Android Linux")
                } else {
                    listOf("已切换设备", "Android Linux")
                },
            )

            // 4) 同设备切换运行模式
            RuntimeHandoffTimelineDividerProto(
                segments = if (english) {
                    listOf("Runtime switched", "Android Built-in")
                } else {
                    listOf("运行环境已切换", "Android 内置")
                },
            )

            // 与既有上下文压缩分割线并列对照视觉节奏与线宽一致性
            ContextCompactionTimelineDivider(delta = "155.1k → 76.9k")
        }
    }
}

@Preview(name = "Dark 360dp Narrow v1.1", widthDp = 360, heightDp = 660, locale = "zh-rCN", showBackground = true)
@Composable
fun RuntimeHandoffDividerDarkNarrowPreview() {
    RuntimeHandoffProtoCanvas(darkTheme = true)
}

@Preview(name = "Light 411dp Standard v1.1", widthDp = 411, heightDp = 660, locale = "zh-rCN", showBackground = true)
@Composable
fun RuntimeHandoffDividerLightStandardPreview() {
    RuntimeHandoffProtoCanvas(darkTheme = false)
}

@Preview(name = "Dark 360dp 1.3x v1.1", widthDp = 360, heightDp = 640, fontScale = 1.3f, locale = "zh-rCN", showBackground = true)
@Composable
fun RuntimeHandoffDividerLargeFontStressPreview() {
    RuntimeHandoffProtoCanvas(darkTheme = true)
}

@Preview(name = "English 360dp Dark v1.1", widthDp = 360, heightDp = 640, showBackground = true)
@Composable
fun RuntimeHandoffDividerEnglishPreview() {
    RuntimeHandoffProtoCanvas(darkTheme = true, english = true)
}
