package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.inference.LocalHardwareProfile
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.utils.AtomicFileOps
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.utils.diagnosticSnapshot
import com.promenar.infinity.utils.init
import com.promenar.infinity.utils.PlatformMonotonicClock
import com.promenar.infinity.utils.SensitiveDataRedactor
import com.promenar.infinity.utils.SynchronizedResettableResource
import com.promenar.infinity.utils.sanitizeDiagnosticFields
import java.io.IOException
import java.nio.file.Path
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopFoundationTest {
    @Test
    fun `桌面构建信息与发行能力一致`() {
        assertThat(AppBuildInfo.isDesktop).isTrue()
        assertThat(AppBuildInfo.distribution).isEqualTo("desktop")
        assertThat(AppBuildInfo.allFilesAccessAvailable).isTrue()
        assertThat(AppBuildInfo.exactAlarmAvailable).isFalse()
        assertThat(AppBuildInfo.localInferenceAvailable).isEqualTo(LocalHardwareProfile.isAppleSiliconMac())

        assertThat(DistributionCapabilities.channel).isEqualTo(AppBuildInfo.distribution)
        assertThat(DistributionCapabilities.allFilesAccessAvailable).isEqualTo(AppBuildInfo.allFilesAccessAvailable)
        assertThat(DistributionCapabilities.exactAlarmAvailable).isEqualTo(AppBuildInfo.exactAlarmAvailable)
        assertThat(DistributionCapabilities.linuxRuntimeAvailable).isFalse()
        assertThat(DistributionCapabilities.backgroundKeepAliveAvailable).isFalse()
    }

    @Test
    fun `敏感数据清洗移除 Bearer API key 和密钥前缀值`() {
        assertThat(SensitiveDataRedactor.redactMessage("Bearer fixture-bearer"))
            .doesNotContain("fixture-bearer")
        assertThat(SensitiveDataRedactor.redactMessage("api_key=fixture-api-key"))
            .doesNotContain("fixture-api-key")
        assertThat(SensitiveDataRedactor.redactSecretsOnly("使用 sk-fixture-secret"))
            .isEqualTo("使用 [omitted]")
    }

    @Test
    fun `并发访问只创建一个资源实例且重置后可重新创建`() {
        val disposed = mutableListOf<Any>()
        val resource = SynchronizedResettableResource<Any> { disposed.add(it) }
        val creations = AtomicInteger()
        val start = CyclicBarrier(4)
        val workers = Executors.newFixedThreadPool(4)
        try {
            val pending = List(4) {
                workers.submit<Any> {
                    start.await(5, SECONDS)
                    resource.getOrCreate {
                        creations.incrementAndGet()
                        Any()
                    }
                }
            }
            val instances = pending.map { it.get(5, SECONDS) }
            val original = instances.first()
            assertThat(creations.get()).isEqualTo(1)
            instances.forEach { assertThat(it).isSameInstanceAs(original) }
            assertThat(resource.peek()).isSameInstanceAs(original)

            resource.reset()
            assertThat(disposed).containsExactly(original)
            assertThat(resource.peek()).isNull()
            val replacement = resource.getOrCreate { Any() }
            assertThat(replacement).isNotSameInstanceAs(original)
            assertThat(resource.getOrCreate { error("已有资源实例时不应再次创建。") }).isSameInstanceAs(replacement)
        } finally {
            workers.shutdownNow()
        }
    }

    @Test
    fun `原子写创建父目录并完整覆盖文件`(@TempDir directory: Path) {
        val target = directory.resolve("nested/data.bin").toFile()
        val initial = byteArrayOf(1, 2, 3)
        AtomicFileOps.writeBytesAtomically(target, initial)
        assertThat(target.readBytes()).isEqualTo(initial)

        val replacement = byteArrayOf(4)
        AtomicFileOps.writeBytesAtomically(target, replacement)
        assertThat(target.readBytes()).isEqualTo(replacement)

        AtomicFileOps.writeTextAtomically(target, "桌面文本")
        assertThat(target.readText()).isEqualTo("桌面文本")
        AtomicFileOps.writeTextAtomically(target, "更新", Charsets.UTF_16LE)
        assertThat(target.readText(Charsets.UTF_16LE)).isEqualTo("更新")
        assertThat(target.parentFile.list()!!.toList()).containsExactly(target.name)
    }

    @Test
    fun `原子写替换失败时清理同目录的临时文件`(@TempDir directory: Path) {
        val target = directory.resolve("occupied").toFile()
        val existing = target.resolve("keep.txt")
        AtomicFileOps.writeTextAtomically(existing, "保留内容")

        assertThrows<IOException> { AtomicFileOps.writeTextAtomically(target, "新内容") }

        assertThat(existing.readText()).isEqualTo("保留内容")
        assertThat(directory.toFile().list()!!.toList()).containsExactly(target.name)
    }

    @Test
    fun `桌面单调时钟读数非负且不倒退`() {
        var previous = PlatformMonotonicClock.elapsedRealtimeMs()
        assertThat(previous).isAtLeast(0L)
        repeat(32) {
            val current = PlatformMonotonicClock.elapsedRealtimeMs()
            assertThat(current).isAtLeast(previous)
            previous = current
        }
    }

    @Test
    fun `桌面日志可记录已脱敏的诊断与错误`(@TempDir directory: Path) {
        val logDir = directory.resolve("diagnostics").toFile()
        InfinityLogger.init(logDir)
        assertThat(logDir.isDirectory).isTrue()

        val fields = mapOf(
            "authorization" to "Bearer fixture-bearer",
            "apiKey" to "fixture-api-key",
            "secret" to "fixture-secret",
            "count" to 3,
            "detail" to "sk-fixture-secret",
        )
        val sanitized = sanitizeDiagnosticFields(fields)
        for (key in listOf("authorization", "apiKey", "secret")) {
            assertThat(sanitized[key]).isEqualTo("[omitted]")
        }
        assertThat(sanitized["count"]).isEqualTo(3)

        InfinityLogger.log("桌面日志 Bearer fixture-bearer")
        InfinityLogger.logError("desktop-foundation", IllegalStateException("sk-fixture-secret"))
        InfinityLogger.diagnostic("desktop.ready")
        InfinityLogger.diagnostic("desktop.foundation", fields)

        val entries = InfinityLogger.diagnosticSnapshot()
        assertThat(entries.last { it.event == "desktop.ready" }.fields).isEmpty()
        val entry = entries.last { it.event == "desktop.foundation" }
        assertThat(entry.fields).containsExactlyEntriesIn(sanitized + ("detail" to "[omitted]"))
        val error = entries.last { it.event == "app.error" && it.fields["tag"] == "desktop-foundation" }
        val errorSummary = error.fields["error"] as String
        assertThat(errorSummary).contains("IllegalStateException")
        assertThat(errorSummary).doesNotContain("sk-fixture-secret")
    }
}
