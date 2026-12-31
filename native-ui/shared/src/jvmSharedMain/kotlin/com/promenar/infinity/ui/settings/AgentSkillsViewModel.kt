package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.skills.AgentSkillConflictException
import com.promenar.infinity.data.skills.AgentSkillFormatException
import com.promenar.infinity.data.skills.AgentSkillMetadata
import com.promenar.infinity.data.skills.AgentSkillStore
import com.promenar.infinity.data.skills.InstalledAgentSkill
import com.promenar.infinity.data.skills.ParsedSkillDocument
import com.promenar.infinity.data.skills.SkillBatchResult
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillScope
import com.promenar.infinity.data.skills.SkillSourceGroup
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.skills.setGroupEnabled
import com.promenar.infinity.data.skills.sourceGroups
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.LegacyImageUri
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 技能包设置页的一次性结果；由界面消费后清除。 */
sealed interface AgentSkillEvent {
    data class Installed(val name: String) : AgentSkillEvent
    data class Conflict(val name: String, val retry: () -> Unit) : AgentSkillEvent
    data class Failed(val message: String) : AgentSkillEvent
}

class AgentSkillsViewModel(
    private val store: AgentSkillStore,
    private val openInput: (LegacyImageUri) -> InputStream? = { null },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val catalog: SkillCatalog? = null,
    remoteChanges: kotlinx.coroutines.flow.Flow<Long>? = null,
) : ViewModel() {
    val skills: StateFlow<List<InstalledAgentSkill>> = store.skills

    private val _event = MutableStateFlow<AgentSkillEvent?>(null)
    val event: StateFlow<AgentSkillEvent?> = _event.asStateFlow()

    private var workspace: SkillWorkspace? = null
    @Volatile
    private var lastObservedCatalogRevision: Long = Long.MIN_VALUE
    private val inFlightScanCount = java.util.concurrent.atomic.AtomicInteger(0)
    private val pendingExternalRevision = java.util.concurrent.atomic.AtomicLong(Long.MIN_VALUE)
    private val refreshMutex = kotlinx.coroutines.sync.Mutex()
    private val _groups = MutableStateFlow<List<SkillSourceGroup>>(emptyList())
    val groups: StateFlow<List<SkillSourceGroup>> = _groups.asStateFlow()
    private val _batchResult = MutableStateFlow<SkillBatchResult?>(null)
    val batchResult: StateFlow<SkillBatchResult?> = _batchResult.asStateFlow()

    init {
        if (remoteChanges != null) viewModelScope.launch {
            // 跳过远端同步流初始 0L 哨兵值，仅在真实远端配置变更时重扫。
            remoteChanges.collect { revision ->
                if (revision > 0L) {
                    withContext(ioDispatcher) { store.refreshEnabled() }
                    refreshGroupsInternal()
                }
            }
        }
        if (catalog != null) {
            viewModelScope.launch {
                // 跳过 catalog.revision 初始 StateFlow 重放值（0L）及本次扫描自身触发的修订号递增；
                // 扫描期间到达的外部修订写入 pendingExternalRevision，由 refreshGroupsInternal 串行收尾补扫，绝不丢事件。
                catalog.revision.drop(1).collect { revision ->
                    if (inFlightScanCount.get() > 0) {
                        pendingExternalRevision.updateAndGet { maxOf(it, revision) }
                        return@collect
                    }
                    if (revision == lastObservedCatalogRevision) return@collect
                    try {
                        refreshGroupsInternal()
                        withContext(ioDispatcher) { store.refresh() }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        _event.value = AgentSkillEvent.Failed(failure.message?.take(160) ?: "技能列表刷新失败")
                    }
                }
            }
        }
    }

    /** 设置页传 null；会话或项目入口可传入已解析的当前工作区。 */
    fun bindWorkspace(workspace: SkillWorkspace?): Job {
        this.workspace = workspace
        return refreshGroups()
    }

    /** 独立挂起刷新分组，不套用 launchMutation，避免单次刷新触发 2× scan + 1× store.refresh。 */
    fun refreshGroups(): Job = viewModelScope.launch {
        try {
            refreshGroupsInternal()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            _event.value = AgentSkillEvent.Failed(failure.message?.take(160) ?: "技能列表刷新失败")
        }
    }

    fun setGroupEnabled(scope: SkillScope, enabled: Boolean): Job = setManyEnabled(scope, enabled)

    fun setAllEnabled(enabled: Boolean): Job = setManyEnabled(null, enabled)

    fun consumeBatchResult() { _batchResult.value = null }

    private fun setManyEnabled(scope: SkillScope?, enabled: Boolean): Job = launchMutation {
        val currentCatalog = checkNotNull(catalog) { "未配置统一技能目录" }
        _batchResult.value = currentCatalog.setGroupEnabled(currentCatalog.scan(workspace), scope, enabled)
    }

    private suspend fun refreshGroupsInternal() {
        val currentCatalog = catalog ?: return
        refreshMutex.lock()
        try {
            while (true) {
                val beforeRev = currentCatalog.revision.value
                pendingExternalRevision.set(Long.MIN_VALUE)
                inFlightScanCount.incrementAndGet()
                val snapshot = try {
                    withContext(ioDispatcher) {
                        currentCatalog.scan(workspace)
                    }
                } finally {
                    inFlightScanCount.decrementAndGet()
                }
                val afterRev = currentCatalog.revision.value
                lastObservedCatalogRevision = afterRev
                _groups.value = snapshot.sourceGroups()
                // 若扫描期间发生超过一次自增（并发外部写入）或扫描后已收到更新的修订号，则立即补扫并同步 store。
                val pendingRev = pendingExternalRevision.getAndSet(Long.MIN_VALUE)
                val concurrentExternalBump = afterRev > beforeRev + 1L || pendingRev > afterRev
                if (!concurrentExternalBump) break
                withContext(ioDispatcher) { store.refresh() }
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    fun consumeEvent() {
        _event.value = null
    }

    /** 按内容识别 ZIP（`PK\u0003\u0004` 魔数）或单个 SKILL.md 后安装（Android SAF URI 入口）。 */
    fun import(uri: LegacyImageUri, overwrite: Boolean = false): Job =
        importFromStream(open = { openInput(uri) }, overwrite = overwrite)

    /** 跨平台文件导入入口：Desktop 通过文件选择器传入本地路径后按魔数识别 ZIP 或 SKILL.md。 */
    fun importFile(file: File, overwrite: Boolean = false): Job =
        importFromStream(open = { file.takeIf { it.isFile }?.inputStream() }, overwrite = overwrite)

    /** 跨平台流导入入口：允许宿主自行提供输入流工厂，冲突重试时重新打开输入流。 */
    fun importFromStream(open: () -> InputStream?, overwrite: Boolean = false): Job = launchMutation(
        onConflict = if (overwrite) null else fun() { importFromStream(open, overwrite = true) },
    ) {
        val name = withContext(ioDispatcher) {
            val stream = open() ?: throw AgentSkillFormatException("无法读取所选文件")
            BufferedInputStream(stream).use { input ->
                input.mark(4)
                val magic = ByteArray(4)
                val read = input.read(magic)
                input.reset()
                if (read == 4 && magic.contentEquals(ZIP_MAGIC)) {
                    store.installZip(input, overwrite).name
                } else {
                    val bytes = readAtMost(input, AgentSkillStore.MAX_METADATA_FILE_BYTES)
                        ?: throw AgentSkillFormatException("SKILL.md 超过 ${AgentSkillStore.formatByteLimit(AgentSkillStore.MAX_METADATA_FILE_BYTES.toLong())}")
                    val text = AgentSkillStore.decodeText(bytes)
                        ?: throw AgentSkillFormatException("不是 ZIP 或 UTF-8 文本")
                    store.installMarkdown(text, overwrite).name
                }
            }
        }
        _event.value = AgentSkillEvent.Installed(name)
    }

    fun save(previousName: String?, name: String, description: String, body: String): Job = launchMutation {
        val existing = previousName?.let(store::find)?.metadata
        val metadata = AgentSkillMetadata(
            name = name.trim(),
            description = description.trim(),
            license = existing?.license,
            allowedTools = existing?.allowedTools.orEmpty(),
        )
        withContext(ioDispatcher) { store.save(previousName, metadata, body) }
        _event.value = AgentSkillEvent.Installed(metadata.name)
    }

    fun setEnabled(name: String, enabled: Boolean): Job = launchMutation {
        if (catalog == null) withContext(ioDispatcher) { store.setEnabled(name, enabled) }
        else catalog.setEnabled(catalog.scan(null).user.single { it.name == name }, enabled)
    }

    fun delete(name: String): Job = launchMutation {
        if (catalog == null) withContext(ioDispatcher) { store.delete(name) }
        else catalog.delete(catalog.scan(null).user.single { it.name == name })
    }

    suspend fun loadDocument(name: String): ParsedSkillDocument? = withContext(ioDispatcher) { store.readDocument(name) }

    private fun launchMutation(
        onConflict: (() -> Unit)? = null,
        block: suspend () -> Unit,
    ): Job = viewModelScope.launch {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (conflict: AgentSkillConflictException) {
            _event.value = if (onConflict != null) {
                AgentSkillEvent.Conflict(conflict.name, onConflict)
            } else {
                AgentSkillEvent.Failed(conflict.message.orEmpty())
            }
        } catch (format: AgentSkillFormatException) {
            _event.value = AgentSkillEvent.Failed(format.message.orEmpty())
        } catch (failure: Exception) {
            _event.value = AgentSkillEvent.Failed(failure.message?.take(160) ?: failure::class.simpleName.orEmpty())
        } finally {
            try {
                refreshGroupsInternal()
                withContext(ioDispatcher) { store.refresh() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _event.value = AgentSkillEvent.Failed(failure.message?.take(160) ?: "技能列表刷新失败")
            }
        }
    }

    companion object {
        private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

        private fun readAtMost(input: InputStream, limit: Int): ByteArray? {
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val read = input.read(chunk)
                if (read < 0) return out.toByteArray()
                if (out.size() + read > limit) return null
                out.write(chunk, 0, read)
            }
        }

        fun factory(
            store: AgentSkillStore,
            catalog: SkillCatalog? = null,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            remoteChanges: kotlinx.coroutines.flow.Flow<Long>? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AgentSkillsViewModel(
                    store = store,
                    openInput = { null },
                    ioDispatcher = ioDispatcher,
                    catalog = catalog,
                    remoteChanges = remoteChanges,
                )
            }
        }

        fun factory(application: LegacyApplication): ViewModelProvider.Factory =
            legacyAgentSkillsViewModelFactory(application)
    }
}

internal expect fun legacyAgentSkillsViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory
