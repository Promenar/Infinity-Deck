package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors

class BackgroundActivitySettingsTest {

    private val nativeUiRoot = findNativeUiRoot()

    @Before
    fun setUp() {
        BackgroundRunConditionsCache.resetForTesting()
    }

    @After
    fun tearDown() {
        BackgroundRunConditionsCache.resetForTesting()
    }

    @Test
    fun `后台运行条件缓存首帧零IPC并可在异步加载后复用结果`() = runTest {
        val initial = BackgroundRunConditionsCache.initial()
        assertThat(initial.keepAliveAvailable).isEqualTo(DistributionCapabilities.backgroundKeepAliveAvailable)
        assertThat(initial.exactAlarmAvailable).isEqualTo(DistributionCapabilities.exactAlarmAvailable)
        assertThat(initial.exactAlarmGranted).isFalse()
        assertThat(initial.batteryUnrestricted).isFalse()
        assertThat(initial.notificationsAllowed).isFalse()

        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "bg-conditions-io-test")
        }
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val readThread = AtomicReference<String>()
            val reads = AtomicInteger(0)
            val loaded = loadBackgroundRunConditions(
                reader = {
                    reads.incrementAndGet()
                    readThread.set(Thread.currentThread().name)
                    BackgroundRunConditions(
                        keepAliveAvailable = !DistributionCapabilities.backgroundKeepAliveAvailable,
                        exactAlarmAvailable = !DistributionCapabilities.exactAlarmAvailable,
                        exactAlarmGranted = true,
                        batteryUnrestricted = true,
                        notificationsAllowed = true,
                    )
                },
                dispatcher = dispatcher,
            )

            assertThat(reads.get()).isEqualTo(1)
            assertThat(readThread.get()).isEqualTo("bg-conditions-io-test")
            assertThat(loaded.exactAlarmGranted).isTrue()
            assertThat(loaded.batteryUnrestricted).isTrue()
            assertThat(loaded.notificationsAllowed).isTrue()

            // 二次进入页面时复用已探测的系统权限状态，但渠道能力始终对齐构建配置常量。
            val warmInitial = BackgroundRunConditionsCache.initial()
            assertThat(warmInitial.exactAlarmGranted).isTrue()
            assertThat(warmInitial.batteryUnrestricted).isTrue()
            assertThat(warmInitial.notificationsAllowed).isTrue()
            assertThat(warmInitial.keepAliveAvailable).isEqualTo(DistributionCapabilities.backgroundKeepAliveAvailable)
            assertThat(warmInitial.exactAlarmAvailable).isEqualTo(DistributionCapabilities.exactAlarmAvailable)
        } finally {
            dispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `后台任务组序号只计算平台实际可见的前置组`() {
        assertThat(backgroundJobsOrdinal(false, false)).isEqualTo(1)
        assertThat(backgroundJobsOrdinal(false, true)).isEqualTo(2)
        assertThat(backgroundJobsOrdinal(true, false)).isEqualTo(2)
        assertThat(backgroundJobsOrdinal(true, true)).isEqualTo(3)
    }

    @Test
    fun `后台与定时设置页使用LazyColumn惰性渲染且组合期不执行同步Binder探测`() {
        val source = resolveSharedSource(
            nativeUiRoot,
            "ui/settings/BackgroundActivitySettingsScreen.kt",
        ).readText()

        assertThat(source).contains("LazyColumn(")
        assertThat(source).contains("items(")
        assertThat(source).contains("InfinitySequenceHeader(")
        assertThat(source).doesNotContain("verticalScroll(")
        assertThat(source).doesNotContain("jobs.forEach")
        assertThat(source).doesNotContain("schedules.forEach")
        assertThat(source).doesNotContain("mutableStateOf(readConditions(context))")
        assertThat(source).contains("BackgroundRunConditionsCache.initial()")
        assertThat(source).contains("loadBackgroundRunConditions(")
    }
}
