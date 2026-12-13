package com.promenar.infinity.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.remote_agent_footer
import com.promenar.infinity.resources.remote_agent_jobs
import com.promenar.infinity.resources.remote_agent_jobs_open
import com.promenar.infinity.resources.remote_agent_jobs_running
import com.promenar.infinity.resources.remote_agent_section
import com.promenar.infinity.resources.remote_agent_session
import com.promenar.infinity.resources.remote_agent_view_in_terminal
import com.promenar.infinity.resources.remote_link_background
import com.promenar.infinity.resources.remote_link_linux
import com.promenar.infinity.resources.remote_link_termux
import com.promenar.infinity.resources.remote_linux_git_hint
import com.promenar.infinity.resources.remote_linux_network_hint
import com.promenar.infinity.resources.remote_more_settings
import com.promenar.infinity.resources.remote_panel_title
import com.promenar.infinity.resources.remote_segment_git
import com.promenar.infinity.resources.remote_segment_network
import com.promenar.infinity.resources.remote_segment_ssh
import com.promenar.infinity.resources.remote_segment_tailscale
import com.promenar.infinity.ui.chat.LocalToolLiveOutput
import com.promenar.infinity.ui.chat.RunningToolLiveOutput
import com.promenar.infinity.ui.common.InfinityChip
import com.promenar.infinity.ui.common.InfinityPageLayout
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.InspectorPanelTopGap
import com.promenar.infinity.ui.common.LocalInfinitySettingsEmbedded
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import com.promenar.infinity.ui.keychain.KeychainEntryScreen
import com.promenar.infinity.ui.keychain.KeychainScreen
import com.promenar.infinity.ui.settings.SshSettingsScreen
import com.promenar.infinity.ui.ssh.SshTerminalScreen
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import java.net.URLDecoder
import java.net.URLEncoder
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** “远程”面板的分段，顺序即显示顺序。 */
internal enum class RemoteSegment(val token: String) { SSH("ssh"), GIT("git"), TAILSCALE("tailscale"), NETWORK("network") }

/** Tailscale 需要登录、等待批准或启动失败时，远程页签与分段挂橙点。 */
internal fun tailscaleNeedsAttention(phase: TailnetPhase?): Boolean = phase == TailnetPhase.NEEDS_LOGIN || phase == TailnetPhase.FAILED

/** 按平台能力决定可见的远程分段：无内置 Tailscale 的桌面端隐藏 Tailscale 与 Android 网络访问页签。 */
internal fun defaultRemoteSegments(capabilities: PlatformCapabilities): List<RemoteSegment> =
    if (capabilities.supportsBuiltInTailscale) {
        RemoteSegment.entries
    } else {
        listOf(RemoteSegment.SSH, RemoteSegment.GIT)
    }

/** 设置页中与远程相关、但不在面板里管理的入口。 */
enum class RemoteSettingsLink { LINUX, TERMUX, BACKGROUND, BUILT_IN_PROXY }

/**
 * 会话“远程”面板：SSH、Git 凭据，及支持内置 Tailscale 平台上的 Tailscale、网络访问分段，各段复用设置页的内容与状态。
 * 窄窗口整页显示（[onBack] 非空），宽窗口在检视器“远程”页签中显示，根层不画顶栏。
 * SSH 终端在面板内作为下一层打开，返回回到面板；连接由 [com.promenar.infinity.ui.ssh.SshUserTerminals] 持有，离开不断开。
 */
internal sealed interface RemoteSubPage {
    data class Terminal(val alias: String, val initialTab: String?) : RemoteSubPage
    data object SshKeys : RemoteSubPage
    data class KeychainEntry(val ref: String) : RemoteSubPage
}

internal fun encodeRemoteTerminal(alias: String, tab: String?): String =
    "term:${URLEncoder.encode(alias, "UTF-8")}:${tab?.let { URLEncoder.encode(it, "UTF-8") }.orEmpty()}"

internal fun encodeRemoteEntry(ref: String): String =
    "entry:${URLEncoder.encode(ref, "UTF-8")}"

internal fun decodeRemoteSubPage(token: String): RemoteSubPage? {
    val kind = token.substringBefore(':')
    val rest = token.substringAfter(':', "")
    return when (kind) {
        "ssh_keys" -> if (token == "ssh_keys") RemoteSubPage.SshKeys else null
        "entry" -> URLDecoder.decode(rest, "UTF-8").takeIf(String::isNotEmpty)?.let(RemoteSubPage::KeychainEntry)
        "term" -> {
            if (':' !in rest) return null
            val alias = URLDecoder.decode(rest.substringBefore(':'), "UTF-8")
            val tab = URLDecoder.decode(rest.substringAfter(':'), "UTF-8").takeIf(String::isNotEmpty)
            if (alias.isNotEmpty()) RemoteSubPage.Terminal(alias, tab) else null
        }
        else -> null
    }
}

