package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.chat.manager.SystemPromptSections.pluginCapabilityGuidance
import java.util.concurrent.CancellationException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PluginCapabilityTest {
    private val entry = PluginEntry(
        "sample", "com.promenar.infinity.plugin.sample", 1, "1.2.3", 31, emptyList(),
        2, 2, "a".repeat(64), "b".repeat(64), 123, "sample.apk", null,
        title = "不可进入提示", summary = "仅用于展示",
    )
    private val binding = PluginBinding(entry, enabled = true, first = 1, updated = 2)

    @Test fun `只列已公开的命令和可导入的顶层模块且保留真实大小写`() {
        val index = PluginCapabilityIndex()
        listOf("deckcmd_worker", "worker", "decklegacy", "bad\nname", "${'$'}HOME").forEach(index::command)
        listOf(
            "Pack/__init__.py", "Pack/lib/__init__.py", "Pack/class.py", "solo.py", "cached.pyc",
            "metadata.dist-info/RECORD", "lib/data.txt", "not-a-module.py", "bad\nname.py",
            "README", "LICENSE", "alias/../__init__.py", "__main__.py", "private/start.py",
        ).forEach(index::wheelMember)
        index.extension("sample_native")
        val snapshot = index.snapshot(entry)
        assertThat(snapshot.commands).containsExactly("decklegacy", "worker").inOrder()
        assertThat(snapshot.modules).containsExactly("Pack", "cached", "sample_native", "solo").inOrder()
        val text = pluginCapabilityGuidance(listOf(snapshot), shell = true)
        assertThat(text).contains("sample@1.2.3")
        assertThat(text).contains("worker")
        assertThat(text).contains("Pack")
        assertThat(text).doesNotContain("不可进入提示")
        assertThat(text).doesNotContain("仅用于展示")
        assertThat(pluginCapabilityGuidance(listOf(snapshot), shell = false)).doesNotContain("worker")
    }

    @Test fun `能力提示受限且不会截断成伪造标识符`() {
        val index = PluginCapabilityIndex()
        repeat(300) { index.wheelMember("package_${it}_end/__init__.py") }
        val text = pluginCapabilityGuidance(listOf(index.snapshot(entry)), shell = true)
        assertThat(text.length).isAtMost(1200)
        assertThat(text).contains("…")
        assertThat(text).contains("package_0_end")
        assertThat(text).doesNotContainMatch("package_[0-9]+…")
    }

    @Test fun `逐轮复查授权实例且仅缓存当前仍启用的成功结果`() {
        val cache = PluginCapabilityCache()
        var active = listOf(binding)
        var scans = 0
        fun snapshot() = cache.snapshot({ active }) {
            scans++
            PluginCapabilityIndex().apply { command("tool") }.snapshot(it)
        }
        assertThat(snapshot()).hasSize(1)
        assertThat(snapshot()).hasSize(1)
        assertThat(scans).isEqualTo(1)
        active = listOf(binding.copy(first = 4, updated = 5))
        assertThat(snapshot()).hasSize(1)
        assertThat(scans).isEqualTo(2)
        active = emptyList()
        assertThat(snapshot()).isEmpty()
        active = listOf(binding)
        assertThat(snapshot()).hasSize(1)
        assertThat(scans).isEqualTo(3)
    }

    @Test fun `读取时撤销不返回能力且单包失败不污染其余结果`() {
        val cache = PluginCapabilityCache()
        var active = listOf(binding)
        val index = PluginCapabilityIndex().apply { command("tool") }
        val withdrawn = cache.snapshot({ active }) {
            active = emptyList()
            index.snapshot(it)
        }
        assertThat(withdrawn).isEmpty()
        active = listOf(binding, binding.copy(entry = entry.copy(id = "other")))
        val partial = cache.snapshot({ active }) {
            if (it == entry) error("不可用")
            index.snapshot(it)
        }
        assertThat(partial.map { it.id }).containsExactly("other")
        assertThat(cache.snapshot({ active }, index::snapshot)).hasSize(2)
        assertThrows<CancellationException> {
            PluginCapabilityCache().snapshot({ active }) { throw CancellationException() }
        }
    }
}
