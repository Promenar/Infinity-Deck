package com.promenar.infinity.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.CompactOutlinedTextField
import com.promenar.infinity.ui.common.InfinityChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityPureDarkTheme
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.welcome.OnboardingBackdrop
import com.promenar.infinity.ui.welcome.OnboardingCard
import com.promenar.infinity.ui.welcome.OnboardingDimens
import com.promenar.infinity.ui.welcome.OnboardingHeading
import com.promenar.infinity.ui.welcome.OnboardingPrimaryButton
import com.promenar.infinity.ui.welcome.OnboardingProgressBar
import com.promenar.infinity.ui.welcome.OnboardingSkipTextButton
import com.promenar.infinity.ui.welcome.OnboardingStepPage
import com.promenar.infinity.ui.welcome.OnboardingType
import com.promenar.infinity.ui.welcome.OnboardingWordmark
import com.promenar.infinity.ui.welcome.onboardingCardColor
import com.promenar.infinity.ui.welcome.onboardingFaintText
import com.promenar.infinity.ui.welcome.onboardingLineColor

/**
 * 隔离高保真原型：`onboarding-skip-v3`（已按用户确认采用引导页跳过特例：无底纹、无边框轻文字）
 *
 * 确认范围：
 * 1. 「准备就绪（FIRST_CHAT）」与「创建智能体（AGENT）」底部主按钮下方均居中复用 `OnboardingSkipTextButton`：
 *    零底纹、零边框、弱化 `onSurfaceVariant` 轻文字，保留 48dp 最小触控热区、按压缩放、涟漪与触觉反馈。
 * 2. 仅豁免引导页跳过操作，不放宽全站其它页面按钮门禁。
 */
@Composable
private fun OnboardingSkipProtoSurface(content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.DARK,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        InfinityPureDarkTheme {
            OnboardingBackdrop {
                content()
            }
        }
    }
}

@Composable
private fun ProtoOnboardingTopBar(showBack: Boolean, linuxReadyLabel: String) {
    val success = MaterialTheme.infinityDomainColors.success
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (showBack) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = {},
            shape = CircleShape,
            color = onboardingCardColor,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(1.dp, onboardingLineColor),
        ) {
            Row(
                Modifier
                    .heightIn(min = 30.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    Modifier
                        .size(14.dp)
                        .background(success, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(10.dp))
                }
                Text(linuxReadyLabel, style = OnboardingType.caption(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ProtoReadyCheckRow(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.infinityDomainColors.success,
                modifier = Modifier.size(18.dp),
            )
        }
        InfinityScrollingLine(Modifier.weight(1f)) {
            Text(text, style = OnboardingType.rowTitle().copy(fontSize = 14.sp), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ProtoOnboardingSkipReadyContent(
    title: String,
    subtitle: String,
    checks: List<String>,
    primaryLabel: String,
    skipLabel: String,
    linuxCapsuleLabel: String,
) {
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        ProtoOnboardingTopBar(showBack = false, linuxReadyLabel = linuxCapsuleLabel)
        OnboardingStepPage(
            footer = {
                OnboardingPrimaryButton(onClick = {}) {
                    Text(primaryLabel, style = OnboardingType.button())
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OnboardingSkipTextButton(
                        text = skipLabel,
                        onClick = {},
                    )
                }
            },
        ) {
            OnboardingWordmark(Modifier.fillMaxWidth().height(170.dp))
            OnboardingHeading(title, subtitle, centered = true)
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                checks.forEach { ProtoReadyCheckRow(it) }
            }
        }
    }
}

@Composable
private fun ProtoOnboardingSkipAgentContent() {
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        ProtoOnboardingTopBar(showBack = true, linuxReadyLabel = "Linux 已就绪")
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OnboardingDimens.PageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OnboardingWordmark(Modifier.offset(x = (-12).dp).size(176.dp, 64.dp))
            InfinityMetaLine(
                segments = listOf("第 4 步，共 4 步", "创建智能体"),
                style = OnboardingType.eyebrow(),
                color = onboardingFaintText,
            )
            OnboardingProgressBar(count = 4, current = 3)
        }
        OnboardingStepPage(
            footer = {
                OnboardingPrimaryButton(onClick = {}) {
                    Text("创建智能体", style = OnboardingType.button())
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OnboardingSkipTextButton(
                        text = "跳过，进入应用",
                        onClick = {},
                    )
                }
            },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(64.dp)
                        .background(
                            Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("助", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
            OnboardingHeading("创建你的第一个智能体", "起个名字，它会用你刚才选的模型开始工作。", centered = true)
            CompactOutlinedTextField(
                value = "",
                onValueChange = {},
                label = "智能体名称",
                placeholder = "通用助手",
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTagScrollRow(spacing = InfinitySpacing.Small) {
                listOf("研究助手", "编程搭档", "写作编辑").forEach { label ->
                    InfinityChip(label = label, onClick = {}, selected = false)
                }
            }
            OnboardingCard {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("模型", style = OnboardingType.body(), color = onboardingFaintText)
                        Text("DeepSeek V4.1 Flash", style = OnboardingType.body(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("运行环境", style = OnboardingType.body(), color = onboardingFaintText)
                        Text("内置 Linux 已就绪", style = OnboardingType.body(), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Preview(name = "引导就绪页·中文竖屏", widthDp = 360, heightDp = 800, locale = "zh-rCN", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun OnboardingSkipReadyPhoneZhPreview() {
    OnboardingSkipProtoSurface {
        ProtoOnboardingSkipReadyContent(
            title = "准备就绪",
            subtitle = "发送第一条消息完成设置",
            checks = listOf(
                "已连接 NEWAPI",
                "模型 DeepSeek V4.1 Flash",
                "智能体「编程搭档」",
                "Linux 环境已就绪",
            ),
            primaryLabel = "开始第一次对话",
            skipLabel = "跳过，进入应用",
            linuxCapsuleLabel = "Linux 已就绪",
        )
    }
}

@Preview(name = "引导创建智能体页·中文竖屏", widthDp = 360, heightDp = 800, locale = "zh-rCN", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun OnboardingSkipAgentPhoneZhPreview() {
    OnboardingSkipProtoSurface {
        ProtoOnboardingSkipAgentContent()
    }
}

@Preview(name = "引导就绪页·英文窄屏 1.3x", widthDp = 360, heightDp = 800, locale = "en", fontScale = 1.3f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun OnboardingSkipReadyEnLargeFontPreview() {
    OnboardingSkipProtoSurface {
        ProtoOnboardingSkipReadyContent(
            title = "You're all set",
            subtitle = "Send your first message to finish setup",
            checks = listOf(
                "Connected to OpenAI",
                "Model GPT-5.1",
                "Agent \"Research aide\"",
                "Linux environment ready",
            ),
            primaryLabel = "Start your first chat",
            skipLabel = "Skip to app",
            linuxCapsuleLabel = "Linux ready",
        )
    }
}
