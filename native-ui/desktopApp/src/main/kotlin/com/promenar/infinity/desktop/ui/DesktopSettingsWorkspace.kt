package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopCredentialSummary
import com.promenar.infinity.desktop.service.DesktopModelEntry
import com.promenar.infinity.desktop.service.DesktopProtocolType
import com.promenar.infinity.desktop.service.DesktopProviderDraft
import com.promenar.infinity.desktop.service.MacSeatbeltTier
import com.promenar.infinity.ui.theme.InfinityPresetColors
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

private data class SettingsCategoryItem(val title: String, val subtitle: String)

private val settingsCategories = listOf(
    SettingsCategoryItem("宿主终端与沙盒", "Seatbelt 三档隔离与 zsh 路径"),
    SettingsCategoryItem("外观与主题", "黑曜石纯黑 · 冰蓝主色 · 毛玻璃"),
    SettingsCategoryItem("提供商与用量监控", "自定义单价与提供商聚合统计"),
    SettingsCategoryItem("凭据库与 SSH", "由 macOS 系统钥匙串加密托管"),
    SettingsCategoryItem("跨设备同步与备份", "同内网直连与 v3 加密互导"),
    SettingsCategoryItem("关于", "版本信息与 Apple Silicon 原生桥"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopSettingsWorkspace(
    graph: DesktopAppGraph,
    onNavigateToSync: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val settings by graph.settingsStore.state.collectAsState()
    val providersState by graph.providerStore.state.collectAsState()
    val usageSnapshot by graph.usageStore.snapshot.collectAsState()

    var selectedCategory by remember { mutableIntStateOf(0) }
    var credentials by remember { mutableStateOf<List<DesktopCredentialSummary>>(emptyList()) }
    var showAddProviderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedCategory, providersState) {
        if (selectedCategory == 3) {
            credentials = runCatching { graph.listCredentialsSummary() }.getOrDefault(emptyList())
        }
    }

    Row(Modifier.fillMaxSize()) {
        // 1. 左栏（272dp）：双栏设置导航（干净隐藏 Android 专属 Linux / Tailscale / 内置代理 / FFmpeg）
        Column(
            modifier = Modifier
                .width(272.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest.copy(alpha = if (settings.frostedSidebar) 0.72f else 1f))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopOneLine("设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            DesktopListGroup {
                settingsCategories.forEachIndexed { idx, cat ->
                    val active = idx == selectedCategory
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .semantics { selected = active }
                            .clickable(role = Role.Tab) { selectedCategory = idx }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        DesktopOneLine(
                            cat.title,
                            color = if (active) scheme.primary else scheme.onSurface,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                        DesktopOneLine(cat.subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    if (idx < settingsCategories.lastIndex) DesktopHairline()
                }
            }
            Text(
                text = "已自动隐藏 Android 专属内置 Linux、Tailscale、代理与打包 FFmpeg 项。",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
            )
        }
        DesktopVerticalDivider()

        // 2. 右栏：当前分类详情舞台
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            val activeCat = settingsCategories[selectedCategory]
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(activeCat.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val subtitle = when (selectedCategory) {
                        0 -> "macOS 原生 Seatbelt (/usr/bin/sandbox-exec) 隔离边界"
                        1 -> "与 Android 1:1 共享 HCT TONAL_SPOT 色彩算法与纯黑基底"
                        2 -> "密钥统一存入 macOS 系统钥匙串，用量支持提供商与模型双维度统计"
                        3 -> "仅展示脱敏凭据元数据，绝不回显明文密钥与私钥"
                        4 -> "TLS 1.3 同内网扫码直连与离线 v3 加密归档"
                        else -> "Infinity Deck for macOS · Compose Multiplatform 1.12.2"
                    }
                    DesktopOneLine(subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                DesktopBadge("macOS arm64 · Keychain 已就绪", tone = DesktopBadgeTone.SUCCESS)
            }
            DesktopHairline()

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    when (selectedCategory) {
                        0 -> SettingsSandboxPane(
                            tier = settings.defaultSeatbeltTier,
                            shell = settings.defaultShell,
                            workspaceRoot = settings.workspaceRootPath,
                            onSelectTier = { next ->
                                scope.launch {
                                    graph.settingsStore.setDefaultSeatbeltTier(next)
                                    onShowNotice("默认执行安全档位已切换为「${seatbeltTierLabel(next)}」")
                                }
                            },
                        )

                        1 -> SettingsAppearancePane(
                            darkMode = settings.darkMode,
                            followSystem = settings.followSystemTheme,
                            pureBlack = settings.pureBlack,
                            frostedSidebar = settings.frostedSidebar,
                            seedArgb = settings.primarySeedArgb,
                            schemeStyle = settings.schemeStyle,
                            textScale = settings.textScale,
                            onModeChange = { idx ->
                                scope.launch {
                                    when (idx) {
                                        0 -> graph.settingsStore.setDarkMode(true)
                                        1 -> graph.settingsStore.setDarkMode(false)
                                        else -> graph.settingsStore.setFollowSystemTheme(true)
                                    }
                                }
                            },
                            onPureBlackChange = { v -> scope.launch { graph.settingsStore.setPureBlack(v) } },
                            onFrostedChange = { v -> scope.launch { graph.settingsStore.setFrostedSidebar(v) } },
                            onSeedChange = { argb -> scope.launch { graph.settingsStore.setPrimarySeedArgb(argb) } },
                            onStyleChange = { style -> scope.launch { graph.settingsStore.update { it.copy(schemeStyle = style) } } },
                            onTextScaleChange = { scale -> scope.launch { graph.settingsStore.setTextScale(scale, enabled = kotlin.math.abs(scale - 1f) > 0.02f) } },
                        )

                        2 -> SettingsProvidersAndUsagePane(
                            providers = providersState.providers,
                            defaultModelId = providersState.defaultModelId,
                            usageSnapshot = usageSnapshot,
                            onAddProvider = { showAddProviderDialog = true },
                            onTestProvider = { id ->
                                scope.launch {
                                    val res = graph.providerStore.testProviderConnection(id)
                                    onShowNotice(
                                        if (res.success) "连接测试通过（${res.latencyMs ?: 0} ms）"
                                        else (res.errorMessage ?: "连接测试失败"),
                                    )
                                }
                            },
                            onDeleteProvider = { id ->
                                scope.launch {
                                    graph.providerStore.deleteProvider(id)
                                    onShowNotice("已删除提供商及其钥匙串密钥")
                                }
                            },
                            onSetDefaultModel = { modelId ->
                                scope.launch {
                                    runCatching { graph.providerStore.setDefaultModel(modelId) }
                                        .onSuccess { onShowNotice("已更新全局默认模型") }
                                        .onFailure { onShowNotice(it.message ?: "切换默认模型失败") }
                                }
                            },
                            onFilterUsage = { providerId ->
                                scope.launch { graph.usageStore.filterByProvider(providerId) }
                            },
                            onClearUsage = {
                                scope.launch {
                                    graph.usageStore.clearHistory()
                                    onShowNotice("已清空用量监控历史")
                                }
                            },
                        )

                        3 -> SettingsCredentialsPane(credentials = credentials)

                        4 -> SettingsSyncAndBackupPane(
                            dataDir = graph.paths.dataDir.absolutePath,
                            logsDir = graph.paths.logsDir.absolutePath,
                            onNavigateToSync = onNavigateToSync,
                            onOpenDataDir = {
                                if (!DesktopHostDialogs.openInFinder(graph.paths.dataDir)) {
                                    onShowNotice("数据目录：${graph.paths.dataDir.absolutePath}")
                                }
                            },
                        )

                        else -> SettingsAboutPane(graph)
                    }
                }
            }
        }
    }

    if (showAddProviderDialog) {
        var name by remember { mutableStateOf("OpenAI Compatible") }
        var baseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
        var protocol by remember { mutableStateOf(DesktopProtocolType.OPENAI_COMPATIBLE) }
        var modelRemoteId by remember { mutableStateOf("gpt-4o-mini") }
        var modelDisplayName by remember { mutableStateOf("GPT-4o mini") }
        var apiKey by remember { mutableStateOf("") }
        DesktopModalDialog(
            title = "新增模型提供商",
            subtitle = "API Key 将加密存入 macOS 系统钥匙串，不写入 JSON 明文",
            onDismiss = { showAddProviderDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showAddProviderDialog = false })
                DesktopButton(
                    label = "保存提供商",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            val providerId = "prov-${UUID.randomUUID().toString().take(8)}"
                            val modelId = "$providerId:${modelRemoteId.trim().ifBlank { "default" }}"
                            runCatching {
                                graph.providerStore.upsertProvider(
                                    draft = DesktopProviderDraft(
                                        id = providerId,
                                        name = name.trim().ifBlank { "自定义提供商" },
                                        protocolType = protocol,
                                        baseUrl = baseUrl.trim(),
                                        models = listOf(
                                            DesktopModelEntry(
                                                id = modelId,
                                                remoteId = modelRemoteId.trim().ifBlank { "default" },
                                                displayName = modelDisplayName.trim().ifBlank { modelRemoteId.trim().ifBlank { "默认模型" } },
                                            ),
                                        ),
                                    ),
                                    apiKeyUpdate = apiKey.trim().takeIf { it.isNotEmpty() },
                                )
                                if (providersState.defaultModelId == null) {
                                    graph.providerStore.setDefaultModel(modelId)
                                }
                                showAddProviderDialog = false
                                onShowNotice("已添加提供商并安全写入钥匙串")
                            }.onFailure { onShowNotice(it.message ?: "保存提供商失败") }
                        }
                    },
                )
            },
        ) {
            DesktopSegmented(
                options = listOf("OpenAI", "Anthropic", "Gemini", "Responses"),
                selectedIndex = DesktopProtocolType.entries.indexOf(protocol),
                onSelect = { idx ->
                    protocol = DesktopProtocolType.entries[idx]
                    when (protocol) {
                        DesktopProtocolType.OPENAI_COMPATIBLE -> { name = "OpenAI"; baseUrl = "https://api.openai.com/v1"; modelRemoteId = "gpt-4o-mini"; modelDisplayName = "GPT-4o mini" }
                        DesktopProtocolType.ANTHROPIC -> { name = "Anthropic"; baseUrl = "https://api.anthropic.com"; modelRemoteId = "claude-sonnet-4-5"; modelDisplayName = "Claude Sonnet 4.5" }
                        DesktopProtocolType.GEMINI -> { name = "Gemini"; baseUrl = "https://generativelanguage.googleapis.com"; modelRemoteId = "gemini-2.5-flash"; modelDisplayName = "Gemini 2.5 Flash" }
                        DesktopProtocolType.OPENAI_RESPONSES -> { name = "OpenAI Responses"; baseUrl = "https://api.openai.com/v1"; modelRemoteId = "gpt-5.1"; modelDisplayName = "GPT-5.1" }
                    }
                },
                compact = true,
            )
            DesktopTextField(name, { name = it }, "提供商名称")
            DesktopTextField(baseUrl, { baseUrl = it }, "接口地址（https://...）")
            DesktopTextField(modelRemoteId, { modelRemoteId = it }, "远端模型 ID")
            DesktopTextField(modelDisplayName, { modelDisplayName = it }, "界面显示名称")
            DesktopTextField(apiKey, { apiKey = it }, "API Key（将加密写入 macOS 钥匙串）", masked = true)
        }
    }
}

