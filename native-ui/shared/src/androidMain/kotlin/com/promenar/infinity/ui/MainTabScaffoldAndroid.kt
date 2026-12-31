package com.promenar.infinity.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import com.promenar.infinity.navigation.HubPaneNavigator
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.recording.RecordingMainTab
import com.promenar.infinity.ui.hub.AgentHubScreen
import com.promenar.infinity.ui.hub.UserSettingsHomeScreen
import com.promenar.infinity.ui.library.LibraryLayout
import com.promenar.infinity.ui.library.LibraryScreen
import com.promenar.infinity.ui.story.TheaterHubScreen

/** Android 主壳兼容重载：保留原有 6 参数签名，自动装配 Android 对话、剧场、录音、资料与设置页签。 */
@Composable
fun MainTabScaffold(
    onNavigateToSecondary: (String) -> Unit,
    onNavigateToAgentEdit: (String) -> Unit,
    onNavigateToChat: (String) -> Unit,
    state: MainTabsState = rememberMainTabsState(),
    /** 设置子页的注册；给出且窗口足够宽时设置页分两列。 */
    settingsPaneGraph: (NavGraphBuilder.(SettingsNavigator) -> Unit)? = null,
    /** 首页会话列的页面注册；给出且窗口足够宽（折叠屏内屏）时对话页分三列。 */
    hubPaneGraph: (NavGraphBuilder.(HubPaneNavigator) -> Unit)? = null,
) {
    val slots = remember(onNavigateToSecondary, onNavigateToAgentEdit, onNavigateToChat, state) {
        MainTabSlots(
            chatContent = { hubHost ->
                AgentHubScreen(
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToAgentEdit = onNavigateToAgentEdit,
                    onOpenLinuxEnvironment = { onNavigateToSecondary(NavDestinations.LINUX_ENVIRONMENT) },
                    threePane = hubHost,
                )
            },
            theaterContent = { theaterWidePane, _ ->
                TheaterHubScreen(
                    selectedRoomId = state.theaterRoomId,
                    detailRoute = state.theaterDetailRoute,
                    onSelectRoomInPane = { roomId ->
                        state.theaterDetailRoute = null
                        state.theaterRoomId = roomId
                    },
                    onSelectDetailInPane = { route -> state.theaterDetailRoute = route },
                    onOpenRoomFullScreen = { roomId ->
                        onNavigateToSecondary(NavDestinations.theaterRoom(roomId))
                    },
                    onCreateRoom = {
                        if (theaterWidePane) {
                            state.theaterDetailRoute = NavDestinations.THEATER_CREATE_ROOM
                        } else {
                            onNavigateToSecondary(NavDestinations.THEATER_CREATE_ROOM)
                        }
                    },
                    onCreateNovelRoom = {
                        if (theaterWidePane) {
                            state.theaterDetailRoute = NavDestinations.THEATER_CREATE_NOVEL_ROOM
                        } else {
                            onNavigateToSecondary(NavDestinations.THEATER_CREATE_NOVEL_ROOM)
                        }
                    },
                    onEditCharacter = { cardId ->
                        val route = NavDestinations.theaterCharacterEdit(cardId)
                        if (theaterWidePane) {
                            state.theaterDetailRoute = route
                        } else {
                            onNavigateToSecondary(route)
                        }
                    },
                    onEditLorebook = { bookId ->
                        val route = NavDestinations.theaterLorebookEdit(bookId)
                        if (theaterWidePane) {
                            state.theaterDetailRoute = route
                        } else {
                            onNavigateToSecondary(route)
                        }
                    },
                    onEditScene = { sceneId ->
                        val route = NavDestinations.theaterSceneEdit(sceneId)
                        if (theaterWidePane) {
                            state.theaterDetailRoute = route
                        } else {
                            onNavigateToSecondary(route)
                        }
                    },
                    onOpenDefaultModels = {
                        onNavigateToSecondary(NavDestinations.DEFAULT_MODELS)
                    },
                    widePaneMode = theaterWidePane,
                )
            },
            recordingContent = { active ->
                RecordingMainTab(
                    active = active,
                    onDetailVisible = { state.recordingDetailVisible = it },
                    onOpenSettings = { onNavigateToSecondary(NavDestinations.RECORDING_SETTINGS) },
                )
            },
            libraryContent = { libraryTwoPane, railWidth, libraryExpansion ->
                LibraryScreen(
                    state = state,
                    layout = if (libraryTwoPane) {
                        LibraryLayout.TwoPane(railWidth, libraryExpansion)
                    } else {
                        LibraryLayout.Single
                    },
                    onNavigateToSecondary = onNavigateToSecondary,
                    onOpenSession = onNavigateToChat,
                )
            },
            settingsHomeContent = { openSecondary, selectedRoute ->
                UserSettingsHomeScreen(
                    onNavigateToSecondary = openSecondary,
                    selectedRoute = selectedRoute,
                )
            },
        )
    }

    MainTabScaffold(
        onNavigateToSecondary = onNavigateToSecondary,
        slots = slots,
        state = state,
        settingsPaneGraph = settingsPaneGraph,
        hubPaneGraph = hubPaneGraph,
    )
}
