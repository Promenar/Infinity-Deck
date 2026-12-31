package com.promenar.infinity.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.zIndex
import androidx.navigation.NavGraphBuilder
import com.promenar.infinity.navigation.HUB_PANE_EMPTY
import com.promenar.infinity.navigation.HubPaneNavigator
import com.promenar.infinity.navigation.LibraryPageKeys
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.navigation.hubPaneSessionId
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.nav_tab_chat
import com.promenar.infinity.resources.nav_tab_library
import com.promenar.infinity.resources.nav_tab_settings
import com.promenar.infinity.resources.nav_tab_theater
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.PlatformAdaptiveBackHost
import com.promenar.infinity.ui.common.ReportInfinityNoticeHorizontalClearance
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.hub.HubNavigationRailWidth
import com.promenar.infinity.ui.hub.HubThreePaneHost
import com.promenar.infinity.ui.hub.hubPaneGeometry
import com.promenar.infinity.ui.hub.hubThreePaneAvailable
import com.promenar.infinity.ui.settings.SettingsTwoPane
import com.promenar.infinity.ui.settings.settingsTwoPaneAvailable
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class AppTab(val titleRes: StringResource, val icon: ImageVector) {
    CHAT(Res.string.nav_tab_chat, Icons.Rounded.ChatBubble),
    THEATER(Res.string.nav_tab_theater, Icons.Rounded.TheaterComedy),
    LIBRARY(Res.string.nav_tab_library, Icons.Rounded.Folder),
    SETTINGS(Res.string.nav_tab_settings, Icons.Rounded.Settings),
}

/**
 * 主标签页的跨波次/平台内容槽位：解耦对话、剧场、资料与设置页签实现，使多栏主壳可直接在 Android 与桌面端共用。
 * - [chatContent]：对话页签内容；宽屏满足三列条件且传入 `hubPaneGraph` 时接收 [HubThreePaneHost]；
 * - [theaterContent]：剧场页签内容；宽屏时 `widePane = true` 并给出左侧导航轨宽度；
 * - [libraryContent]：资料页签内容；宽屏两列时 `twoPane = true` 并给出导航轨宽度与展开进度；
 * - [settingsHomeContent]：设置目录页内容（供宽屏 [SettingsTwoPane] 左栏与窄屏单列共用）；
 * - [settingsContent]：若显式提供，则直接接管设置页签整体渲染。
 */
data class MainTabSlots(
    val chatContent: @Composable (hubHost: HubThreePaneHost?) -> Unit,
    val theaterContent: @Composable (widePane: Boolean, railWidth: Dp) -> Unit = { _, _ -> },
    val libraryContent: @Composable (
        twoPane: Boolean,
        railWidth: Dp,
        expansion: Animatable<Float, AnimationVector1D>,
    ) -> Unit = { _, _, _ -> },
    val settingsHomeContent: (@Composable (onNavigateToSecondary: (String) -> Unit, selectedRoute: String?) -> Unit)? = null,
    val settingsContent: (@Composable (twoPane: Boolean) -> Unit)? = null,
)

internal fun shouldUseNavigationRail(width: Dp): Boolean = width >= 600.dp

internal fun constrainedBodyWidth(available: Dp): Dp =
    minOf(available, 960.dp)

internal fun bottomNavigationTabWeight(selected: Boolean): Float = if (selected) 2.2f else 1f

/** 标签切换的滑动方向：目标标签按 [AppTab] 顺序在后（右侧或下方）为 1，在前为 -1，同一标签为 0。 */
internal fun tabSlideDirection(from: AppTab, to: AppTab): Int = to.ordinal.compareTo(from.ordinal).coerceIn(-1, 1)

/** 竖排的导航轨按标签顺序纵向滑动，外屏底栏横向滑动。 */
internal fun tabSlideVertical(navigationRail: Boolean): Boolean = navigationRail

/** 保活页签容器与 [InfinityMotion.tabSlide] 共用的方向与轴向转场定义。 */
internal fun mainTabSlideTransform(
    initialState: AppTab,
    targetState: AppTab,
    navigationRail: Boolean,
): ContentTransform =
    InfinityMotion.tabSlide(tabSlideDirection(initialState, targetState), vertical = tabSlideVertical(navigationRail))

