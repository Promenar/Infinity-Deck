package com.promenar.infinity.data.plugins

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.AtomicFile
import com.promenar.infinity.data.exec.PluginRuntime
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.capability.PluginBinding
import com.promenar.infinity.domain.capability.PluginEntry
import com.promenar.infinity.domain.capability.PluginFeed
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal data class PluginRecord(
    val entry: PluginEntry,
    val version: String?,
    val trusted: Boolean,
    val compatible: Boolean,
    val enabled: Boolean,
    val update: Boolean,
)

/** 只使用随安装包交付的公开信任材料。目录和用户选择均不随备份跨设备迁移。 */
internal class PluginStore private constructor(private val app: Context, private val feed: PluginFeed) {
    private val history = AtomicFile(File(app.noBackupFilesDir, "plugin-history.json"))
    private val selections = AtomicFile(File(app.noBackupFilesDir, "plugin-bindings.json"))
    private val refreshLock = Mutex()
    @Volatile private var bindings = emptyMap<String, PluginBinding>()

    init {
        if (history.baseFile.isFile) feed.restoreHistory(history.readFully().decodeToString())
        if (selections.baseFile.isFile) bindings = Json.decodeFromString(selections.readFully().decodeToString())
    }

    private fun save(file: AtomicFile, text: String) {
        val stream = file.startWrite()
        try {
            stream.write(text.toByteArray())
            file.finishWrite(stream)
        } catch (failure: Throwable) {
            file.failWrite(stream)
            throw failure
        }
    }

    suspend fun refresh() = refreshLock.withLock {
        feed.refresh { save(history, it) }
        // 被官方撤下的版本即使再次出现，也需要用户重新授权。
        synchronized(this) {
            persist(bindings.mapValues { (id, item) ->
                if (id in feed.lastVerified) item else item.copy(enabled = false)
            })
        }
    }

    private fun persist(next: Map<String, PluginBinding>) {
        if (next != bindings) {
            save(selections, Json.encodeToString(next))
            bindings = next
        }
    }

    @Suppress("DEPRECATION")
    private fun installed(entry: PluginEntry): PackageInfo? = try {
        app.packageManager.getPackageInfo(entry.packageName, FLAGS)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun matches(info: PackageInfo, entry: PluginEntry): Boolean {
        val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: return false
        val meta = info.applicationInfo ?: return false
        return info.packageName == entry.packageName && info.requestedPermissions.isNullOrEmpty() &&
            info.permissions.isNullOrEmpty() && info.splitNames.isNullOrEmpty() &&
            meta.flags and (ApplicationInfo.FLAG_HAS_CODE or ApplicationInfo.FLAG_DEBUGGABLE) == 0 &&
            meta.minSdkVersion == entry.minSdk && Sha256Utils.hash(signer.toByteArray()) == entry.certSha256
    }

    private fun compatible(entry: PluginEntry) = Build.VERSION.SDK_INT >= entry.minSdk &&
        (entry.abis.isEmpty() || Build.SUPPORTED_ABIS.any { it in entry.abis })

    val expired get() = feed.lastVerified.isNotEmpty() && feed.snapshot.plugins.isEmpty()

    @Synchronized fun records(): List<PluginRecord> {
        val pinned = bindings
        val current = feed.lastVerified
        val fresh = feed.snapshot.plugins
        val next = pinned.toMutableMap()
        val rows = (pinned.mapValues { it.value.entry } + current).values.mapNotNull { entry ->
            val info = installed(entry)
            val id = entry.id
            val binding = pinned[id]
            if (info == null) next.remove(id)
            if (id !in current && info == null) return@mapNotNull null
            val version = info?.longVersionCode
            val signed = info == null || matches(info, entry)
            val active = signed && info != null &&
                binding?.active(current[id], version, info.firstInstallTime, info.lastUpdateTime) != null
            if (!active && info != null && binding?.enabled == true) next[id] = binding.copy(enabled = false)
            val supported = compatible(entry) && id in fresh
            PluginRecord(entry, info?.let { it.versionName ?: it.longVersionCode.toString() },
                signed && id in current && (version == null || version <= entry.versionCode),
                supported, active, version != null && version < entry.versionCode)
        }
        persist(next)
        return rows
    }

    @Synchronized fun setEnabled(entry: PluginEntry, enabled: Boolean) {
        val previous = bindings[entry.id]
        if (enabled) {
            require(feed.snapshot.plugins[entry.id] == entry && compatible(entry))
            val identity = requireNotNull(installed(entry))
            PluginRuntime.validate(app, entry)
            require(feed.snapshot.plugins[entry.id] == entry)
            persist(bindings + (entry.id to PluginBinding(entry, true, identity.firstInstallTime, identity.lastUpdateTime)))
        } else if (previous != null) {
            persist(bindings + (entry.id to previous.copy(enabled = false)))
        }
    }

    @Suppress("DEPRECATION")
    suspend fun download(entry: PluginEntry, progress: (Long, Long) -> Unit): File {
        require(compatible(entry) && feed.snapshot.plugins[entry.id] == entry)
        val folder = File(app.cacheDir, "plugin-install")
        check(folder.mkdirs() || Files.isDirectory(folder.toPath(), NOFOLLOW_LINKS))
        // 系统安装器可能异步读取。仅回收超过一天的本次功能缓存。
        val cutoff = System.currentTimeMillis() - 86_400_000L
        folder.listFiles()?.filter {
            it.name.matches(Regex("install-[0-9]+[.]apk")) && Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS) &&
                it.lastModified() < cutoff
        }?.forEach { it.delete() }
        require(entry.sizeBytes in 1..folder.usableSpace) { "设备存储空间不足。" }
        val file = File.createTempFile("install-", ".apk", folder)
        try {
            file.outputStream().use { feed.download(entry, it, progress) }
            require(file.length() == entry.sizeBytes)
            check(file.setReadOnly())
            val info = requireNotNull(app.packageManager.getPackageArchiveInfo(file.path, FLAGS))
            require(matches(info, entry) && info.longVersionCode == entry.versionCode &&
                info.versionName == entry.versionName && Sha256Utils.hashFile(file) == entry.sha256)
            installed(entry)?.let { require(matches(it, entry) && it.longVersionCode < entry.versionCode) }
            require(feed.snapshot.plugins[entry.id] == entry)
            currentCoroutineContext().ensureActive()
            return file
        } catch (failure: Throwable) {
            file.delete()
            throw failure
        }
    }

