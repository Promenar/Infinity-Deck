package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：linux-cli-error-proto-v1
 * 评审范围：
 * 1. Linux 初始化引导页 & 管理页「附加软件包」新增默认推荐组「常用命令行工具」（17 项轻量 CLI + GNU 兼容套件）；
 * 2. 对话步骤工具错误卡分离展示「用户可读失败原因」与可折叠「模型纠偏提示」（保留扁平发丝边控件边界，严禁裸文字按钮）；
 * 3. 亮暗双色与 360dp / 1.3x 英文大字号排版校验。
 */
private data class ProtoLinuxPkg(
    val title: String,
    val subtitle: String,
    val installed: Boolean = false,
    val checked: Boolean = true,
    val badge: String? = null,
)

private val ProtoZhInstallPackages = listOf(
    ProtoLinuxPkg(
        title = "常用命令行工具",
        subtitle = "file、jq、zip、GNU 工具、sqlite 等 · 约需 36 MB",
        checked = true,
    ),
    ProtoLinuxPkg("git", "版本控制 · 约需 36 MB", checked = true),
    ProtoLinuxPkg("ripgrep（rg）", "快速搜索代码与文本 · 约需 8 MB", checked = true),
    ProtoLinuxPkg("Python 3（含 pip）", "运行脚本 · 约需 100 MB", checked = true),
    ProtoLinuxPkg("Node.js（含 npm）", "JavaScript 运行时 · 约需 100 MB", checked = true),
    ProtoLinuxPkg("FFmpeg", "音视频转码与处理 · 约需 160 MB", checked = true),
)

private val ProtoZhManagePackages = listOf(
    ProtoLinuxPkg(
        title = "常用命令行工具",
        subtitle = "file、jq、zip、GNU 工具、sqlite 等 · 约需 36 MB",
        installed = false,
        checked = true,
    ),
    ProtoLinuxPkg("git", "已安装", installed = true),
    ProtoLinuxPkg("ripgrep（rg）", "已安装", installed = true),
    ProtoLinuxPkg("Python 3（含 pip）", "已安装", installed = true),
    ProtoLinuxPkg("Node.js（含 npm）", "已安装", installed = true),
    ProtoLinuxPkg("FFmpeg", "已安装", installed = true),
)

private val ProtoEnManagePackages = listOf(
    ProtoLinuxPkg(
        title = "Common CLI tools",
        subtitle = "file, jq, zip, GNU utils, sqlite & more · needs about 36 MB",
        installed = false,
        checked = true,
    ),
    ProtoLinuxPkg("git", "Installed", installed = true),
    ProtoLinuxPkg("ripgrep (rg)", "Installed", installed = true),
)

@Composable
private fun ProtoThemeWrap(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            content()
        }
    }
}

@Composable
private fun ProtoPanelHeader(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProtoPhoneFrame(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, InfinityShapeTokens.Large)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), InfinityShapeTokens.Large)
            .padding(14.dp),
    ) {
        ProtoPanelHeader(title, subtitle)
        content()
    }
}

@Composable
private fun ProtoCheckboxRow(pkg: ProtoLinuxPkg) {
    InfinitySettingsRowLayout(
        title = pkg.title,
        subtitle = pkg.subtitle,
        subtitleMaxLines = 2,
        leadingContent = {
            Checkbox(checked = pkg.checked, onCheckedChange = null)
        },
        trailingContent = pkg.badge?.let { badge ->
            {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun ProtoInstalledRow(pkg: ProtoLinuxPkg) {
    InfinitySettingsRowLayout(
        title = pkg.title,
        subtitle = pkg.subtitle,
        leadingContent = {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.infinityDomainColors.success,
            )
        },
    )
}

@Composable
private fun ProtoToolStepShell(
    title: String,
    command: String,
    errorContent: @Composable () -> Unit,
    showFullOutputButton: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, InfinityShapeTokens.Medium)
            .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.55f), InfinityShapeTokens.Medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = InfinityShapeTokens.XSmall,
                color = colors.primary.copy(alpha = 0.16f),
            ) {
                Text(
                    text = "Linux",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(6.dp).background(colors.error, CircleShape))
                Text("失败", style = MaterialTheme.typography.labelSmall, color = colors.error)
            }
        }
        Text(
            text = command,
            style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp, lineHeight = 16.sp),
            color = colors.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainerLow, InfinityShapeTokens.Small)
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), InfinityShapeTokens.Small)
                .padding(8.dp),
        )
        errorContent()
        if (showFullOutputButton) {
            InfinityButton(
                text = "完整输出",
                icon = Icons.Rounded.OpenInNew,
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
            )
        }
    }
}

