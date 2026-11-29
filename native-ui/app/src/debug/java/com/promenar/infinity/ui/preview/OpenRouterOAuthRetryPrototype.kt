package com.promenar.infinity.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.welcome.OnboardingBackdrop
import com.promenar.infinity.ui.welcome.OnboardingCard
import com.promenar.infinity.ui.welcome.OnboardingType
import com.promenar.infinity.ui.welcome.onboardingFaintText

/**
 * OpenRouter OAuth 失败态（网络受阻 / 授权过期）高保真评审原型（隔离于 debug 源码）：
 * 1. 所有失败态均提供高优先级主按钮「重试」（携带刷新矢量图标），网络失败时直接复用已收到的未消费授权码在前景重换，过期则自动重开浏览器；
 * 2. 移除 Onboarding 失败区与下方代理提示卡中重复出现的「内置代理」按钮，统一保留单处代理入口；
 * 3. 错误标题改为准确表述「无法连接 openrouter.ai」，避免误导为本地等待超时。
 */
@Composable
private fun OpenRouterFailedOnboardingProtoCard(
    isNetwork: Boolean,
    english: Boolean,
    builtInProxyRunning: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (isNetwork) domain.warning else scheme.error

    val title = when {
        isNetwork && !english -> "无法连接 openrouter.ai"
        isNetwork && english -> "Unable to reach openrouter.ai"
        !isNetwork && !english -> "授权已过期或被拒绝"
        else -> "Authorization expired or rejected"
    }
    val desc = when {
        isNetwork && !english -> "授权后未能连上 OpenRouter 接口，请检查网络或开启内置代理后点击重试，也可切换提供商。"
        isNetwork && english -> "Could not reach OpenRouter to finish sign-in. Check your network or Built-In Proxy and tap Retry, or switch presets."
        !isNetwork && !english -> "请点击重试重新发起 OpenRouter 一键登录。"
        else -> "Tap Retry to start OpenRouter sign-in again."
    }
    val retryLabel = if (english) "Retry" else "重试"
    val switchLabel = if (english) "Switch preset" else "切换提供商"
    val manualLabel = if (english) "Paste API key" else "手动粘贴密钥"
    val proxyTitle = when {
        builtInProxyRunning && !english -> "内置代理已开启"
        builtInProxyRunning && english -> "Built-In Proxy active"
        !english -> "海外提供商 · 中国大陆建议配合代理"
        else -> "Global provider · Proxy recommended in China"
    }
    val proxyDesc = if (english) {
        "OAuth key exchange and global models automatically use Built-In Proxy or system proxy."
    } else {
        "授权换取密钥与调用海外模型自动走内置代理或系统代理"
    }
    val proxyAction = if (english) "Built-In Proxy" else "内置代理"
    val privacyNote = if (english) {
        "OAuth 2.0 PKCE · Direct to openrouter.ai, key stored locally in Android Keystore."
    } else {
        "直连 OpenRouter 官方授权页，不触碰账号密码，不经第三方中转。"
    }

    OnboardingCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.padding(top = 2.dp).size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isNetwork) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = desc,
                            style = OnboardingType.caption(),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                Button(
                    onClick = {},
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = retryLabel,
                        style = OnboardingType.button(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {},
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    ) {
                        Text(
                            text = switchLabel,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                    OutlinedButton(
                        onClick = {},
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    ) {
                        Text(
                            text = manualLabel,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (builtInProxyRunning) domain.success else domain.warning).copy(alpha = 0.10f),
                border = BorderStroke(
                    0.8.dp,
                    (if (builtInProxyRunning) domain.success else domain.warning).copy(alpha = 0.30f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (builtInProxyRunning) domain.success else domain.warning,
                            modifier = Modifier.padding(top = 2.dp).size(18.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = proxyTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = proxyDesc,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = {},
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.align(Alignment.End).heightIn(min = 32.dp),
                    ) {
                        Text(
                            text = proxyAction,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = onboardingFaintText, modifier = Modifier.size(14.dp))
                Text(
                    text = privacyNote,
                    style = OnboardingType.caption().copy(fontSize = 11.sp),
                    color = onboardingFaintText,
                )
            }
        }
    }
}

@Composable
private fun ProviderFormOpenRouterFailedProtoBanner(
    isNetwork: Boolean,
    english: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val tint = if (isNetwork) domain.warning else scheme.error
    val title = when {
        isNetwork && !english -> "无法连接 openrouter.ai"
        isNetwork && english -> "Unable to reach openrouter.ai"
        !isNetwork && !english -> "授权码已过期或被拒绝，请重试。"
        else -> "Authorization expired or rejected. Please retry."
    }
    val desc = if (english) {
        "Could not reach OpenRouter to finish sign-in. Check your network or Built-In Proxy and tap Retry."
    } else {
        "授权后未能连上 OpenRouter 接口，请检查网络或开启内置代理后点击重试。"
    }
    val proxyAction = if (english) "Built-In Proxy" else "内置代理"
    val retryLabel = if (english) "Retry" else "重试"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(0.8.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isNetwork) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
        }
        if (isNetwork) {
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isNetwork) {
                OutlinedButton(
                    onClick = {},
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                ) {
                    Text(proxyAction, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
            FilledTonalButton(
                onClick = {},
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f).heightIn(min = 36.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(retryLabel, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Preview(
    name = "Onboarding OAuth Failed Dark CN",
    widthDp = 360,
    heightDp = 760,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun OpenRouterOAuthFailedOnboardingDarkCnPreview() {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.DARK,
            colorSource = InfinityColorSource.INFINITY,
            pureBlack = true,
        ),
    ) {
        OnboardingBackdrop(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "引导页 · OpenRouter 失败态（网络受阻）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OpenRouterFailedOnboardingProtoCard(isNetwork = true, english = false, builtInProxyRunning = false)
                Text(
                    text = "设置页 · 添加提供商横幅失败态",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProviderFormOpenRouterFailedProtoBanner(isNetwork = true, english = false)
            }
        }
    }
}

@Preview(
    name = "Onboarding OAuth Failed EN 1.3x",
    widthDp = 360,
    heightDp = 820,
    locale = "en",
    fontScale = 1.3f,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun OpenRouterOAuthFailedOnboardingEnLargeFontPreview() {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.DARK,
            colorSource = InfinityColorSource.INFINITY,
            pureBlack = true,
        ),
    ) {
        OnboardingBackdrop(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OpenRouterFailedOnboardingProtoCard(isNetwork = true, english = true, builtInProxyRunning = true)
                ProviderFormOpenRouterFailedProtoBanner(isNetwork = true, english = true)
            }
        }
    }
}

@Preview(
    name = "Provider Form OAuth Failed Light CN",
    widthDp = 360,
    heightDp = 420,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Composable
fun OpenRouterOAuthFailedProviderFormLightCnPreview() {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "浅色主题 · 网络失败态",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProviderFormOpenRouterFailedProtoBanner(isNetwork = true, english = false)
                Text(
                    text = "浅色主题 · 授权过期态",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProviderFormOpenRouterFailedProtoBanner(isNetwork = false, english = false)
            }
        }
    }
}