    suspend fun measureDownload(
        pluginId: String, direct: Boolean, onStage: (String) -> Unit = {}, onRoute: (String) -> Unit,
    ): Long {
        check(AppBuildInfo.debug && app.packageName == "com.promenar.infinity.debug.barelab")
        return feed.measureDownload(pluginId, direct, onStage, onRoute)
    }

    fun verifyHandoff(file: File, entry: PluginEntry) {
        require(file.parentFile == File(app.cacheDir, "plugin-install"))
        require(Files.isDirectory(requireNotNull(file.parentFile).toPath(), NOFOLLOW_LINKS))
        require(Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS))
        require(file.length() == entry.sizeBytes && Sha256Utils.hashFile(file) == entry.sha256)
        require(feed.snapshot.plugins[entry.id] == entry)
        installed(entry)?.let { require(matches(it, entry) && it.longVersionCode < entry.versionCode) }
    }

    @Synchronized fun enabledNow(): List<PluginBinding> {
        if (bindings.isEmpty()) return emptyList()
        val verified = feed.lastVerified
        val next = bindings.toMutableMap()
        val active = bindings.values.filter { it.enabled }.mapNotNull { binding ->
            val entry = binding.entry
            val info = installed(entry)
            val valid = info?.let {
                binding.active(verified[entry.id], it.longVersionCode, it.firstInstallTime, it.lastUpdateTime)
            }
            if (valid == null) next[entry.id] = binding.copy(enabled = false)
            binding.takeIf { valid != null && info?.applicationInfo?.enabled == true }
        }
        persist(next)
        return active
    }

    companion object {
        @Suppress("DEPRECATION")
        private const val FLAGS = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_PERMISSIONS
        @Volatile private var instance: PluginStore? = null
        @Volatile private var unavailable = false

        @Synchronized fun get(context: Context): PluginStore? {
            if (unavailable || AppBuildInfo.distribution != "sideload") return null
            instance?.let { return it }
            val app = context.applicationContext
            val files = app.assets.list("plugins").orEmpty()
            if (files.isEmpty()) {
                unavailable = true
                return null
            }
            val cert = app.assets.open("plugins/feed.der").use { it.readBytes() }
            val sha = app.assets.open("plugins/apk.sha256").bufferedReader().use { it.readText().trim() }
            require(Regex("[a-f0-9]{64}").matches(sha))
            return PluginStore(app, PluginFeed(sha, cert)).also { instance = it }
        }

        fun enabled(context: Context): List<PluginEntry> = get(context)?.enabledNow().orEmpty().map { it.entry }
    }
}