@Composable
internal expect fun rememberRemoteTailscaleAttention(): Boolean

@Composable
internal expect fun rememberRemoteToolLiveOutput(): ToolLiveOutputStore?

@Composable
internal expect fun RemotePlatformOnlySegment(
    segment: RemoteSegment,
    onImportPeer: (TailnetPeer) -> Unit,
    onSelectTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)?,
)

@Composable
internal fun RemotePage(
    sessionId: String,
    usage: RemoteAgentUsage,
    linuxMode: Boolean,
    onBack: (() -> Unit)?,
    onOpenSettings: ((RemoteSettingsLink) -> Unit)?,
    onOpenBackgroundJobs: (() -> Unit)? = null,
) {
    val capabilities = LocalPlatformCapabilities.current
    val availableSegments = remember(capabilities) { defaultRemoteSegments(capabilities) }
    val tailscaleAttention = rememberRemoteTailscaleAttention()
    val liveOutputStore = rememberRemoteToolLiveOutput()
    var segment by rememberSaveable(sessionId) { mutableStateOf(RemoteSegment.SSH.token) }
    var pageStack by rememberSaveable(sessionId) { mutableStateOf<List<String>>(emptyList()) }
    // Tailscale 分段里点“SSH”的设备：切到 SSH 分段后由主机设置打开预填的新建面板。
    var importPeer by remember(sessionId) { mutableStateOf<TailnetPeer?>(null) }
    // 打开面板时智能体正在用 SSH，直接落在 SSH 分段。
    LaunchedEffect(Unit) { if (usage.active) segment = RemoteSegment.SSH.token }

    val openTerminal: (String, String?) -> Unit = { alias, tab ->
        pageStack = pageStack + encodeRemoteTerminal(alias, tab)
    }
    val agentItems: LazyListScope.() -> Unit = { remoteAgentUsageItems(usage, onOpenTerminal = openTerminal, onOpenBackgroundJobs = onOpenBackgroundJobs) }
    val openBuiltInProxy: (() -> Unit)? = if (onOpenSettings != null) {
        { onOpenSettings(RemoteSettingsLink.BUILT_IN_PROXY) }
    } else {
        null
    }
    val selectedSegment = availableSegments.firstOrNull { it.token == segment } ?: availableSegments.first()
    // 窄窗口整页在会话内容之外组合，实时输出存储需在此重新提供。
    CompositionLocalProvider(LocalToolLiveOutput provides liveOutputStore) {
        InfinityPageStack(
            pages = pageStack,
            popped = pageStack.takeIf { it.isNotEmpty() }?.dropLast(1),
            onPop = { pageStack = pageStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) { stack ->
            when (val subPage = stack.lastOrNull()?.let(::decodeRemoteSubPage)) {
                is RemoteSubPage.Terminal -> SshTerminalScreen(
                    alias = subPage.alias,
                    onBack = { pageStack = pageStack.dropLast(1) },
                    readOnlyTabs = usage.readOnlyTabs(subPage.alias),
                    initialTab = subPage.initialTab,
                )
                is RemoteSubPage.KeychainEntry -> KeychainEntryScreen(
                    ref = subPage.ref,
                    onBack = { pageStack = pageStack.dropLast(1) },
                    onEdit = {},
                    onOpenSettings = {},
                )
                RemoteSubPage.SshKeys -> KeychainScreen(
                    initialFilter = KeychainCategory.SSH_KEY,
                    lockedFilter = KeychainCategory.SSH_KEY,
                    onBack = { pageStack = pageStack.dropLast(1) },
                    onOpenEntry = { ref -> pageStack = pageStack + encodeRemoteEntry(ref) },
                    onNewEntry = {},
                )
                null -> RemotePageContent(
                    segment = selectedSegment,
                    onSelectSegment = { segment = it.token },
                    agentActive = usage.active,
                    tailscaleAttention = tailscaleAttention,
                    linuxMode = linuxMode,
                    onBack = onBack,
                    onOpenSettings = onOpenSettings,
                    availableSegments = availableSegments,
                ) { selected ->
                    when (selected) {
                        RemoteSegment.SSH -> SshSettingsScreen(
                            onBack = {},
                            onOpenTerminal = { alias -> openTerminal(alias, null) },
                            leadingContent = agentItems.takeIf { usage.active },
                            importPeer = importPeer,
                            onImportConsumed = { importPeer = null },
                            onOpenTailscale = if (RemoteSegment.TAILSCALE in availableSegments) {
                                { segment = RemoteSegment.TAILSCALE.token }
                            } else {
                                null
                            },
                            onOpenSshKeys = { pageStack = pageStack + "ssh_keys" },
                        )
                        RemoteSegment.GIT -> KeychainScreen(
                            initialFilter = KeychainCategory.GIT,
                            lockedFilter = KeychainCategory.GIT,
                            onBack = {},
                            onOpenEntry = { ref -> pageStack = pageStack + encodeRemoteEntry(ref) },
                            onNewEntry = {},
                        )
                        RemoteSegment.TAILSCALE, RemoteSegment.NETWORK -> RemotePlatformOnlySegment(
                            segment = selected,
                            onImportPeer = { peer ->
                                importPeer = peer
                                segment = RemoteSegment.SSH.token
                            },
                            onSelectTailscale = {
                                if (RemoteSegment.TAILSCALE in availableSegments) {
                                    segment = RemoteSegment.TAILSCALE.token
                                }
                            },
                            onOpenBuiltInProxy = openBuiltInProxy,
                        )
                    }
                }
            }
        }
    }
}

/** 面板外壳：分段、Linux 模式提示、分段内容与底部设置入口；无应用依赖，供截图测试使用。 */
@Composable
internal fun RemotePageContent(
    segment: RemoteSegment,
    onSelectSegment: (RemoteSegment) -> Unit,
    agentActive: Boolean,
    tailscaleAttention: Boolean,
    linuxMode: Boolean,
    onBack: (() -> Unit)?,
    onOpenSettings: ((RemoteSettingsLink) -> Unit)?,
    availableSegments: List<RemoteSegment> = defaultRemoteSegments(LocalPlatformCapabilities.current),
    content: @Composable (RemoteSegment) -> Unit,
) {
    val capabilities = LocalPlatformCapabilities.current
    val segments = availableSegments.ifEmpty { listOf(RemoteSegment.SSH) }
    val currentSegment = if (segment in segments) segment else segments.first()
    val pagerState = rememberPanelTabPagerState(tabs = segments, selected = currentSegment, onSelect = onSelectSegment)
    InfinityPageLayout(
        title = stringResource(Res.string.remote_panel_title),
        onBack = onBack,
        scrollable = false,
        imePadding = false,
        showTopBar = onBack != null,
        bodyPadding = PaddingValues(0.dp),
        modifier = Modifier.testTag(RemoteTags.PAGE),
    ) {
        InfinityPanelTabs(
            tabs = segments.map { value ->
                InfinityPanelTab(
                    value = value,
                    label = stringResource(value.label),
                    dot = when (value) {
                        RemoteSegment.SSH -> if (agentActive) MaterialTheme.colorScheme.primary else null
                        RemoteSegment.TAILSCALE -> if (tailscaleAttention) MaterialTheme.colorScheme.tertiary else null
                        else -> null
                    },
                    testTag = RemoteTags.segment(value),
                )
            },
            selected = currentSegment,
            onSelect = onSelectSegment,
            contentInset = InfinitySpacing.ScreenHorizontal,
            // A 档纯吸顶 TAB 根页：顶部固定 4dp（y=4..52dp），与产物页严格齐平。
            modifier = Modifier.padding(
                top = if (onBack == null) InspectorPanelTopGap else 0.dp,
            ),
            pagerState = pagerState,
        )
        HorizontalPager(
            state = pagerState,
            key = { segments[it] },
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            val pageSegment = segments[pageIndex]
            val hint = when {
                !linuxMode -> null
                pageSegment == RemoteSegment.GIT -> Res.string.remote_linux_git_hint
                pageSegment == RemoteSegment.NETWORK -> Res.string.remote_linux_network_hint
                else -> null
            }
            Column(Modifier.fillMaxSize()) {
                if (hint != null) {
                    RemoteHint(stringResource(hint))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    CompositionLocalProvider(LocalInfinitySettingsEmbedded provides PaddingValues(top = InfinitySpacing.Large)) {
                        content(pageSegment)
                    }
                }
            }
        }
        if (onOpenSettings != null) {
            val links = remember(capabilities) { remoteSettingsLinks(capabilities) }
            if (links.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                RemoteSettingsLinks(links = links, onOpen = onOpenSettings)
            }
        }
    }
}

private fun remoteSettingsLinks(capabilities: PlatformCapabilities): List<Pair<RemoteSettingsLink, StringResource>> =
    if (capabilities.isDesktop) {
        listOf(RemoteSettingsLink.BACKGROUND to Res.string.remote_link_background)
    } else {
        listOf(
            RemoteSettingsLink.LINUX to Res.string.remote_link_linux,
            RemoteSettingsLink.TERMUX to Res.string.remote_link_termux,
            RemoteSettingsLink.BACKGROUND to Res.string.remote_link_background,
        )
    }

private val RemoteSegment.label: StringResource
    get() = when (this) {
        RemoteSegment.SSH -> Res.string.remote_segment_ssh
        RemoteSegment.GIT -> Res.string.remote_segment_git
        RemoteSegment.TAILSCALE -> Res.string.remote_segment_tailscale
        RemoteSegment.NETWORK -> Res.string.remote_segment_network
    }

@Composable
private fun RemoteHint(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = InfinitySpacing.ScreenHorizontal,
                top = InfinitySpacing.Medium,
                end = InfinitySpacing.ScreenHorizontal,
                bottom = InfinitySpacing.XSmall,
            )
            .background(MaterialTheme.colorScheme.surfaceContainer, InfinityShapeTokens.Medium)
            .padding(InfinitySpacing.Medium)
            .testTag(RemoteTags.LINUX_HINT),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(InfinitySpacing.Large))
        Text(text, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 底部一行：仍在设置页中管理的远程相关入口（桌面端隐藏 Android 专属 Linux/Termux 项）。 */
@Composable
private fun RemoteSettingsLinks(
    links: List<Pair<RemoteSettingsLink, StringResource>>,
    onOpen: (RemoteSettingsLink) -> Unit,
) {
    InfinityTagScrollRow(
        spacing = InfinitySpacing.Small,
        contentPadding = PaddingValues(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
    ) {
        Text(
            stringResource(Res.string.remote_more_settings),
            style = InfinityTypography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        links.forEach { (link, label) ->
            InfinityChip(
                label = stringResource(label),
                onClick = { onOpen(link) },
                trailing = { Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp)) },
                modifier = Modifier.testTag(RemoteTags.link(link)),
            )
        }
    }
}

/**
 * SSH 分段最前的“智能体正在使用”：运行中的命令带实时尾部，可停止；交互会话可在终端只读页签查看。
 * SSH 后台命令与本地后台任务同在运行详情的“后台”列表，这里只给一行计数入口。用户不能向智能体的会话输入。
 */
internal fun LazyListScope.remoteAgentUsageItems(
    usage: RemoteAgentUsage,
    onOpenTerminal: (alias: String, tab: String?) -> Unit,
    onOpenBackgroundJobs: (() -> Unit)?,
) {
    item("agent_usage") {
        InfinitySettingsSection(
            title = stringResource(Res.string.remote_agent_section),
            footer = stringResource(Res.string.remote_agent_footer),
            modifier = Modifier.testTag(RemoteTags.AGENT_USAGE),
        ) {
            usage.execs.forEach { exec ->
                InfinitySettingsItem(
                    icon = Icons.Rounded.SmartToy,
                    title = exec.host,
                    subtitle = exec.command,
                    subtitleIsIdentifier = true,
                    onClick = { onOpenTerminal(exec.host, "exec:${exec.stepId}") },
                    onClickLabel = stringResource(Res.string.remote_agent_view_in_terminal),
                    showChevron = true,
                )
                Box(Modifier.padding(horizontal = InfinitySpacing.Medium)) { RunningToolLiveOutput(exec.stepId) }
            }
            usage.sessions.forEach { session ->
                InfinitySettingsItem(
                    icon = Icons.Rounded.Terminal,
                    title = session.alias,
                    subtitle = stringResource(Res.string.remote_agent_session),
                    onClick = { onOpenTerminal(session.alias, "pty:${session.id}") },
                    onClickLabel = stringResource(Res.string.remote_agent_view_in_terminal),
                    showChevron = true,
                )
            }
            if (usage.jobs.isNotEmpty()) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(Res.string.remote_agent_jobs),
                    subtitle = pluralStringResource(Res.plurals.remote_agent_jobs_running, usage.jobs.size, usage.jobs.size),
                    onClick = onOpenBackgroundJobs ?: {},
                    enabled = onOpenBackgroundJobs != null,
                    onClickLabel = stringResource(Res.string.remote_agent_jobs_open),
                    showChevron = onOpenBackgroundJobs != null,
                    modifier = Modifier.testTag(RemoteTags.AGENT_JOBS),
                )
            }
        }
    }
}

internal object RemoteTags {
    const val PAGE = "remote_page"
    const val AGENT_USAGE = "remote_agent_usage"
    const val AGENT_JOBS = "remote_agent_jobs"
    const val LINUX_HINT = "remote_linux_hint"
    fun segment(segment: RemoteSegment) = "remote_segment_${segment.token}"
    fun link(link: RemoteSettingsLink) = "remote_link_${link.name.lowercase()}"
}
