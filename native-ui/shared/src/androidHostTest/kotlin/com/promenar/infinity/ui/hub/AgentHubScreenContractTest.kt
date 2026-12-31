package com.promenar.infinity.ui.hub

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 契约测试：锁定 Agent Hub 的状态提升 seam、可达操作入口、稳定测试锚点与无障碍资源化。
 * 采用源码扫描方式（与 ChatRouteContractTest 一致），不引用尚不存在的生产类型，
 * 仅断言源码文本内容，确保编译通过并以断言失败形式呈现预期 RED。
 */
class AgentHubScreenContractTest {
    private val nativeUiRoot = findNativeUiRoot()
    private val hubSource = resolveSharedSource(nativeUiRoot, "ui/hub/AgentHubScreen.kt")
    private val swipeSource = resolveSharedSource(nativeUiRoot, "ui/common/SwipeableItem.kt")
    private val uiTagsSource = resolveSharedSource(nativeUiRoot, "ui/testing/UiTags.kt")

    @Test
    fun `content seam exposes state actions and content without view model or providers`() {
        val source = hubSource.readText()
        assertThat(source).contains("data class AgentHubScreenState(")
        assertThat(source).contains("data class AgentHubScreenActions(")
        assertThat(source).contains("fun AgentHubScreenContent(")

        val content = source.substringAfter("fun AgentHubScreenContent(")
        assertThat(content).doesNotContain("viewModel(")
        assertThat(content).doesNotContain("ProviderManager")
        assertThat(content).doesNotContain("InfinityApplication")
        assertThat(content).doesNotContain("LocalContext")
    }

    @Test
    fun `对话目录保留页签顶栏和分组标题，不引入悬浮按钮或单行卡片`() {
        val source = hubSource.readText()
        val content = source.substringAfter("internal fun AgentHubScreenContent(")

        assertThat(content).contains("InfinityTabHeader(")
        assertThat(content).contains("HubDirectoryGroup(")
        val groups = resolveSharedSource(nativeUiRoot, "ui/hub/HubAppearance.kt").readText()
        assertThat(groups).contains("HubDirectoryHeading(")
        assertThat(groups).doesNotContain("ThemedListGroup(")
        assertThat(groups).contains("heading()")
        assertThat(groups).contains("HubDirectoryDivider(")
        assertThat(content).contains("Res.string.hub_section_recent")
        assertThat(content).contains("Res.string.hub_section_agents")
        assertThat(source).doesNotContain("FloatingActionButton")
        assertThat(source).doesNotContain("AgentExpandableCard")
        assertThat(source).doesNotContain("HorizontalDivider")
    }

    @Test
    fun `目录标题只报组名和数量，经典保留余线，云银按整组使用主题表面`() {
        val source = resolveSharedSource(nativeUiRoot, "ui/hub/HubAppearance.kt").readText()
        val group = source.substringAfter("fun HubDirectoryGroup(").substringBefore("private fun HubDirectoryHeading(")
        val heading = source.substringAfter("private fun HubDirectoryHeading(").substringBefore("fun HubDirectoryDivider(")
        assertThat(heading).contains("ordinal == 1")
        assertThat(heading).doesNotContain("ordinal.toString()")
        assertThat(heading).doesNotContain("FontFamily.Monospace")
        assertThat(heading).contains("count.toString()")
        assertThat(heading).contains("fontFeatureSettings = \"tnum\"")
        assertThat(heading.substringAfter("if (!MaterialTheme.isSilver) {", "")).contains("HorizontalDivider(")
        assertThat(group.substringAfter("if (MaterialTheme.isSilver) {", "").substringBefore("} else {"))
            .contains("BettboxListGroup(")
    }

    @Test
    fun `agent and session rows expose long press menus with accessibility actions`() {
        val source = hubSource.readText()
        val agentRow = source.substringAfter("private fun HubAgentRow(").substringBefore("/** 助手展开区")
        val sessionRow = source.substringAfter("private fun HubSessionRow(").substringBefore("private fun HubAgentRow(")

        listOf(agentRow, sessionRow).forEach { row ->
            assertThat(row).contains("infinityContextClickable(")
            assertThat(row).contains("onLongClick")
            assertThat(row).contains("CustomAccessibilityAction(")
            assertThat(row).contains("InfinityDropdownMenu(")
        }
        assertThat(agentRow).contains("UiTags.HUB_AGENT_MENU_EDIT")
    }

