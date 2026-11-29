package com.promenar.infinity.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ComposerTextInset
import com.promenar.infinity.ui.chat.ScopeScreenSpec
import com.promenar.infinity.ui.chat.components.RunDockDot
import com.promenar.infinity.ui.chat.components.RunDockScope
import com.promenar.infinity.ui.chat.components.RunDockScopeMode
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography

/*
 * 隔离无状态视觉原型 v1：
 * 1) AddAgentDialog（创建新智能体）模型选择行：显示真实模型展示名与提供商副标题，消除原始 extra_<uuid> 暴露；
 * 2) RunDockRow（外屏 360dp / 1.3x 大字号）：步骤标题优先省略，完整保留「0/13 · 10:28」步数与计时不被腰斩。
 */

@Composable
private fun PrototypeAddAgentModelCard(
    modelDisplayName: String,
    providerName: String?,
    modelIdForBrand: String?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!modelIdForBrand.isNullOrBlank()) {
                ModelBrandIcon(
                    modelId = modelIdForBrand,
                    modifier = Modifier.size(20.dp),
                    contentDescription = null,
                    fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "模型",
                    style = InfinityTypography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = modelDisplayName,
                    style = InfinityTypography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!providerName.isNullOrBlank()) {
                    Text(
                        text = providerName,
                        style = InfinityTypography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PrototypeRunDockRow(
    label: String,
    meta: String,
    tone: RunDockTone,
    runningJobs: Int = 0,
) {
    val leading = runningJobs > 0 || tone == RunDockTone.DONE || tone == RunDockTone.PAUSED
    val fontScale = LocalDensity.current.fontScale
    val leadWidth = if (leading) (ComposerTextInset - 2.dp) + 28.dp + 6.dp else ComposerTextInset
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 有进度/计时后缀时适度提高文字区保留上限，让右侧点阵屏顺滑收缩至 MinWidthDp，保住完整数字。
        val maxLabelShare = if (meta.isNotBlank()) 0.56f else 0.44f
        val labelReserve = minOf(168.dp * fontScale, maxWidth * maxLabelShare) + leadWidth
        val scopeWidth = (maxWidth - labelReserve - 10.dp - 6.dp)
            .coerceIn(ScopeScreenSpec.MinWidthDp.dp, ScopeScreenSpec.MaxWidthDp.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(start = if (leading) ComposerTextInset - 2.dp else ComposerTextInset, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leading) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    if (runningJobs > 0) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text(
                            "$runningJobs",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    } else {
                        RunDockDot(tone)
                    }
                }
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            RunDockScope(
                mode = if (tone == RunDockTone.DONE) RunDockScopeMode.REST else RunDockScopeMode.LIVE,
                modifier = Modifier.width(scopeWidth),
            )
        }
    }
}

@Composable
private fun E2eUiFixesBoard(dark: Boolean) {
    val mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT
    InfinityTheme(preferences = InfinityThemePreferences(mode = mode, colorSource = InfinityColorSource.INFINITY)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "1. 创建新智能体 · 模型展示名修复",
                style = InfinityTypography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrototypeAddAgentModelCard(
                    modelDisplayName = "DeepSeek V4.1 Flash",
                    providerName = "DeepSeek 直连",
                    modelIdForBrand = "deepseek-v4.1-flash",
                )
                PrototypeAddAgentModelCard(
                    modelDisplayName = "Gemini 3.5 Flash Lite",
                    providerName = "Google Gemini",
                    modelIdForBrand = "gemini-3.5-flash-lite",
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "2. 外屏 RunDock · 两位数步数与 10+ 分钟计时防截断",
                style = InfinityTypography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    PrototypeRunDockRow(
                        label = "初始化 Git 与目录骨架",
                        meta = "0/13 · 10:28",
                        tone = RunDockTone.RUNNING,
                    )
                    PrototypeRunDockRow(
                        label = "运行 111 项单元测试与星图导出",
                        meta = "11/13 · 15:43",
                        tone = RunDockTone.RUNNING,
                        runningJobs = 1,
                    )
                    PrototypeRunDockRow(
                        label = "检查测试结果",
                        meta = "4/13 · 2:09",
                        tone = RunDockTone.RUNNING,
                    )
                    PrototypeRunDockRow(
                        label = "生成长视频超分导出任务",
                        meta = "12/13 · 1:05:42",
                        tone = RunDockTone.DONE,
                    )
                }
            }
        }
    }
}

@Preview(name = "外屏深色 360dp 1.0x", widthDp = 360, locale = "zh-rCN")
@Preview(name = "外屏深色 360dp 1.3x 大字", widthDp = 360, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun E2eUiFixesDarkPrototypePreview() = E2eUiFixesBoard(dark = true)

@Preview(name = "外屏浅色 360dp 1.0x", widthDp = 360, locale = "zh-rCN")
@Composable
fun E2eUiFixesLightPrototypePreview() = E2eUiFixesBoard(dark = false)