/**
 * 底栏布局下是否显示主导航底栏。资料页单列时空栈是资料首页，栈里有页面即为文档、图谱等次级页，
 * 与对话会话、设置子页一样整页显示、不带底栏；资料页两列时左列就是导航，底栏照常。
 */
internal fun bottomDockVisible(selectedTab: AppTab, libraryStack: List<String>, libraryTwoPane: Boolean): Boolean =
    !(selectedTab == AppTab.LIBRARY && !libraryTwoPane && libraryStack.isNotEmpty())

/**
 * 主标签页的状态：当前标签、宽屏设置右列的层级与内屏首页会话列。由导航图持有，窗口变宽时导航图据此把整页设置子页、整页会话收回右列。
 */
@Stable
class MainTabsState(
    selectedTab: AppTab,
    settingsStack: List<String>,
    settingsLastRoot: String,
    hubStack: List<String> = emptyList(),
    hubExpanded: Boolean = false,
    libraryStack: List<String> = emptyList(),
    libraryExpanded: Boolean = false,
    theaterRoomId: String? = null,
    theaterDetailRoute: String? = null,
) {
    var selectedTab by mutableStateOf(selectedTab)

    /** 宽屏剧场分栏当前选中的房间 ID。 */
    var theaterRoomId by mutableStateOf(theaterRoomId)

    /** 宽屏剧场右列当前打开的编辑/建房目标路由（为 null 时显示房间）。 */
    var theaterDetailRoute by mutableStateOf(theaterDetailRoute)

    /** 宽屏设置右列的页面层级（具体路由，首项为根）；单列时为空。 */
    var settingsStack by mutableStateOf(settingsStack)

    /** 右列上次显示的根页面：重新分两列时停在这里。 */
    var settingsLastRoot by mutableStateOf(settingsLastRoot)

    /** 内屏首页会话列的页面层级（具体路由，首项为会话）；没有会话或不分三列时为空。 */
    var hubStack by mutableStateOf(hubStack)
        private set

    /** 首页会话列是否展开：导航栏推出屏幕、列表收成图标条，会话占满其余宽度。 */
    var hubExpanded by mutableStateOf(hubExpanded)
        private set

    /** 展开时图标条是否展开成窄列表。 */
    var hubDrawerOpen by mutableStateOf(false)

    /**
     * 资料页的页面层级（[LibraryPageKeys] 的键，首项为根）。
     * 内屏两列时为空表示右列显示概览；外屏单列时为空表示资料首页。内外屏共用同一层级，开合屏无需迁移。
     */
    var libraryStack by mutableStateOf(libraryStack)
        private set

    /** 资料页是否展开：导航栏推出屏幕、左列收成图标条，内容占满其余宽度。 */
    var libraryExpanded by mutableStateOf(libraryExpanded)
        private set

    /** 左列另选一项：替换根页面。 */
    fun openLibraryRoot(key: String) {
        libraryStack = listOf(key)
    }

    /** 从资料页外部（例如设置里的长期记忆）跳到资料页的某个根页面。 */
    fun openLibrary(key: String) {
        openLibraryRoot(key)
        selectedTab = AppTab.LIBRARY
    }

    /** 页内继续点：推入下一层；与栈顶相同时不重复推入。 */
    fun pushLibrary(key: String) {
        if (libraryStack.lastOrNull() != key) libraryStack = libraryStack + key
    }

    /** 弹出栈顶；[keepRoot] 为 true 时（内屏两列）不弹出根页面。返回是否弹出。 */
    fun popLibrary(keepRoot: Boolean): Boolean {
        val min = if (keepRoot) 1 else 0
        if (libraryStack.size <= min) return false
        libraryStack = libraryStack.dropLast(1)
        return true
    }

    /** 移除 [key] 及压在它上面的页面（用于关闭问资料结果等覆盖页）。 */
    fun dropLibraryFrom(key: String) {
        val index = libraryStack.indexOf(key)
        if (index >= 0) libraryStack = libraryStack.take(index)
    }

    fun toggleLibraryExpanded() {
        libraryExpanded = !libraryExpanded
    }

    fun collapseLibrary() {
        libraryExpanded = false
    }

    /** 两列没有外屏的“文件”中转页：去掉后由下一层（某个位置）成为左列高亮的根页面。 */
    fun normalizeLibraryForTwoPane() {
        val normalized = libraryStack.filterNot { it == LibraryPageKeys.FILES }
        if (normalized != libraryStack) libraryStack = normalized
    }

    /** 会话列当前的会话。 */
    val hubSessionId: String? get() = hubPaneSessionId(hubStack.firstOrNull())

    /** 切换页签：展开状态只属于对话页，切到其它页签先还原三列。 */
    fun selectTab(tab: AppTab) {
        if (tab != AppTab.CHAT) collapseHub()
        if (tab != AppTab.LIBRARY) collapseLibrary()
        selectedTab = tab
    }

    /** 会话顶栏的展开按钮：三列与展开互换；会话列没有会话时保持三列。 */
    fun toggleHubExpanded() {
        hubDrawerOpen = false
        hubExpanded = !hubExpanded && hubSessionId != null
    }

    fun collapseHub() {
        hubExpanded = false
        hubDrawerOpen = false
    }

    /** 系统返回：先收起窄列表，再还原三列；都不需要时返回 false，交给首页原有的返回处理。 */
    fun handleHubBack(): Boolean = when {
        hubDrawerOpen -> {
            hubDrawerOpen = false
            true
        }
        hubExpanded -> {
            hubExpanded = false
            true
        }
        else -> false
    }

    /** 会话列层级变化（占位页不计入）：没有会话时不保留展开。 */
    fun updateHubStack(routes: List<String>) {
        hubStack = routes.filterNot { it == HUB_PANE_EMPTY }
        if (hubSessionId == null) collapseHub()
    }

    /** 窗口变宽：整页会话收进会话列，以三列显示。 */
    fun restoreHubStack(routes: List<String>) {
        hubStack = routes
        collapseHub()
    }

    /** 窗口变窄：交出会话列层级改为整页，展开状态随之结束。 */
    fun takeHubStack(): List<String> {
        val pages = hubStack
        hubStack = emptyList()
        collapseHub()
        return pages
    }

    companion object {
        val Saver: Saver<MainTabsState, Any> = listSaver(
            save = {
                listOf(
                    it.selectedTab.name,
                    it.settingsLastRoot,
                    ArrayList(it.settingsStack),
                    ArrayList(it.hubStack),
                    it.hubExpanded,
                    ArrayList(it.libraryStack),
                    it.libraryExpanded,
                    it.theaterRoomId,
                    it.theaterDetailRoute,
                )
            },
            restore = {
                @Suppress("UNCHECKED_CAST")
                MainTabsState(
                    selectedTab = AppTab.valueOf(it[0] as String),
                    settingsStack = it[2] as List<String>,
                    settingsLastRoot = it[1] as String,
                    hubStack = it[3] as List<String>,
                    hubExpanded = it[4] as Boolean,
                    libraryStack = it.getOrNull(5) as? List<String> ?: emptyList(),
                    libraryExpanded = it.getOrNull(6) as? Boolean ?: false,
                    theaterRoomId = it.getOrNull(7) as? String,
                    theaterDetailRoute = it.getOrNull(8) as? String,
                )
            },
        )
    }
}