    @Test
    fun `agent rows expand in place to list sessions instead of opening another page`() {
        val source = hubSource.readText()
        val content = source.substringAfter("internal fun AgentHubScreenContent(")
        val agentRow = source.substringAfter("private fun HubAgentRow(").substringBefore("/** 助手展开区")
        val expandedArea = source.substringAfter("private fun HubAgentSessions(").substringBefore("/** 带头像的列表行")

        assertThat(content).contains("var expandedAgentId by rememberSaveable")
        assertThat(content).contains("AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut)")
        // 展开与收起各给一次开/关轻振，并且先振动再切换状态。
        assertThat(content).contains("haptics.toggle(!expanded)")
        assertThat(content.substringAfter("haptics.toggle(!expanded)")).contains("expandedAgentId = if (expanded) null else agentId")
        assertThat(agentRow).contains("onClick = onToggleExpand")
        assertThat(agentRow).contains("Icons.Rounded.ExpandMore")
        assertThat(agentRow).contains("Res.string.common_state_expanded")
        // 展开区只列出会话；新建会话统一走页头 + 菜单，列表里不再有“新建会话”行与底部“添加智能体”行。
        assertThat(expandedArea).doesNotContain("R.string.sessions_btn_new")
        assertThat(expandedArea).doesNotContain("Res.string.sessions_btn_new")
        assertThat(expandedArea).doesNotContain("onCreateSession")
        assertThat(source).doesNotContain("HubAddAgentRow")
        assertThat(expandedArea).contains("Res.string.hub_sessions_empty")
        assertThat(source).doesNotContain("onOpenAgentSessions")
        assertThat(source).doesNotContain("onNavigateToSessionList")
    }

    @Test
    fun `session create pin and delete failures surface as a snackbar on the hub`() {
        val source = hubSource.readText()
        val route = source.substringAfter("fun AgentHubScreen(").substringBefore("private fun AddAgentDialog(")
        val content = source.substringAfter("internal fun AgentHubScreenContent(")

        assertThat(route).contains("sessionListViewModel.operationFailed.collectAsState()")
        assertThat(route).contains("Res.string.sessions_operation_failed")
        assertThat(route).contains("sessionListViewModel.dismissOperationFailure()")
        assertThat(content).contains("snackbarHost = { SnackbarHost(snackbarHostState) }")
    }

    @Test
    fun `hub exposes stable ui tags for root add search empty list card and actions`() {
        val source = uiTagsSource.readText()
        assertThat(source).contains("HUB_ROOT")
        assertThat(source).contains("HUB_ADD_AGENT")
        assertThat(source).contains("HUB_SEARCH")
        assertThat(source).contains("HUB_EMPTY_STATE")
        assertThat(source).contains("HUB_EMPTY_ADD_AGENT")
        assertThat(source).contains("HUB_AGENT_LIST")
        assertThat(source).contains("HUB_AGENT_CARD")
        assertThat(source).contains("HUB_NEW_CHAT")
        assertThat(source).contains("hubSession")
        assertThat(source).contains("hubAgentSession")
        assertThat(source).contains("hubAgentNewSession")
    }

    @Test
    fun `新建表单复用智能体身份与模型行并仅提供创建模板和可选提示词`() {
        val dialog = hubSource.readText().substringAfter("private fun AddAgentDialog(")
        val profile = resolveSharedSource(nativeUiRoot, "ui/hub/AgentProfile.kt").readText()
        val form = profile.substringAfter("private fun NewAgentProfile(").substringBefore("@Composable\nprivate fun EditAgentProfile(")
        val order = listOf("AgentNameRow(", "AgentTypeSelector(", "AgentModelRow(", "InfinityTextField(")
            .map { form.indexOf(it) }
        assertThat(order).doesNotContain(-1)
        assertThat(order).isInOrder()
        assertThat(form).doesNotContain("state.description")
        assertThat(dialog).contains("AgentProfileContent(")
        assertThat(dialog).contains("onConfirm(name, type, model, systemPrompt, icon, color)")
    }

    @Test
    fun `hub list has no bottom add agent row and keeps the plus menu and empty state button`() {
        val source = hubSource.readText()
        assertThat(source).doesNotContain("HubAddAgentRow")
        assertThat(source).contains("HubNewChatAction(")
        assertThat(source).contains("UiTags.HUB_EMPTY_ADD_AGENT")
        assertThat(source).contains("Res.string.hub_btn_add_agent")
    }