@Composable
private fun ProtoToolErrorCard(
    tags: List<String>,
    userMessage: String,
    details: String?,
    agentGuidance: String?,
    guidanceExpanded: Boolean,
    errorTitle: String = "执行失败",
    guidanceToggleLabel: String = "模型纠偏提示",
    guidanceHeaderLabel: String = "已发送给模型的提示",
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.error.copy(alpha = 0.08f), InfinityShapeTokens.Small)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfinityTagScrollRow(spacing = 6.dp) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(16.dp))
            Text(
                errorTitle,
                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.error,
            )
            tags.forEach { tag ->
                Text(
                    tag,
                    style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace, fontSize = 11.sp),
                    color = colors.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .background(colors.error.copy(alpha = 0.14f), InfinityShapeTokens.XSmall)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        if (userMessage.isNotBlank()) {
            Text(
                text = userMessage,
                style = InfinityTypography.bodySmall.forReading(),
                color = colors.onSurface,
            )
        }
        if (!details.isNullOrBlank()) {
            Text(
                text = details,
                style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLow, RoundedCornerShape(6.dp))
                    .padding(8.dp),
            )
        }
        if (!agentGuidance.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = {},
                    shape = CircleShape,
                    color = colors.surfaceContainerHigh.copy(alpha = 0.65f),
                    border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.8f)),
                    modifier = Modifier.heightIn(min = 32.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = guidanceToggleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            if (guidanceExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                if (guidanceExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainerLow.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = guidanceHeaderLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = agentGuidance,
                            style = InfinityTypography.bodySmall.forReading(),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "01 Linux 初始化与存量管理补装（深色）", widthDp = 860, heightDp = 1040, locale = "zh-rCN")
@Composable
fun LinuxCliError_01_InstallAndManageDark() {
    ProtoThemeWrap(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoPhoneFrame(
                title = "Linux 初始化引导页（新装默认全选）",
                subtitle = "新增「常用命令行工具」推荐附加组 · 17 项轻量 CLI + GNU 工具",
                modifier = Modifier.weight(1f),
            ) {
                InfinitySettingsSection(title = "安装内容", bottomSpacing = InfinitySpacing.Medium) {
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.Inventory2,
                        title = "Alpine Linux 3.24.3",
                        subtitle = "内置 · 解包后约 10 MB · 可离线安装",
                        subtitleMaxLines = 2,
                    )
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.Terminal,
                        title = "基础：bash、curl、证书",
                    )
                    ProtoZhInstallPackages.forEach { pkg ->
                        ProtoCheckboxRow(pkg)
                    }
                }
                InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.SdStorage,
                        title = "存储空间",
                        subtitle = "可用空间 118 GB，满足安装要求（需约 504 MB）",
                        subtitleMaxLines = 2,
                        trailingContent = {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.infinityDomainColors.success,
                            )
                        },
                    )
                }
                InfinityButton(
                    text = "安装 Linux 环境",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                )
            }

            ProtoPhoneFrame(
                title = "Linux 环境管理页（存量老设备）",
                subtitle = "自动检测未装的「常用命令行工具」，勾选后一键无损补装",
                modifier = Modifier.weight(1f),
            ) {
                InfinitySettingsSection(title = "附加软件包", bottomSpacing = InfinitySpacing.Large) {
                    ProtoZhManagePackages.forEach { pkg ->
                        if (pkg.installed) ProtoInstalledRow(pkg) else ProtoCheckboxRow(pkg)
                    }
                    InfinityButton(
                        text = "安装",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        modifier = Modifier
                            .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium)
                            .heightIn(min = 48.dp),
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "完整清单（apk 一次性安装，下载 ~4.6 MB / 占 ~21 MB）",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Surface(
                    shape = InfinityShapeTokens.Medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "探测与数据：file · jq · sqlite · tree · less · nano",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "归档与补丁：zip · unzip · patch · diffutils · tar · xz",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "GNU 参数兼容：coreutils · findutils · grep · sed · gawk",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "02 工具错误卡：原因与模型提示分离对比（深色）", widthDp = 860, heightDp = 1040, locale = "zh-rCN")
@Composable
fun LinuxCliError_02_ToolErrorCardCompareDark() {
    ProtoThemeWrap(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoPhoneFrame(
                title = "新版：用户原因与模型提示分离",
                subtitle = "主正文直白告知用户故障原因，模型纠偏提示默认折叠可按需展开",
                modifier = Modifier.weight(1f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProtoToolStepShell(
                        title = "转换主立绘为 keeper_main.png（默认折叠态）",
                        command = "cd /home/session/media/2026-12-06 && ffmpeg -y -loglevel error -i gen-2021-8470f2.jpg keeper_main.png && ls -l keeper_main.png && file keeper_main.png",
                        errorContent = {
                            ProtoToolErrorCard(
                                tags = listOf("exit 127"),
                                userMessage = "未找到命令 file（可通过 apk add file 安装）",
                                details = "-rw-------    1 root     root       1499638 Dec  6 20:21 keeper_main.png\n/bin/sh: file: not found",
                                agentGuidance = "可以用 apk add file 安装缺少的软件包（遵循命令审批）；不要改用其它运行环境。",
                                guidanceExpanded = false,
                            )
                        },
                    )

                    ProtoToolStepShell(
                        title = "展开「模型纠偏提示」后（遵循减少动态效果）",
                        command = "file keeper_main.png",
                        showFullOutputButton = false,
                        errorContent = {
                            ProtoToolErrorCard(
                                tags = listOf("exit 127"),
                                userMessage = "未找到命令 file（可通过 apk add file 安装）",
                                details = "/bin/sh: file: not found",
                                agentGuidance = "可以用 apk add file 安装缺少的软件包（遵循命令审批）；不要改用其它运行环境。",
                                guidanceExpanded = true,
                            )
                        },
                    )

                    ProtoToolErrorCard(
                        tags = listOf("exit 127"),
                        userMessage = "未找到命令 mystery（可用 apk search 查找对应软件包）",
                        details = "/bin/sh: mystery: not found",
                        agentGuidance = "可以用 apk search 查找软件包，再用 apk add 安装（遵循命令审批）；不要改用其它运行环境。",
                        guidanceExpanded = false,
                    )
                }
            }

            ProtoPhoneFrame(
                title = "现状对照 & 其它报错分离效果",
                subtitle = "对比原版直接把模型提示当报错正文的违和感，以及超时/认证分离示意",
                modifier = Modifier.weight(1f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "现状（修改前 · 手机原截屏）",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProtoToolErrorCard(
                        tags = listOf("exit 127"),
                        userMessage = "可以用 apk search 查找软件包，再用 apk add 安装（遵循命令审批）；不要改用其它运行环境。",
                        details = "-rw-------    1 root     root       1499638 Dec  6 20:21 keeper_main.png\n/bin/sh: file: not found",
                        agentGuidance = null,
                        guidanceExpanded = false,
                    )

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "新版 · 命令超时分离示意",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProtoToolErrorCard(
                        tags = listOf("EXEC_TIMEOUT", "timed_out"),
                        userMessage = "命令在 60 秒内未结束，已结束整个进程组。",
                        details = "building wheel for numpy ...",
                        agentGuidance = "命令在 60 秒内未结束，已结束整个进程组；会话私有索引已安排后台整理。可增大 timeout_seconds（最多 600）或拆分任务。",
                        guidanceExpanded = true,
                    )

                    Text(
                        text = "新版 · Git 凭据失效分离示意",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProtoToolErrorCard(
                        tags = listOf("exit 128"),
                        userMessage = "远端拒绝了已保存的令牌（HTTP 401），令牌可能已过期或被撤销，请在「设置 → 执行环境与连接 → Git 凭据」重新登录。",
                        details = "fatal: could not read Username for 'http://127.0.0.1:43123': terminal prompts disabled",
                        agentGuidance = "远端拒绝了已保存的令牌（HTTP 401），令牌可能已过期或被撤销。请让用户在 设置 → 执行环境与连接 → Git 凭据 中重新登录 GitHub 或更换该主机的令牌，不要重试这条命令；无需在 Linux 中另行登录。",
                        guidanceExpanded = false,
                    )
                }
            }
        }
    }
}

@Preview(name = "03 浅色主题与窄屏 1.3x 英文大字号压力验收", widthDp = 820, heightDp = 920, locale = "zh-rCN")
@Composable
fun LinuxCliError_03_LightAndNarrowFontScale() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14181F))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.weight(1.1f)) {
            ProtoThemeWrap(dark = false) {
                ProtoPhoneFrame(
                    title = "浅色主题验收",
                    subtitle = "核对云白底板下复选框、错误卡片与展开模型提示区的对比度",
                    modifier = Modifier.fillMaxSize(),
                ) {
                    InfinitySettingsSection(title = "附加软件包", bottomSpacing = InfinitySpacing.Medium) {
                        ProtoZhManagePackages.take(3).forEach { pkg ->
                            if (pkg.installed) ProtoInstalledRow(pkg) else ProtoCheckboxRow(pkg)
                        }
                        InfinityButton(
                            text = "安装",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            modifier = Modifier
                                .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small)
                                .heightIn(min = 44.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ProtoToolErrorCard(
                        tags = listOf("exit 127"),
                        userMessage = "未找到命令 file（可通过 apk add file 安装）",
                        details = "/bin/sh: file: not found",
                        agentGuidance = "可以用 apk add file 安装缺少的软件包（遵循命令审批）；不要改用其它运行环境。",
                        guidanceExpanded = true,
                    )
                }
            }
        }

        Box(modifier = Modifier.width(360.dp)) {
            ProtoThemeWrap(dark = true) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                    ProtoPhoneFrame(
                        title = "360dp · EN · 1.3x",
                        subtitle = "Stress test for narrow width & large font",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        InfinitySettingsSection(title = "Extra packages", bottomSpacing = InfinitySpacing.Medium) {
                            ProtoEnManagePackages.forEach { pkg ->
                                if (pkg.installed) ProtoInstalledRow(pkg) else ProtoCheckboxRow(pkg)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        ProtoToolErrorCard(
                            tags = listOf("exit 127"),
                            userMessage = "Command \"file\" not found (install with apk add file)",
                            details = "/bin/sh: file: not found",
                            agentGuidance = "Install the missing package with apk add file (subject to command approval). Do not switch execution environments.",
                            guidanceExpanded = true,
                            errorTitle = "Failed",
                            guidanceToggleLabel = "Agent guidance",
                            guidanceHeaderLabel = "Guidance sent to model",
                        )
                    }
                }
            }
        }
    }
}
