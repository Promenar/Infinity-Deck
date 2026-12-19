package com.promenar.infinity.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopMac
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopKeepAliveSnapshot
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.service.DEFAULT_DESKTOP_CACHE_GROUP_IDS
import com.promenar.infinity.desktop.service.DESKTOP_CACHE_GROUPS
import com.promenar.infinity.desktop.service.DesktopCacheGroupSpec
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_sandbox_empty_dirs
import com.promenar.infinity.resources.desktop_sandbox_policy_note
import com.promenar.infinity.resources.desktop_sandbox_rw_badge
import com.promenar.infinity.resources.desktop_sandbox_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** 「设置 → 后台与定时」桌面端 ADE 保活与系统提醒控制区。 */
@Composable
fun DesktopKeepAliveSettingsSection(
    graph: DesktopAppGraph,
    snapshot: DesktopKeepAliveSnapshot,
    onNotify: (String) -> Unit,
) {
    val settings by graph.settingsStore.state.collectAsState()
    val scope = rememberCoroutineScope()
    val activeGreen = MaterialTheme.infinityDomainColors.success

    LaunchedEffect(Unit) {
        val osState = runCatching { MacChromeBridge.isLaunchAtLoginEnabled() }.getOrDefault(false)
        if (osState && !settings.launchAtLogin) {
            graph.settingsStore.setLaunchAtLogin(true)
        }
    }

    InfinitySettingsSection("桌面后台保活") {
        ProvideUniformRowHeight(twoLine = true) {
            SettingsToggle(
                icon = Icons.Rounded.DesktopMac,
                title = "关闭主窗口时保持后台运行",
                description = "隐藏窗口并常驻菜单栏，仅手动退出（⌘Q）时结束进程",
                checked = settings.keepRunningInBackground,
                onCheckedChange = { checked ->
                    scope.launch { graph.settingsStore.setKeepRunningInBackground(checked) }
                },
            )
            SettingsToggle(
                icon = Icons.Rounded.Notifications,
                title = "系统通知提醒",
                description = "窗口隐藏时推送生成完成、待审批与定时任务通知",
                checked = settings.desktopNotificationsEnabled,
                onCheckedChange = { checked ->
                    scope.launch {
                        graph.settingsStore.setDesktopNotificationsEnabled(checked)
                        if (checked) runCatching { MacChromeBridge.requestNotificationPermission() }
                    }
                },
            )
            SettingsToggle(
                icon = Icons.Rounded.PowerSettingsNew,
                title = "开机自动启动",
                description = "登录 macOS 后自动在后台启动并常驻菜单栏",
                checked = settings.launchAtLogin,
                onCheckedChange = { checked ->
                    scope.launch {
                        val applied = runCatching { MacChromeBridge.setLaunchAtLogin(checked) }.getOrDefault(false)
                        graph.settingsStore.setLaunchAtLogin(if (applied) checked else false)
                        if (!applied && checked) {
                            onNotify("请在 /Applications 安装打包版应用后启用开机自启")
                        }
                    }
                },
            )
            InfinitySettingsRowLayout(
                icon = Icons.Rounded.Bolt,
                title = "防 App Nap 活跃保活",
                subtitle = "有活跃任务时自动申请系统防节流断言，空闲后立即释放",
                trailingContent = {
                    val active = snapshot.keepAliveAsserted
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) activeGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (active) activeGreen else MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                            Text(
                                text = if (active) "当前活跃" else "空闲待命",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (active) activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}

/** 「设置 → 桌面沙箱」：11 项默认安全开发缓存分组与自定义授权目录管理。 */
@Composable
fun DesktopSandboxSettingsScreen(
    graph: DesktopAppGraph,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val settings by graph.settingsStore.state.collectAsState()
    val scope = rememberCoroutineScope()
    val uiActions = LocalPlatformUiActions.current
    val layoutDirection = LocalLayoutDirection.current
    var draftPath by remember { mutableStateOf("") }
    var pathError by remember { mutableStateOf<String?>(null) }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.desktop_sandbox_title),
        onBack = onBack,
        topContentPadding = 0.dp,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 20.dp,
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 20.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "cache_groups") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "开发构建缓存白名单（默认勾选）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfinityButton(
                                text = "全部启用",
                                onClick = {
                                    scope.launch {
                                        DEFAULT_DESKTOP_CACHE_GROUP_IDS.forEach { id ->
                                            graph.settingsStore.setCacheGroupEnabled(id, true)
                                        }
                                    }
                                },
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                            )
                            InfinityButton(
                                text = "全部取消",
                                onClick = {
                                    scope.launch {
                                        DEFAULT_DESKTOP_CACHE_GROUP_IDS.forEach { id ->
                                            graph.settingsStore.setCacheGroupEnabled(id, false)
                                        }
                                    }
                                },
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }

                    val rows = remember { DESKTOP_CACHE_GROUPS.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { spec ->
                                    DesktopCacheGroupTile(
                                        spec = spec,
                                        checked = spec.id in settings.enabledCacheGroups,
                                        onToggle = { enabled ->
                                            scope.launch {
                                                graph.settingsStore.setCacheGroupEnabled(spec.id, enabled)
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "custom_paths") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "自定义授权目录（读写直通，优先于默认隔离）",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.ListGroup,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Column {
                            val customPaths = settings.customWritablePaths
                            if (customPaths.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.desktop_sandbox_empty_dirs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                customPaths.forEachIndexed { index, path ->
                                    if (index > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = path,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = stringResource(Res.string.desktop_sandbox_rw_badge),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        InfinityButton(
                                            text = "移除",
                                            onClick = {
                                                scope.launch {
                                                    runCatching { graph.settingsStore.removeCustomWritablePath(path) }
                                                }
                                            },
                                            variant = InfinityButtonVariant.Surface,
                                            size = InfinityButtonSize.Compact,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InfinityTextField(
                                    value = draftPath,
                                    onValueChange = {
                                        draftPath = it
                                        pathError = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    compact = true,
                                    shape = RoundedCornerShape(12.dp),
                                    isError = pathError != null,
                                    placeholder = {
                                        Text(
                                            text = "/Users/username/Projects 或任意绝对路径",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace).forInput(),
                                )
                                InfinityButton(
                                    text = "选择",
                                    icon = Icons.Rounded.FolderOpen,
                                    onClick = {
                                        scope.launch {
                                            val picked = withContext(Dispatchers.IO) {
                                                uiActions.pickDirectory(draftPath.trim().takeIf { it.startsWith("/") })
                                            } ?: return@launch
                                            val result = runCatching { graph.settingsStore.addCustomWritablePath(picked) }
                                            if (result.isSuccess) {
                                                draftPath = ""
                                                pathError = null
                                                onNotify("已添加自定义授权目录")
                                            } else {
                                                pathError = result.exceptionOrNull()?.message ?: "路径无效"
                                            }
                                        }
                                    },
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                )
                                InfinityButton(
                                    text = "添加目录",
                                    icon = Icons.Rounded.Add,
                                    onClick = {
                                        val clean = draftPath.trim()
                                        if (!clean.startsWith("/")) {
                                            pathError = "请输入以 / 开头的绝对路径"
                                            return@InfinityButton
                                        }
                                        scope.launch {
                                            val result = runCatching { graph.settingsStore.addCustomWritablePath(clean) }
                                            if (result.isSuccess) {
                                                draftPath = ""
                                                pathError = null
                                                onNotify("已添加自定义授权目录")
                                            } else {
                                                pathError = result.exceptionOrNull()?.message ?: "路径无效"
                                            }
                                        }
                                    },
                                    variant = InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Compact,
                                )
                            }
                            pathError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sandbox_footnote") {
                InfinityTypographicFootnote(
                    text = stringResource(Res.string.desktop_sandbox_policy_note),
                )
            }
        }
    }
}

@Composable
private fun DesktopCacheGroupTile(
    spec: DesktopCacheGroupSpec,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onToggle(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = if (checked) scheme.primary.copy(alpha = 0.12f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) scheme.primary.copy(alpha = 0.36f) else scheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "~/${spec.relativePath}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                modifier = Modifier.size(20.dp),
                shape = RoundedCornerShape(6.dp),
                color = if (checked) scheme.primary else Color.Transparent,
                border = BorderStroke(1.5.dp, if (checked) scheme.primary else scheme.outline),
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 存在运行中生成、后台任务或录音时，手动触发 ⌘Q / 托盘退出弹出的确认对话框。 */
@Composable
fun DesktopActiveQuitDialog(
    snapshot: DesktopKeepAliveSnapshot,
    onDismiss: () -> Unit,
    onHideToBackground: () -> Unit,
    onConfirmQuit: () -> Unit,
) {
    InfinityConfirmDialog(
        title = "当前有任务正在后台运行",
        message = "退出应用将中止以下全部运行中任务",
        confirmText = "隐藏到后台继续",
        cancelText = "取消",
        onConfirm = onHideToBackground,
        onCancel = onDismiss,
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Warning,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (snapshot.activeGenerations > 0) {
                        QuitTaskSummaryRow("进行中的对话生成", "${snapshot.activeGenerations} 个会话")
                    }
                    if (snapshot.pendingApprovals > 0) {
                        QuitTaskSummaryRow("等待确认的审批请求", "${snapshot.pendingApprovals} 项")
                    }
                    if (snapshot.runningJobs > 0) {
                        QuitTaskSummaryRow("运行中的后台终端任务", "${snapshot.runningJobs} 个任务")
                    }
                    if (snapshot.isRecording) {
                        QuitTaskSummaryRow("离线录音与转写", "进行中")
                    }
                    if (snapshot.enabledSchedules > 0) {
                        QuitTaskSummaryRow("已启用的定时任务", "${snapshot.enabledSchedules} 项（退出后暂停）")
                    }
                }
            }
            InfinityButton(
                text = "仍要退出",
                onClick = onConfirmQuit,
                variant = InfinityButtonVariant.DestructiveSurface,
                size = InfinityButtonSize.Standard,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun QuitTaskSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