    @Test
    fun `hub avatar surfaces pass raw icon and color while 40dp strip omits avatars`() {
        val hub = hubSource.readText()
        val three = resolveSharedSource(nativeUiRoot, "ui/hub/HubThreePane.kt").readText()
        val edit = resolveSharedSource(nativeUiRoot, "ui/hub/AgentEditScreen.kt").readText()
        listOf(hub, three, edit).forEach { source ->
            assertThat(source).doesNotContain("agentIconVector(")
            assertThat(source).doesNotContain("agentAvatarTones(")
            assertThat(source).doesNotContain("lerp(")
        }
        assertThat(hub).contains("icon = item.agent.icon")
        assertThat(hub).contains("icon = agent.icon")
        assertThat(three).doesNotContain("AgentAvatar(")
        assertThat(edit).contains("icon = selectedIcon")
        assertThat(edit).contains("AgentAvatarPickerContent(")
        assertThat(edit).doesNotContain("ColorPickerPanel(")
    }

    @Test
    fun `empty state does not render emoji text`() {
        val source = hubSource.readText()
        assertThat(source).doesNotContain("text = \"\u2728\"")
    }

    @Test
    fun `swipeable item has no hardcoded english content descriptions`() {
        val source = swipeSource.readText()
        assertThat(source).doesNotContain("contentDescription = \"Delete\"")
        assertThat(source).doesNotContain("contentDescription = \"Edit\"")
        assertThat(source).doesNotContain("\"Unpin\"")
    }

    @Test
    fun `swipeable item converts dp gesture metrics to pixels`() {
        val source = swipeSource.readText()

        assertThat(source).contains("LocalDensity.current")
        assertThat(source).contains("80.dp.toPx()")
        assertThat(source).contains("LocalWindowInfo.current.containerSize.width")
        assertThat(source).contains("360.dp.toPx()")
    }

    @Test
    fun `pinned agents and sessions keep a visible marker and state description`() {
        val source = hubSource.readText()

        assertThat(source).contains("PushPin")
        assertThat(source).contains("pinnedState.takeIf { session.isPinned }")
        assertThat(source).contains("Res.string.sessions_tag_pinned).takeIf { agent.isPinned }")
    }

    @Test
    fun `会话行标题固定单行，过长时横滑渐隐而不折行或省略`() {
        val source = hubSource.readText()
        val row = source.substringAfter("private fun HubSessionRow(").substringBefore("trailingContent = {")
        assertThat(row).contains("SessionDirectoryLine(")
        val directory = source.substringAfter("private fun SessionDirectoryLine(").substringBefore("private fun HubSessionRow(")
        assertThat(directory).contains("HubRowText(subtitle,")
        assertThat(directory).contains("Modifier.weight(1f)")
        assertThat(directory).contains("HubRowText(title,")
        val desktopTitle = source.substringAfter("internal fun HubRowText(").substringBefore("@Composable")
        assertThat(desktopTitle).contains("InfinityScrollingLine(")
        assertThat(desktopTitle).contains("maxLines = 1, softWrap = false")
        val layout = resolveSharedSource(nativeUiRoot, "ui/common/InfinitySettingsItem.kt").readText()
            .substringAfter("internal fun InfinitySettingsRowLayout(")
        // 默认严格单行且不再允许窄列/大字号退化为无限行。
        assertThat(layout).contains("singleLineTitle: Boolean = true")
        assertThat(layout).doesNotContain("expandTitle -> Int.MAX_VALUE")
        // 单行标题走全站统一的横滑渐隐，不用跑马灯。
        assertThat(layout).contains("InfinityScrollingLine(")
        assertThat(layout).doesNotContain("basicMarquee(")
    }

    @Test
    fun `智能体展开子会话区保留竖线在头像中线并将圆角选中态置于竖线右侧避免交叉`() {
        val source = hubSource.readText()
        val expandedArea = source.substringAfter("private fun HubAgentSessions(").substringBefore("/** 带头像的列表行")
        val row = source.substringAfter("private fun HubSessionRow(").substringBefore("private fun HubAgentRow(")

        assertThat(expandedArea).contains(".padding(start = HubChildInset, end = 4.dp, top = 6.dp, bottom = 6.dp)")
        assertThat(expandedArea).contains("rowShape = RoundedCornerShape(10.dp)")
        assertThat(expandedArea).contains("horizontalPadding = 7.dp")
        assertThat(row).contains(".clip(rowShape)")
        assertThat(row.indexOf(".clip(rowShape)")).isLessThan(row.indexOf("Modifier.background("))
    }

    @Test
    fun `搜索结果与目录各自保留分组和滚动状态`() {
        val content = hubSource.readText().substringAfter("internal fun AgentHubScreenContent(")
        assertThat(content).contains("targetState = page to sections")
        assertThat(content).contains("contentKey = { it.first }")
        assertThat(content).contains("state = if (phase == 3) rememberLazyListState() else listState")
        assertThat(content).contains("entries = visibleSections.sessions")
    }
}
