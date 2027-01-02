package com.promenar.infinity.ui.settings

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.data.plugins.PluginStore
import com.promenar.infinity.domain.capability.PluginFeedUnavailable
import com.promenar.infinity.domain.capability.PluginEntry
import com.promenar.infinity.domain.capability.PluginPayload
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class PluginViewState(
    val items: List<PluginItem> = emptyList(),
    val busy: Boolean = true,
    val activeId: String? = null,
    val progress: Float? = null,
    val message: Int? = null,
    val unpublished: Boolean = false,
    val configured: Boolean = true,
)

internal data class PluginItem(
    val entry: PluginEntry,
    val label: String,
    val installedVersion: String?,
    val enabled: Boolean,
    val update: Boolean,
    val compatible: Boolean,
    val trusted: Boolean,
)

internal enum class PluginAction { Refresh, Install, Enable, Disable, Manage, Cancel }

internal enum class PluginRowAction {
    Status, Install, Update, Cancel;

    val installs get() = this == Install || this == Update
}

internal fun PluginViewState.rowAction(item: PluginItem): PluginRowAction = when {
    busy && activeId == item.entry.id -> PluginRowAction.Cancel
    !configured || !item.trusted || !item.compatible -> PluginRowAction.Status
    item.installedVersion == null -> PluginRowAction.Install
    item.update -> PluginRowAction.Update
    else -> PluginRowAction.Status
}

// 目录刷新、系统授权和动效退出都可能晚于点击，按最新目录重新核对目标。
internal fun PluginViewState.canStartInstall(entry: PluginEntry?): Boolean =
    !busy && items.any { it.entry == entry && rowAction(it).installs }

internal fun PluginViewState.canCancel(entry: PluginEntry?): Boolean =
    busy && activeId != null && activeId == entry?.id

internal class PluginManagerModel(private val app: Application) : AndroidViewModel(app) {
    val state = MutableStateFlow(PluginViewState())
    class Transfer(val serial: Long, val entry: PluginEntry, val file: File) {
        private val finished = kotlinx.coroutines.CompletableDeferred<Boolean>()

        suspend fun handoff(channel: Channel<Transfer>): Boolean {
            // 发送成功只代表页面收件，必须等校验和启动完成再放开列表操作。
            channel.send(this)
            return finished.await()
        }

        @Volatile var sent = false
            private set

        fun finish(sent: Boolean) {
            this.sent = sent
            finished.complete(sent)
        }
    }
    val installers = Channel<Transfer>(Channel.RENDEZVOUS, onUndeliveredElement = { it.finish(false) })
    private var serial = 0L
    fun current(transfer: Transfer) = transfer.serial == serial
    private var job: Job? = null
    private var opened = false
    var requested: PluginEntry? = null

    fun resume() {
        if (job?.isActive == true) return
        run(if (opened) null else PluginAction.Refresh)
        opened = true
    }

    private fun load(store: PluginStore) {
        val rows = store.records().map { row ->
            val label = row.entry.title ?: row.entry.id.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            PluginItem(row.entry, label, row.version, row.enabled, row.update, row.compatible, row.trusted)
        }
        state.update { it.copy(items = rows, configured = true,
            message = if (store.expired) R.string.plugin_expired else null) }
    }

    fun occupied(id: String): Boolean {
        if (!PluginPayload.inUse(id)) return false
        state.update { it.copy(message = R.string.plugin_in_use) }
        return true
    }

    fun error() = state.update { it.copy(message = R.string.plugin_system_error) }

    fun run(action: PluginAction?, entry: PluginEntry? = null) {
        if (action == PluginAction.Cancel) {
            if (!state.value.canCancel(entry)) return
            serial++
            job?.cancel()
            return
        }
        if (job?.isCompleted == false) return
        if (action == PluginAction.Install && !state.value.canStartInstall(entry)) return
        val token = ++serial
        state.update { it.copy(busy = true, activeId = entry?.id.takeIf { action == PluginAction.Install }, message = null, unpublished = false) }
        job = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val store = PluginStore.get(app)
                    if (store == null) {
                        state.update { it.copy(configured = false) }
                        return@withContext
                    }
                    when (action) {
                        PluginAction.Refresh -> {
                            load(store)
                            store.refresh()
                        }
                        PluginAction.Enable, PluginAction.Disable ->
                            store.setEnabled(requireNotNull(entry), action == PluginAction.Enable)
                        PluginAction.Install -> {
                            val file = store.download(requireNotNull(entry)) { done, total ->
                                state.update { it.copy(progress = done.toFloat() / total) }
                            }
                            val transfer = Transfer(token, entry, file)
                            try {
                                currentCoroutineContext().ensureActive()
                                if (!transfer.handoff(installers)) return@withContext
                            } finally {
                                if (!transfer.sent) file.delete()
                            }
                        }
                        else -> Unit
                    }
                    load(store)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: PluginFeedUnavailable) {
                state.update { it.copy(unpublished = it.items.isEmpty()) }
            } catch (_: IOException) {
                state.update { it.copy(message = R.string.plugin_io_error) }
            } catch (_: Exception) {
                state.update { it.copy(message = R.string.plugin_invalid) }
            } finally {
                state.update { it.copy(busy = false, activeId = null, progress = null) }
            }
        }
    }
}

@Composable
fun PluginManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val model = viewModel<PluginManagerModel>()
    val state by model.state.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val entry = model.requested
        model.requested = null
        if (entry != null && context.packageManager.canRequestPackageInstalls()) {
            model.run(PluginAction.Install, entry)
        } else model.error()
    }
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.resume()
    }
    LifecycleResumeEffect(model) {
        model.resume()
        onPauseOrDispose { }
    }
    androidx.compose.runtime.LaunchedEffect(model) {
        for (transfer in model.installers) {
            val file = transfer.file
            var sent = false
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(PluginStore.get(context)).verifyHandoff(file, transfer.entry)
                }
                if (!model.current(transfer) || model.occupied(transfer.entry.id)) continue
                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                @Suppress("DEPRECATION")
                val target = requireNotNull(context.packageManager.resolveActivity(intent,
                    PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo)
                require(target.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0)
                installer.launch(intent.setClassName(target.packageName, target.name))
                sent = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                model.error()
            } finally {
                transfer.finish(sent)
            }
        }
    }
    PluginManagerContent(state, onBack) { action, item ->
        if (action == PluginAction.Install &&
            (model.requested != null || !model.state.value.canStartInstall(item?.entry))) return@PluginManagerContent
        if ((action == PluginAction.Manage || action == PluginAction.Install) &&
            item != null && model.occupied(item.entry.id)) return@PluginManagerContent
        try {
            when (action) {
                PluginAction.Manage -> context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", requireNotNull(item).entry.packageName, null)))
                PluginAction.Install -> {
                    val entry = requireNotNull(item).entry
                    if (context.packageManager.canRequestPackageInstalls()) model.run(action, entry)
                    else {
                        model.requested = entry
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.fromParts("package", context.packageName, null)))
                    }
                }
                else -> model.run(action, item?.entry)
            }
        } catch (_: Exception) {
            if (action == PluginAction.Install) model.requested = null
            model.error()
        }
    }
}
