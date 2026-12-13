package com.promenar.infinity.ui.settings

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.distribution.DistributionCapabilities
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors

class BackgroundActivitySettingsTest {

    private val moduleRoot = File(System.getProperty("user.dir") ?: ".").let { root ->
        if (root.resolve("src/androidMain").isDirectory) root else root.resolve("shared")
    }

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
    fun `惰性分组卡片圆角按位置准确分配并复用常量实例`() {
        val single = lazyGroupCardShape(index = 0, count = 1)
        assertThat(single.topStart).isEqualTo(CornerSize(20.dp))
        assertThat(single.topEnd).isEqualTo(CornerSize(20.dp))
        assertThat(single.bottomStart).isEqualTo(CornerSize(20.dp))
        assertThat(single.bottomEnd).isEqualTo(CornerSize(20.dp))

        val top = lazyGroupCardShape(index = 0, count = 3)
        assertThat(top.topStart).isEqualTo(CornerSize(20.dp))
        assertThat(top.topEnd).isEqualTo(CornerSize(20.dp))
        assertThat(top.bottomStart).isEqualTo(CornerSize(0.dp))
        assertThat(top.bottomEnd).isEqualTo(CornerSize(0.dp))

        val middle = lazyGroupCardShape(index = 1, count = 3)
        assertThat(middle.topStart).isEqualTo(CornerSize(0.dp))
        assertThat(middle.topEnd).isEqualTo(CornerSize(0.dp))
        assertThat(middle.bottomStart).isEqualTo(CornerSize(0.dp))
        assertThat(middle.bottomEnd).isEqualTo(CornerSize(0.dp))

        val bottom = lazyGroupCardShape(index = 2, count = 3)
        assertThat(bottom.topStart).isEqualTo(CornerSize(0.dp))
        assertThat(bottom.topEnd).isEqualTo(CornerSize(0.dp))
        assertThat(bottom.bottomStart).isEqualTo(CornerSize(20.dp))
        assertThat(bottom.bottomEnd).isEqualTo(CornerSize(20.dp))

        // 相同形态直接返回文件级只读常量，滚列表零分配。
        assertThat(lazyGroupCardShape(index = 0, count = 5)).isSameInstanceAs(top)
        assertThat(lazyGroupCardShape(index = 2, count = 5)).isSameInstanceAs(middle)
        assertThat(lazyGroupCardShape(index = 4, count = 5)).isSameInstanceAs(bottom)
    }

    @Test
    fun `后台与定时设置页使用LazyColumn惰性渲染且组合期不执行同步Binder探测`() {
        val source = moduleRoot.resolve(
            "src/androidMain/kotlin/com/promenar/infinity/ui/settings/BackgroundActivitySettingsScreen.kt",
        ).readText()

        assertThat(source).contains("LazyColumn(")
        assertThat(source).contains("itemsIndexed(")
        assertThat(source).doesNotContain("verticalScroll(")
        assertThat(source).doesNotContain("jobs.forEach")
        assertThat(source).doesNotContain("schedules.forEach")
        assertThat(source).doesNotContain("mutableStateOf(readConditions(context))")
        assertThat(source).contains("BackgroundRunConditionsCache.initial()")
        assertThat(source).contains("loadBackgroundRunConditions(")
    }
}
