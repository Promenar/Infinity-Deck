package com.promenar.infinity.ui.settings

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.skills.AgentSkillStore
import com.promenar.infinity.data.skills.InMemoryPreferences
import com.promenar.infinity.data.skills.FileSkillCatalog
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillCatalogFiles
import com.promenar.infinity.data.skills.SkillScope
import com.promenar.infinity.data.skills.SkillSnapshot
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.storage.JvmBoundRealPathFileSystem
import io.mockk.mockk
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgentSkillsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val store = AgentSkillStore(Files.createTempDirectory("skills-vm").toFile(), InMemoryPreferences())
    private var payload: ByteArray = ByteArray(0)
    private val viewModel by lazy {
        AgentSkillsViewModel(store, openInput = { ByteArrayInputStream(payload) }, ioDispatcher = dispatcher)
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun md(name: String, body: String = "Body") = "---\nname: $name\ndescription: Demo\n---\n$body".toByteArray()

    @Test
    fun `imports markdown and zip by content sniffing`() = runTest(dispatcher) {
        payload = md("from-md")
        viewModel.import(mockk<Uri>())
        payload = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("SKILL.md"))
                zip.write(md("from-zip"))
                zip.closeEntry()
            }
        }.toByteArray()
        viewModel.import(mockk<Uri>())

        assertThat(viewModel.skills.value.map { it.metadata.name }).containsExactly("from-md", "from-zip")
        assertThat(viewModel.event.value).isEqualTo(AgentSkillEvent.Installed("from-zip"))
    }

    @Test
    fun `conflict offers replace retry and failures surface message`() = runTest(dispatcher) {
        payload = md("dup", "v1")
        viewModel.import(mockk<Uri>())
        payload = md("dup", "v2")
        viewModel.import(mockk<Uri>())

        val conflict = viewModel.event.value as AgentSkillEvent.Conflict
        conflict.retry()
        assertThat(store.readDocument("dup")!!.body).isEqualTo("v2")

        payload = byteArrayOf(0, 1, 2)
        viewModel.import(mockk<Uri>())
        assertThat(viewModel.event.value).isInstanceOf(AgentSkillEvent.Failed::class.java)
    }

    @Test fun `来源分组和批量操作状态供界面消费`() = runTest(dispatcher) {
        val root = Files.createTempDirectory("skills-groups-vm").toFile()
        val prefs = InMemoryPreferences()
        val groupedStore = AgentSkillStore(root, prefs)
        groupedStore.installMarkdown(md("group-demo").toString(Charsets.UTF_8))
        val catalog = FileSkillCatalog(root, prefs, Files.createTempDirectory("skills-state-vm").toFile(),
            dispatcher, System::currentTimeMillis, SkillCatalogFiles(JvmBoundRealPathFileSystem()))
        val vm = AgentSkillsViewModel(groupedStore, { null }, dispatcher, catalog)
        vm.bindWorkspace(null).join()
        assertThat(vm.groups.value.single { it.scope == SkillScope.USER }.skills).hasSize(1)
        vm.setGroupEnabled(SkillScope.USER, false).join()
        assertThat(vm.groups.value.single { it.scope == SkillScope.USER }.skills.single().status).isEqualTo(SkillStatus.DISABLED)
        assertThat(vm.batchResult.value!!.updatedIds).containsExactly("user:group-demo")
        assertThat(vm.skills.value.single().enabled).isFalse()
        vm.setAllEnabled(true).join()
        assertThat(vm.groups.value.single { it.scope == SkillScope.USER }.enabledCount).isEqualTo(1)
        vm.consumeBatchResult()
        assertThat(vm.batchResult.value).isNull()
    }

    @Test fun `初始化跳过零值 revision 且 bindWorkspace 与 refreshGroups 均只触发单次扫描`() = runTest(dispatcher) {
        val root = Files.createTempDirectory("skills-scan-count").toFile()
        val prefs = InMemoryPreferences()
        val groupedStore = AgentSkillStore(root, prefs)
        groupedStore.installMarkdown(md("single-scan").toString(Charsets.UTF_8))
        val realCatalog = FileSkillCatalog(
            root, prefs, Files.createTempDirectory("skills-scan-state").toFile(),
            dispatcher, System::currentTimeMillis, SkillCatalogFiles(JvmBoundRealPathFileSystem()),
        )
        var scanCount = 0
        val countingCatalog = object : SkillCatalog by realCatalog {
            override suspend fun scan(workspace: SkillWorkspace?): SkillSnapshot {
                scanCount += 1
                return realCatalog.scan(workspace)
            }
        }
        val remoteChanges = MutableStateFlow(0L)
        val vm = AgentSkillsViewModel(groupedStore, { null }, dispatcher, countingCatalog, remoteChanges)

        // 构造时 catalog.revision(0L) 与 remoteChanges(0L) 不应触发无效扫盘
        assertThat(scanCount).isEqualTo(0)

        vm.bindWorkspace(null).join()
        assertThat(scanCount).isEqualTo(1)

        vm.refreshGroups().join()
        assertThat(scanCount).isEqualTo(2)

        remoteChanges.value = 1L
        assertThat(scanCount).isEqualTo(3)
    }
}