@Composable
fun rememberMainTabsState(): MainTabsState = rememberSaveable(saver = MainTabsState.Saver) {
    MainTabsState(AppTab.CHAT, emptyList(), NavDestinations.THEME_CONFIG)
}

@Composable
fun MainTabScaffold(
    onNavigateToSecondary: (String) -> Unit,
    slots: MainTabSlots,
    state: MainTabsState = rememberMainTabsState(),
    /** 设置子页的注册；给出且窗口足够宽时设置页分两列。 */
    settingsPaneGraph: (NavGraphBuilder.(SettingsNavigator) -> Unit)? = null,
    /** 首页会话列的页面注册；给出且窗口足够宽（折叠屏内屏、平板或桌面宽窗）时对话页分三列。 */
    hubPaneGraph: (NavGraphBuilder.(HubPaneNavigator) -> Unit)? = null,
) {
    val selectedTab = state.selectedTab
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowWidthDp = maxWidth.value.toInt()
        val windowHeightDp = maxHeight.value.toInt()

        val settingsTwoPane = settingsPaneGraph != null &&
            settingsTwoPaneAvailable(windowWidthDp, windowHeightDp)
        // 窗口由宽变窄：右列层级改为主导航上的整页，返回仍逐层回到设置目录；单列显示目录时清空右列层级。
        // 开合屏会重建 Activity，上一刻是否双列须跨重建保存，否则重建后看不出是从双列变来的。
        var wasTwoPane by rememberSaveable { mutableStateOf(settingsTwoPane) }
        LaunchedEffect(settingsTwoPane, selectedTab) {
            if (!settingsTwoPane && selectedTab == AppTab.SETTINGS && state.settingsStack.isNotEmpty()) {
                val pages = state.settingsStack
                state.settingsStack = emptyList()
                if (wasTwoPane) pages.forEach(onNavigateToSecondary)
            }
            wasTwoPane = settingsTwoPane
        }

        val hubThreePane = hubPaneGraph != null &&
            hubThreePaneAvailable(windowWidthDp, windowHeightDp)
        // 窗口由宽变窄（合上折叠屏）：会话列的会话改为主导航上的整页；展开后的整页在窗口变宽时由导航图收回会话列。
        var wasHubThreePane by rememberSaveable { mutableStateOf(hubThreePane) }
        LaunchedEffect(hubThreePane) {
            if (!hubThreePane && wasHubThreePane && selectedTab == AppTab.CHAT && state.hubStack.isNotEmpty()) {
                state.takeHubStack().forEach(onNavigateToSecondary)
            }
            wasHubThreePane = hubThreePane
        }
        val hubThreePaneShown = hubThreePane && selectedTab == AppTab.CHAT
        // 展开进度：0 为三列，1 为展开。导航栏与首页各列都只按它平移、淡入淡出。
        val hubExpansion = remember { Animatable(if (state.hubExpanded) 1f else 0f) }
        LaunchedEffect(state.hubExpanded, hubThreePaneShown) {
            val target = if (state.hubExpanded && hubThreePaneShown) 1f else 0f
            if (hubThreePaneShown) {
                hubExpansion.animateTo(target, tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
            } else {
                hubExpansion.snapTo(target)
            }
        }
        val railWidth = HubNavigationRailWidth + WindowInsets.safeDrawing
            .only(WindowInsetsSides.Start)
            .asPaddingValues()
            .calculateStartPadding(LayoutDirection.Ltr)
        val hubHost = if (hubThreePane && hubPaneGraph != null) {
            remember(state, hubExpansion, railWidth, hubPaneGraph) {
                HubThreePaneHost(state, hubExpansion, railWidth, hubPaneGraph)
            }
        } else null
        val density = LocalDensity.current
        // 资料页两列与展开：可用条件与设置两列相同；展开进度与对话页同样驱动导航栏推出。
        val libraryTwoPane = settingsTwoPaneAvailable(windowWidthDp, windowHeightDp)
        val theaterWidePane = libraryTwoPane
        var wasTheaterWidePane by rememberSaveable { mutableStateOf(theaterWidePane) }
        LaunchedEffect(theaterWidePane, selectedTab) {
            if (!theaterWidePane && wasTheaterWidePane && selectedTab == AppTab.THEATER) {
                val detail = state.theaterDetailRoute
                if (detail != null) {
                    state.theaterDetailRoute = null
                    onNavigateToSecondary(detail)
                } else {
                    state.theaterRoomId?.let { roomId ->
                        onNavigateToSecondary(NavDestinations.theaterRoom(roomId))
                    }
                }
            }
            wasTheaterWidePane = theaterWidePane
        }
        val libraryTwoPaneShown = libraryTwoPane && selectedTab == AppTab.LIBRARY
        val libraryExpansion = remember { Animatable(if (state.libraryExpanded) 1f else 0f) }
        LaunchedEffect(libraryTwoPane) { if (!libraryTwoPane) state.collapseLibrary() }
        LaunchedEffect(state.libraryExpanded, libraryTwoPaneShown) {
            val target = if (state.libraryExpanded && libraryTwoPaneShown) 1f else 0f
            if (libraryTwoPaneShown) {
                libraryExpansion.animateTo(target, tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
            } else {
                libraryExpansion.snapTo(target)
            }
        }
        val paneShiftPx = with(density) {
            hubPaneGeometry(railWidth, railWidth, expanded = false).shift.toPx()
        }
        val railShift: (() -> Float)? = when {
            hubThreePaneShown -> ({ -paneShiftPx * hubExpansion.value })
            libraryTwoPaneShown -> ({ -paneShiftPx * libraryExpansion.value })
            else -> null
        }

        val navigationRail = shouldUseNavigationRail(maxWidth)
        val reportRailClearance = navigationRail &&
            !(hubThreePaneShown && state.hubExpanded) &&
            !(libraryTwoPaneShown && state.libraryExpanded)
        AdaptiveNavigationFrame(
            expanded = navigationRail,
            selectedTab = selectedTab,
            onTabSelected = state::selectTab,
            railShift = railShift,
            dockVisible = bottomDockVisible(selectedTab, state.libraryStack, libraryTwoPane),
            reportRailClearance = reportRailClearance,
        ) {
            // 四个主页签采用首次访问懒挂载保活槽位：保留原有 tabSlide 滑动转场，切离后不销毁组合与滚位；
            // 转场结束后非活跃页签跳过测量与放置，并通过 LocalWorkspaceVisible/LocalMotionPaused、焦距释放与惰性返回宿主彻底静音。
            val focusManager = LocalFocusManager.current
            LaunchedEffect(selectedTab) {
                focusManager.clearFocus(force = true)
            }
            var mountedTabs by remember { mutableStateOf(setOf(selectedTab)) }
            if (selectedTab !in mountedTabs) {
                mountedTabs = mountedTabs + selectedTab
            }
            val tabTransition = updateTransition(targetState = selectedTab, label = "main-tab-content")
            val animatedOrdinalState = tabTransition.animateFloat(
                transitionSpec = {
                    tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.PageSlideEasing)
                },
                label = "main-tab-slide",
            ) { tab -> tab.ordinal.toFloat() }
            val parentVisible = LocalWorkspaceVisible.current
            val parentPaused = LocalMotionPaused.current
            val fromTab = tabTransition.currentState
            val toTab = tabTransition.targetState
            val isTransitioning = fromTab != toTab
            val slideDirection = tabSlideDirection(fromTab, toTab)
            val verticalSlide = tabSlideVertical(navigationRail)

            Box(
                modifier = Modifier.fillMaxSize().clipToBounds(),
            ) {
                for (tab in AppTab.entries) {
                    if (tab in mountedTabs) {
                        key(tab) {
                            val isSelected = tab == selectedTab
                            val isEntering = isTransitioning && tab == toTab
                            val isExiting = isTransitioning && tab == fromTab
                            val isVisibleInStage = isSelected || isEntering || isExiting
                            val tabActive = isSelected && parentVisible

                            CompositionLocalProvider(
                                LocalWorkspaceVisible provides tabActive,
                                LocalMotionPaused provides (parentPaused || !tabActive),
                            ) {
                                PlatformAdaptiveBackHost(active = isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .zIndex(if (isSelected) 1f else 0f)
                                            .focusGroup()
                                            .focusProperties { canFocus = isSelected }
                                            .layout { measurable, constraints ->
                                                if (!isVisibleInStage) return@layout layout(0, 0) {}
                                                val placeable = measurable.measure(constraints)
                                                layout(placeable.width, placeable.height) {
                                                    placeable.place(0, 0)
                                                }
                                            }
                                            .graphicsLayer {
                                                if (!isTransitioning || slideDirection == 0) {
                                                    translationX = 0f
                                                    translationY = 0f
                                                } else {
                                                    val span = (toTab.ordinal - fromTab.ordinal).toFloat()
                                                    val progress = if (span == 0f) 1f else {
                                                        ((animatedOrdinalState.value - fromTab.ordinal) / span).coerceIn(0f, 1f)
                                                    }
                                                    val extent = if (verticalSlide) size.height else size.width
                                                    val shift = when {
                                                        isEntering -> slideDirection * (1f - progress) * extent
                                                        isExiting -> -slideDirection * progress * extent
                                                        else -> 0f
                                                    }
                                                    if (verticalSlide) {
                                                        translationX = 0f
                                                        translationY = shift
                                                    } else {
                                                        translationX = shift
                                                        translationY = 0f
                                                    }
                                                }
                                            },
                                    ) {
                                        NavigationBody(
                                            fullBleed = (tab == AppTab.CHAT && hubThreePane) ||
                                                (tab == AppTab.LIBRARY && libraryTwoPane) ||
                                                (tab == AppTab.THEATER && theaterWidePane),
                                        ) {
                                            when (tab) {
                                                AppTab.CHAT -> slots.chatContent(hubHost)
                                                AppTab.THEATER -> Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .then(if (theaterWidePane) Modifier.padding(start = railWidth) else Modifier),
                                                ) {
                                                    slots.theaterContent(theaterWidePane, railWidth)
                                                }
                                                AppTab.LIBRARY -> slots.libraryContent(libraryTwoPane, railWidth, libraryExpansion)
                                                AppTab.SETTINGS -> {
                                                    val customSettings = slots.settingsContent
                                                    val settingsHome = slots.settingsHomeContent
                                                    when {
                                                        customSettings != null -> customSettings(settingsTwoPane)
                                                        settingsTwoPane && settingsPaneGraph != null && settingsHome != null -> SettingsTwoPane(
                                                            state = state,
                                                            onNavigateToSecondary = onNavigateToSecondary,
                                                            paneGraph = settingsPaneGraph,
                                                            homeContent = settingsHome,
                                                        )
                                                        settingsHome != null -> settingsHome(onNavigateToSecondary, null)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * [railShift] 不为 null 时（内屏首页三列）内容铺满整个窗口，导航栏叠在内容左侧并按它给出的像素平移，
 * 由内容自己为导航栏留出位置；展开会话时导航栏随整排推出屏幕。
 */
@Composable
internal fun AdaptiveNavigationSurface(
    expanded: Boolean,
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    railShift: (() -> Float)? = null,
    content: @Composable () -> Unit,
) {
    AdaptiveNavigationFrame(expanded, selectedTab, onTabSelected, railShift) {
        NavigationBody(fullBleed = railShift != null, content = content)
    }
}

/** 导航轨实际占用的宽度（像素），由 [AdaptiveNavigationFrame] 测量导航轨时写入；底栏布局下为 null。 */
private val LocalNavigationRailInset = staticCompositionLocalOf<IntState?> { null }

/**
 * 导航栏与内容区的外框。导航轨布局下内容区始终铺满窗口、导航轨叠在其上，
 * 各页经 [NavigationBody] 自行决定是否让出导航轨的宽度；这样标签切换时离开的页与进入的页各按自己的形态布局，
 * 三栏首页与普通页之间切换不会让离开的页中途改宽度。
 */
@Composable
internal fun AdaptiveNavigationFrame(
    expanded: Boolean,
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    railShift: (() -> Float)? = null,
    /** 只作用于底栏布局：为 false 时底栏随次级页推入向下滑出并收起占位，返回时滑回。 */
    dockVisible: Boolean = true,
    /** 展开态且 80dp 导航轨停留在屏幕左侧时，同步通知全局悬浮通知胶囊水平避让。 */
    reportRailClearance: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (expanded) {
        val haptics = LocalInfinityHaptics.current
        val railInset = remember { mutableIntStateOf(0) }
        val railInsetDp = with(LocalDensity.current) { railInset.intValue.toDp() }
        ReportInfinityNoticeHorizontalClearance(
            startOffset = railInsetDp,
            enabled = reportRailClearance && railInset.intValue > 0,
        )
        Layout(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            content = {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .graphicsLayer { translationX = railShift?.invoke() ?: 0f }
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .testTag("main_navigation_rail"),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = {
                                haptics.select(alreadySelected = selectedTab == tab)
                                onTabSelected(tab)
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(tab.titleRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSelectionIndicator,
                                selectedTextColor = MaterialTheme.colorScheme.onSelectionIndicator,
                                indicatorColor = MaterialTheme.colorScheme.selectionIndicator(MaterialTheme.colorScheme.surface),
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { role = Role.Tab }
                                .testTag(navigationTabTag(tab)),
                        )
                    }
                }
                Box(Modifier.fillMaxSize().testTag("main_navigation_content")) {
                    CompositionLocalProvider(LocalNavigationRailInset provides railInset, content = content)
                }
            },
        ) { measurables, constraints ->
            val rail = measurables[0].measure(constraints.copy(minWidth = 0))
            // 先于内容区测量写入：内容区的页面在同一次测量中读到导航轨宽度。
            railInset.intValue = rail.width
            val body = measurables[1].measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight))
            layout(constraints.maxWidth, constraints.maxHeight) {
                body.place(0, 0)
                rail.place(0, 0, zIndex = 1f)
            }
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                // 只动画高度：底栏贴着屏幕底边被裁切，看起来是向下滑出、向上滑回，内容区底边同步伸缩，
                // 不在动画结束时跳变；再叠加位移会让底栏以两倍速度消失。曲线与页面推入、返回一致。
                AnimatedVisibility(
                    visible = dockVisible,
                    enter = expandVertically(InfinityMotion.pageSpec(pop = true), expandFrom = Alignment.Top) +
                        fadeIn(tween(InfinityMotion.DurationMedium)),
                    exit = shrinkVertically(InfinityMotion.pageSpec(pop = false), shrinkTowards = Alignment.Top) +
                        fadeOut(tween(InfinityMotion.DurationMedium)),
                    label = "main-bottom-dock",
                ) {
                    FloatingNavigationDock(
                        selectedTab = selectedTab,
                        onTabSelected = onTabSelected,
                    )
                }
            },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("main_navigation_content"),
            ) { content() }
        }
    }
}

/**
 * 一页的内容区：导航轨布局下先让出导航轨的宽度，再把宽度限制在 960dp 内居中；
 * [fullBleed] 为 true 时（内屏首页三列）铺满窗口，由页面自己为导航轨留出位置。
 */
@Composable
internal fun NavigationBody(
    fullBleed: Boolean,
    content: @Composable () -> Unit,
) {
    val railInset = LocalNavigationRailInset.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (railInset == null || fullBleed) {
                    Modifier
                } else {
                    Modifier.layout { measurable, constraints ->
                        val inset = railInset.intValue.coerceIn(0, constraints.maxWidth)
                        val placeable = measurable.measure(constraints.offset(horizontal = -inset))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(inset, 0) }
                    }
                },
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .then(if (fullBleed) Modifier else Modifier.widthIn(max = 960.dp))
                .fillMaxHeight()
                .fillMaxWidth(),
        ) { content() }
    }
}

@Composable
private fun FloatingNavigationDock(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .testTag("main_bottom_navigation"),
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            shadowElevation = 6.dp,
        ) {
            BettboxNavigationContent(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
            )
        }
    }
}

@Composable
private fun BettboxNavigationContent(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTab.entries.forEach { tab ->
            val label = stringResource(tab.titleRes)
            val selected = selectedTab == tab
            val weight by animateFloatAsState(
                targetValue = bottomNavigationTabWeight(selected),
                animationSpec = tween(durationMillis = 250),
                label = "bottom-navigation-weight-${tab.name}",
            )
            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.selectionIndicator()
                } else {
                    MaterialTheme.colorScheme.selectionIndicator().copy(alpha = 0f)
                },
                animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.Standard),
                label = "bottom-navigation-container-${tab.name}",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onSelectionIndicator
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.Standard),
                label = "bottom-navigation-content-${tab.name}",
            )
            Surface(
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .selectable(
                        selected = selected,
                        onClick = {
                            if (selectedTab != tab) haptics.perform(InfinityHapticEvent.SELECTION)
                            onTabSelected(tab)
                        },
                        role = Role.Tab,
                    )
                    .semantics { contentDescription = label }
                    .testTag(navigationTabTag(tab)),
                shape = CircleShape,
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    // 选中标签的文字随胶囊变宽一起展开，取消选中时先淡出再收起。
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                            fadeIn(tween(InfinityMotion.DurationMedium - InfinityMotion.DurationFadeOut, delayMillis = InfinityMotion.DurationFadeOut)),
                        exit = shrinkHorizontally(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) +
                            fadeOut(tween(InfinityMotion.DurationFadeOut)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun navigationTabTag(tab: AppTab): String =
    "main_navigation_tab_${tab.name.lowercase()}"
