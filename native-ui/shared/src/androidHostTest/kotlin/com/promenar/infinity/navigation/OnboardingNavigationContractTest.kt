package com.promenar.infinity.navigation

import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OnboardingNavigationContractTest {
    private val nativeUiRoot = findNativeUiRoot()
    private val navGraph = read("navigation/NavGraphAndroid.kt")
    private val navigationPolicy = read("navigation/OnboardingNavigationPolicy.kt")
    private val mainActivity = read("MainActivity.kt")
    private val application = read("InfinityApplication.kt")
    private val onboardingRoute = read("ui/welcome/OnboardingRouteAndroid.kt")

    @Test
    fun `启动目的地只取Activity创建时的引导快照而不随首聊完成重建导航图`() {
        assertThat(initialOnboardingDestination(OnboardingStep.LANGUAGE))
            .isEqualTo(NavDestinations.WELCOME)
        assertThat(initialOnboardingDestination(OnboardingStep.COMPLETED))
            .isEqualTo(NavDestinations.MAIN_TAB_SCAFFOLD)
        assertThat(mainActivity).contains("remember(onboardingStore)")
        assertThat(mainActivity).contains("onboardingStore.state.value.step")
        assertThat(mainActivity).doesNotContain("onboardingState.step == OnboardingStep.COMPLETED")
    }

    @Test
    fun `首聊成功打开离线准备且保留聊天返回栈`() {
        assertThat(initialOnboardingDestination(OnboardingStep.RECORDING_SETUP)).isEqualTo(NavDestinations.RECORDING_SETUP)
        val setup = functionBody(navGraph, "LaunchedEffect(onboardingState.step)")
        assertThat(setup).contains("navController.navigate(NavDestinations.RECORDING_SETUP)")
        assertThat(setup).doesNotContain("popUpTo")
    }

    @Test
    fun `首聊监听任意有效会话中的成功回复`() {
        val listener = functionBody(navGraph, "app.chatStore.state.collect { chatState ->")
        assertThat(listener).contains("chatState.sessions")
        assertThat(listener).contains("it.id.isNotBlank()")
        assertThat(listener).contains("it.messages.any(::isSuccessfulOnboardingAssistant)")
        assertThat(listener).contains("recordFirstChatResult(it.id, assistantSucceeded = true)")
        assertThat(listener).doesNotContain("onboardingState.sessionId")
    }

    @Test
    fun `完成引导复用清空欢迎页栈并单顶进入主界面的导航契约`() {
        val navigation = functionBody(navigationPolicy, "fun completeOnboardingToMain(")
        assertThat(navigation).contains("navController.navigate(NavDestinations.MAIN_TAB_SCAFFOLD)")
        assertThat(navigation).contains("popUpTo(NavDestinations.WELCOME) { inclusive = true }")
        assertThat(navigation).contains("launchSingleTop = true")
        assertThat(functionBody(navigationPolicy, "fun openOnboardingFirstChat("))
            .contains("completeOnboardingToMain(navController)")
    }

    @Test
    fun `恢复结算在启动门禁放行前执行且导航快照在门禁内读取`() {
        val startup = functionBody(application, "private fun startBackupRecovery()")
        val restore = startup.indexOf("backupRuntime.recoverBeforeWriters()")
        val settlement = startup.indexOf("settleOnboardingRestoreAtStartup(runtime)")
        val ready = startup.indexOf("_startupState.value = BackupStartupState.Ready")
        assertThat(restore).isAtLeast(0)
        assertThat(settlement).isGreaterThan(restore)
        assertThat(ready).isGreaterThan(settlement)
        assertThat(mainActivity).contains("private val onboardingStore by lazy")
        val readyContent = functionBody(mainActivity.substringAfter("StartupGate("), ") {\n                    val chatRouteDependencies")
        assertThat(readyContent).contains("remember(onboardingStore)")
    }

    @Test
    fun `打开首次聊天前先建立主界面作为返回栈基座`() {
        val firstChatHandler = functionBody(onboardingRoute, "onStartChat =")

        assertThat(firstChatHandler).contains("openOnboardingFirstChat")
        assertThat(firstChatHandler).contains("completeOnboardingToMain")
        assertThat(firstChatHandler).doesNotContain("navController.navigate(")
    }

    @Test
    fun `应用与Activity共享引导状态且欢迎页观察完成态`() {
        assertThat(functionBody(application, "val onboardingStateStore: OnboardingStateStore by lazy"))
            .contains("OnboardingStateStore(this, linuxOffered = offersOnboardingLinux())")
        assertThat(functionBody(mainActivity, "private val onboardingStore by lazy"))
            .contains("(application as InfinityApplication).onboardingStateStore")
        val exit = functionBody(onboardingRoute, "LaunchedEffect(onboarding.step)")
        assertThat(exit).contains("onboarding.step == OnboardingStep.COMPLETED")
        assertThat(exit).contains("completeOnboardingToMain(navController)")
    }

    @Test
    fun `实时同步在启动和收到远端数据后结算共享引导状态`() {
        val startup = functionBody(application, "private suspend fun settleOnboardingRestoreAtStartup(")
        val restore = startup.indexOf("settleOnboardingRestore(")
        val realtime = startup.indexOf("settleOnboardingFromRealtimeSync(onboardingStateStore, database, providerManager)")
        val stale = startup.indexOf("settleStaleOnboardingFirstChat(onboardingStateStore, database)")
        assertThat(restore).isAtLeast(0)
        assertThat(realtime).isGreaterThan(restore)
        assertThat(stale).isGreaterThan(realtime)

        val service = functionBody(application, "private fun startRealtimeSyncAfterRecovery()")
        assertThat(service).contains("realtimeSyncCoordinator.start()")
        assertThat(service).contains("settleRealtimeOnboarding()")
        val remote = functionBody(service, "realtimeSyncCoordinator.remoteAppliedDomains.collect")
        assertThat(remote).contains("domains.isNotEmpty()")
        assertThat(remote).contains("OnboardingStep.COMPLETED")
        assertThat(remote).contains("settleRealtimeOnboarding()")
        assertThat(functionBody(application, "private suspend fun settleRealtimeOnboarding()"))
            .contains("settleOnboardingFromRealtimeSync(onboardingStateStore, database, providerManager)")
    }

    @Test
    fun `实时同步结算后从独立的录音准备页也可进入主界面`() {
        val exit = functionBody(mainActivity, "LaunchedEffect(onboardingStep, backStackEntry)")
        assertThat(exit).contains("onboardingStep == OnboardingStep.COMPLETED")
        assertThat(exit).contains("NavDestinations.RECORDING_SETUP")
        assertThat(exit).contains("popBackStack(NavDestinations.MAIN_TAB_SCAFFOLD, inclusive = false)")
        assertThat(exit).contains("getBackStackEntry(NavDestinations.WELCOME)")
        assertThat(exit).contains("if (welcomeEntry.isSuccess) NavDestinations.WELCOME else NavDestinations.RECORDING_SETUP")
        assertThat(exit).contains("inclusive = true")
    }

    @Test
    fun `跳过引导必须持久化完成态并清空欢迎页返回栈`() {
        val skipHandler = functionBody(onboardingRoute, "onSkipOnboarding =")

        assertThat(skipHandler).contains("store.skipToCompleted()")
        assertThat(skipHandler).contains("completeOnboardingToMain(navController)")
        assertThat(skipHandler).doesNotContain("navController.navigate(")
    }

    private fun read(path: String) = resolveSharedSource(nativeUiRoot, path).readText()

    private fun functionBody(source: String, signature: String): String {
        val start = source.indexOf(signature)
        assertThat(start).isAtLeast(0)
        val brace = source.indexOf('{', start)
        var depth = 0
        for (index in brace until source.length) {
            when (source[index]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return source.substring(brace + 1, index)
            }
        }
        error("函数未闭合: $signature")
    }
}