@Composable
private fun SettingsSandboxPane(
    tier: MacSeatbeltTier,
    shell: String,
    workspaceRoot: String,
    onSelectTier: (MacSeatbeltTier) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DesktopSectionHeader("默认执行安全档位")
    DesktopListGroup {
        val tiers = listOf(
            Triple(MacSeatbeltTier.READ_ONLY, Icons.Rounded.Lock, "只读沙盒" to "禁止写入磁盘与读取敏感目录"),
            Triple(MacSeatbeltTier.WORKSPACE_WRITE, Icons.Rounded.Shield, "工作区可写（推荐）" to "仅放行当前工作区写入，拦截 ~/.ssh 与钥匙串"),
            Triple(MacSeatbeltTier.UNRESTRICTED_HOST, Icons.Rounded.Terminal, "完全宿主访问" to "直接运行本机命令，高风险操作逐次审批"),
        )
        tiers.forEachIndexed { idx, (itemTier, icon, copy) ->
            val active = tier == itemTier
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelectTier(itemTier) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) scheme.primary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, Modifier.size(18.dp), tint = if (active) scheme.primary else scheme.onSurfaceVariant)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(copy.first, color = if (active) scheme.primary else scheme.onSurface, fontWeight = FontWeight.Medium)
                    DesktopOneLine(copy.second, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                DesktopBadge(
                    text = when {
                        active -> "当前"
                        itemTier == MacSeatbeltTier.UNRESTRICTED_HOST -> "高权限"
                        else -> "待选"
                    },
                    tone = when {
                        active -> DesktopBadgeTone.ACCENT
                        itemTier == MacSeatbeltTier.UNRESTRICTED_HOST -> DesktopBadgeTone.WARNING
                        else -> DesktopBadgeTone.NEUTRAL
                    },
                )
            }
            if (idx < tiers.lastIndex) DesktopHairline()
        }
    }
    DesktopOneLine("目录边界自动规范化符号链接，防止经由 /var 或 /tmp 绕过沙盒限制。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)

    DesktopSectionHeader("宿主环境与系统安全")
    DesktopListGroup {
        SettingsInfoRow("默认交互 Shell", "$shell · xterm-256color / truecolor", "macOS 原生", DesktopBadgeTone.NEUTRAL)
        DesktopHairline()
        SettingsInfoRow("工作区根目录", abbreviateHomePath(workspaceRoot), "已绑定", DesktopBadgeTone.ACCENT)
        DesktopHairline()
        SettingsInfoRow("密钥与凭据存储", "由 macOS 系统钥匙串安全托管，零命令行明文", "已连接", DesktopBadgeTone.SUCCESS)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsAppearancePane(
    darkMode: Boolean,
    followSystem: Boolean,
    pureBlack: Boolean,
    frostedSidebar: Boolean,
    seedArgb: Long,
    schemeStyle: InfinitySchemeStyle,
    textScale: Float,
    onModeChange: (Int) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onFrostedChange: (Boolean) -> Unit,
    onSeedChange: (Long) -> Unit,
    onStyleChange: (InfinitySchemeStyle) -> Unit,
    onTextScaleChange: (Float) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DesktopSectionHeader("深浅外观模式")
    DesktopSegmented(
        options = listOf("深色黑曜石", "浅色云白", "跟随 macOS 系统"),
        selectedIndex = when {
            followSystem -> 2
            darkMode -> 0
            else -> 1
        },
        onSelect = onModeChange,
    )

    DesktopListGroup {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DesktopOneLine("OLED 纯黑基底", fontWeight = FontWeight.Medium)
                DesktopOneLine("深色模式下使用纯黑背景与黑曜石层次", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            DesktopSwitch(pureBlack, onPureBlackChange)
        }
        DesktopHairline()
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DesktopOneLine("原生毛玻璃导航与侧栏", fontWeight = FontWeight.Medium)
                DesktopOneLine("通过 macOS NSVisualEffectView 呈现桌面透叠质感", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            DesktopSwitch(frostedSidebar, onFrostedChange)
        }
    }

    DesktopSectionHeader("11 色 HCT 主题种子（默认冰蓝）")
    DesktopCard(Modifier.fillMaxWidth()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfinityPresetColors.forEach { preset ->
                val presetArgb = preset.toArgb().toLong() and 0xFFFFFFFFL
                val active = (seedArgb and 0xFFFFFFFFL) == presetArgb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(preset)
                        .border(if (active) 2.5.dp else 1.dp, if (active) scheme.onSurface else scheme.outlineVariant, CircleShape)
                        .clickable { onSeedChange(presetArgb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = Color.White)
                }
            }
        }
    }

    DesktopSectionHeader("HCT 配色风格与字体缩放")
    DesktopCard(Modifier.fillMaxWidth()) {
        val styles = InfinitySchemeStyle.entries
        DesktopSegmented(
            options = styles.map { it.name.lowercase().replaceFirstChar(Char::uppercase) },
            selectedIndex = styles.indexOf(schemeStyle).coerceAtLeast(0),
            onSelect = { onStyleChange(styles[it]) },
            compact = true,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DesktopOneLine("阅读字号缩放", style = MaterialTheme.typography.bodySmall)
            DesktopMono(String.format(Locale.US, "%.2fx", textScale), color = scheme.primary)
        }
        DesktopSlider(textScale, onTextScaleChange, 0.85f..1.35f)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsProvidersAndUsagePane(
    providers: List<DesktopProviderDraft>,
    defaultModelId: String?,
    usageSnapshot: com.promenar.infinity.desktop.service.DesktopUsageSnapshot,
    onAddProvider: () -> Unit,
    onTestProvider: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onSetDefaultModel: (String) -> Unit,
    onFilterUsage: (String?) -> Unit,
    onClearUsage: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        DesktopSectionHeader("模型提供商", "${providers.size}", Modifier.weight(1f))
        DesktopButton("新增提供商", icon = Icons.Rounded.Add, tone = DesktopButtonTone.PRIMARY, compact = true, onClick = onAddProvider)
    }
    if (providers.isEmpty()) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("尚未配置模型提供商", fontWeight = FontWeight.Medium)
            DesktopOneLine("支持 OpenAI Compatible、Anthropic、Gemini 与 OpenAI Responses 协议，密钥安全写入 macOS 钥匙串。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    } else {
        DesktopListGroup {
            providers.forEachIndexed { idx, provider ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            DesktopOneLine(provider.name, fontWeight = FontWeight.SemiBold)
                            DesktopMono("${provider.protocolType.name} · ${provider.baseUrl}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        DesktopBadge(if (provider.hasApiKey) "Keychain 已存" else "未填密钥", tone = if (provider.hasApiKey) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.WARNING)
                        DesktopButton("测连", icon = Icons.Rounded.NetworkCheck, compact = true, onClick = { onTestProvider(provider.id) })
                        DesktopIconButton(Icons.Rounded.DeleteOutline, "删除提供商", tone = DesktopButtonTone.DANGER, size = 28.dp, onClick = { onDeleteProvider(provider.id) })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        provider.models.forEach { model ->
                            val isDefault = model.id == defaultModelId
                            DesktopButton(
                                label = if (isDefault) "${model.displayName} · 默认" else model.displayName,
                                tone = if (isDefault) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                                compact = true,
                                onClick = { onSetDefaultModel(model.id) },
                            )
                        }
                    }
                }
                if (idx < providers.lastIndex) DesktopHairline()
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        DesktopSectionHeader("用量监控（提供商维度聚合）", "${usageSnapshot.records.size} 次请求", Modifier.weight(1f))
        if (usageSnapshot.records.isNotEmpty()) {
            DesktopButton("清除历史", tone = DesktopButtonTone.DANGER, compact = true, onClick = onClearUsage)
        }
    }

    if (usageSnapshot.providerSummaries.isEmpty()) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("暂无用量统计记录", color = scheme.onSurfaceVariant)
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DesktopButton(
                label = "全部提供商",
                tone = if (usageSnapshot.providerIdFilter == null) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                compact = true,
                onClick = { onFilterUsage(null) },
            )
            usageSnapshot.providerSummaries.forEach { summary ->
                DesktopButton(
                    label = summary.providerName,
                    tone = if (usageSnapshot.providerIdFilter == summary.providerId) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                    compact = true,
                    onClick = { onFilterUsage(summary.providerId) },
                )
            }
        }
        DesktopListGroup {
            usageSnapshot.providerSummaries.forEachIndexed { idx, sum ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        DesktopOneLine(sum.providerName, fontWeight = FontWeight.Medium)
                        val costStr = sum.estimatedCostUsd?.let { String.format(Locale.US, "\$%.4f", it) } ?: "暂无定价"
                        val hitStr = String.format(Locale.US, "缓存命中 %.1f%%", sum.cacheHitRate * 100.0)
                        DesktopOneLine("${sum.modelCount} 个模型 · $hitStr · $costStr", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    DesktopMono(formatTokenCount(sum.totalTokens), color = scheme.primary, style = MaterialTheme.typography.titleSmall)
                }
                if (idx < usageSnapshot.providerSummaries.lastIndex) DesktopHairline()
            }
        }
    }
}

@Composable
private fun SettingsCredentialsPane(credentials: List<DesktopCredentialSummary>) {
    val scheme = MaterialTheme.colorScheme
    DesktopSectionHeader("macOS 系统钥匙串与 SSH 主机", "${credentials.size} 项")
    if (credentials.isEmpty()) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("暂无托管凭据", fontWeight = FontWeight.Medium)
            DesktopOneLine("添加模型提供商 API Key 或通过跨设备同步导入 SSH 主机后将显示在此处。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    } else {
        DesktopListGroup {
            credentials.forEachIndexed { idx, item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Key, null, Modifier.size(18.dp), tint = scheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        DesktopOneLine(item.title, fontWeight = FontWeight.Medium)
                        DesktopOneLine(item.subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    DesktopBadge(if (item.hasSecret) "Keychain 加密" else "未配置", tone = if (item.hasSecret) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL)
                }
                if (idx < credentials.lastIndex) DesktopHairline()
            }
        }
    }
}

@Composable
private fun SettingsSyncAndBackupPane(
    dataDir: String,
    logsDir: String,
    onNavigateToSync: () -> Unit,
    onOpenDataDir: () -> Unit,
) {
    DesktopCard(Modifier.fillMaxWidth()) {
        DesktopOneLine("跨设备同步与离线加密归档", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        DesktopReading("与 Android 端共用 Room v41 数据库契约及 v3 流式加密备份，支持局域网 TLS 1.3 直连与 .idbk 离线互导。")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DesktopButton("前往同步工作区", icon = Icons.Rounded.Sync, tone = DesktopButtonTone.PRIMARY, onClick = onNavigateToSync)
            DesktopButton("在 Finder 打开数据目录", icon = Icons.Rounded.FolderOpen, onClick = onOpenDataDir)
        }
    }
    DesktopListGroup {
        SettingsInfoRow("应用数据目录", abbreviateHomePath(dataDir), "Room v41", DesktopBadgeTone.ACCENT)
        DesktopHairline()
        SettingsInfoRow("诊断日志目录", abbreviateHomePath(logsDir), "本地保留", DesktopBadgeTone.NEUTRAL)
    }
}

@Composable
private fun SettingsAboutPane(graph: DesktopAppGraph) {
    DesktopListGroup {
        SettingsInfoRow("应用版本", "Infinity Deck for macOS 1.0.117 (对齐 v0.117 · Apple Silicon arm64)", "M4 首版", DesktopBadgeTone.ACCENT)
        DesktopHairline()
        SettingsInfoRow("跨平台渲染与数据库", "Compose Multiplatform 1.12.2 · Room v41 · HCT 色彩系统", "1:1 对齐", DesktopBadgeTone.SUCCESS)
        DesktopHairline()
        SettingsInfoRow("原生桥接库", "libmacchrome.dylib · libwkbridge.dylib · libmacpty.dylib", "3 项就绪", DesktopBadgeTone.SUCCESS)
        DesktopHairline()
        SettingsInfoRow("本地离线语音引擎", "Sherpa-ONNX 2.0.1 macOS arm64 + 16 kHz AudioSystem", "离线可用", DesktopBadgeTone.SUCCESS)
        DesktopHairline()
        SettingsInfoRow("数据存储根路径", abbreviateHomePath(graph.paths.dataDir.absolutePath), "独立沙箱", DesktopBadgeTone.NEUTRAL)
    }
}

@Composable
private fun SettingsInfoRow(title: String, subtitle: String, badge: String, tone: DesktopBadgeTone) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DesktopOneLine(title, fontWeight = FontWeight.Medium)
            DesktopOneLine(subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        DesktopBadge(badge, tone = tone)
    }
}
