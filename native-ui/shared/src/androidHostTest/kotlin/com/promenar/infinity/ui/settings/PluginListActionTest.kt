package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.capability.PluginEntry
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Test

class PluginListActionTest {
    private val item = PluginItem(
        entry = PluginEntry(
            id = "office", packageName = "com.promenar.infinity.plugin.office",
            versionCode = 2L, versionName = "2.0", minSdk = 31, abis = emptyList(),
            minHostProtocol = 2, maxHostProtocol = 2, certSha256 = "0".repeat(64),
            sha256 = "1".repeat(64), sizeBytes = 1024L, filename = "office.apk", url = null,
        ),
        label = "表格", installedVersion = null, enabled = false,
        update = false, compatible = true, trusted = true,
    )
    private val idle = PluginViewState(items = listOf(item), busy = false)

    @Test fun `新装和更新共用安装入口，当前版本仅展示状态`() {
        val installed = item.copy(installedVersion = "1.0")
        assertThat(idle.rowAction(item)).isEqualTo(PluginRowAction.Install)
        assertThat(idle.rowAction(installed.copy(update = true))).isEqualTo(PluginRowAction.Update)
        assertThat(idle.rowAction(installed)).isEqualTo(PluginRowAction.Status)
        assertThat(idle.rowAction(installed.copy(enabled = true))).isEqualTo(PluginRowAction.Status)
    }

    @Test fun `未配置或不可信不兼容时禁止新装和更新`() {
        for (candidate in listOf(item, item.copy(installedVersion = "1.0", update = true))) {
            assertThat(idle.copy(configured = false).rowAction(candidate)).isEqualTo(PluginRowAction.Status)
            assertThat(idle.rowAction(candidate.copy(trusted = false))).isEqualTo(PluginRowAction.Status)
            assertThat(idle.rowAction(candidate.copy(compatible = false))).isEqualTo(PluginRowAction.Status)
        }
    }

    @Test fun `刷新与其他插件下载时保留安装按钮但禁止点击，只有当前下载行可以取消`() {
        val refreshing = idle.copy(busy = true)
        val downloading = refreshing.copy(activeId = item.entry.id)
        val other = item.copy(entry = item.entry.copy(id = "runtime"))
        assertThat(refreshing.rowAction(item)).isEqualTo(PluginRowAction.Install)
        assertThat(refreshing.canStartInstall(item.entry)).isFalse()
        assertThat(downloading.rowAction(other)).isEqualTo(PluginRowAction.Install)
        assertThat(downloading.copy(items = listOf(item, other)).canStartInstall(other.entry)).isFalse()
        assertThat(downloading.rowAction(item)).isEqualTo(PluginRowAction.Cancel)
        assertThat(downloading.canCancel(other.entry)).isFalse()
        assertThat(downloading.canCancel(item.entry)).isTrue()
        assertThat(idle.canCancel(item.entry)).isFalse()
    }

    @Test fun `刷新后拒绝旧行的安装回调`() {
        assertThat(idle.canStartInstall(item.entry)).isTrue()
        assertThat(idle.canStartInstall(item.entry.copy(versionCode = 1L))).isFalse()
        assertThat(idle.copy(items = emptyList()).canStartInstall(item.entry)).isFalse()
        assertThat(idle.copy(items = listOf(item.copy(installedVersion = "2.0"))).canStartInstall(item.entry)).isFalse()
    }

    @Test fun `接收文件后仍等待安装器交接，且正确传递未交接结果`() = runBlocking {
        for (sent in listOf(true, false)) {
            val channel = Channel<PluginManagerModel.Transfer>(Channel.RENDEZVOUS)
            val transfer = PluginManagerModel.Transfer(1L, item.entry, File("office.apk"))
            val result = async { transfer.handoff(channel) }
            val pending = channel.receive()
            yield()
            try {
                assertThat(result.isCompleted).isFalse()
            } finally {
                pending.finish(sent)
            }
            assertThat(result.await()).isEqualTo(sent)
        }
    }
}
