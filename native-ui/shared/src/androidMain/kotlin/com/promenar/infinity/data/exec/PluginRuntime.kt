package com.promenar.infinity.data.exec

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.data.plugins.PluginStore
import com.promenar.infinity.domain.capability.PluginEntry
import com.promenar.infinity.domain.capability.PluginPayload
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File
import java.util.logging.Logger

/** 同步本地校验，调用方在 IO 线程执行。目录信任根与启用状态由 PluginStore 管理。 */
object PluginRuntime {
    private val logger = Logger.getLogger(PluginRuntime::class.java.name)

    /** 启用前与执行前使用相同校验，不运行插件代码。 */
    fun validate(context: Context, entry: PluginEntry) {
        prepare(context, entry).close()
    }

    internal fun open(context: Context): List<PluginPayload> {
        val store = PluginStore.get(context) ?: return emptyList()
        val entries = try {
            store.enabledNow()
        } catch (error: Exception) {
            logger.warning("无法读取已启用插件（${error.javaClass.simpleName}）")
            return emptyList()
        }
        if (entries.isEmpty()) return emptyList()
        val prepared = entries.sortedBy { it.entry.id }.mapNotNull { binding ->
            val entry = binding.entry
            try {
                binding to prepare(context, entry)
            } catch (error: Exception) {
                // 单个插件被卸载、更新或校验不通过时，不阻断其余插件与内置工具。
                logger.warning("跳过不可用的插件 ${entry.id}（${error.javaClass.simpleName}）")
                null
            }
        }
        // 一个插件准备期间，用户可能关闭另一个插件或系统已换包。
        val current = try { store.enabledNow().toSet() } catch (_: Exception) { emptySet() }
        return prepared.mapNotNull { (binding, payload) ->
            if (binding in current) payload else {
                payload.close()
                null
            }
        }
    }

    internal fun prepare(context: Context, entry: PluginEntry): PluginPayload {
        require(BuildConfig.DISTRIBUTION == "sideload")
        val before = installed(context, entry)
        val host = File(context.applicationInfo.nativeLibraryDir)
        val modules = requireNotNull(host.list()).filter { it.startsWith("libpyext_") && it.endsWith(".so") }
            .mapTo(mutableSetOf()) { it.removePrefix("libpyext_").removeSuffix(".so") }
        val result = PluginPayload.prepare(entry, File(before.apk), before.libraries?.let(::File), context.cacheDir, modules, verified, before.updated)
        try {
            // 核验载荷期间 Android 可能已卸载或替换安装目录。
            check(installed(context, entry) == before)
            return result
        } catch (failure: Throwable) {
            result.close()
            throw failure
        }
    }

    // 只为包管理器的只读安装文件复用摘要。可写路径、符号链接和无法取证的安装照常全量核验。
    private val verified = com.promenar.infinity.domain.capability.InstalledPayloadMemo { apk, dir ->
        val files = listOf(apk) + (dir?.let { it.listFiles()?.sortedBy(File::getName) ?: return@InstalledPayloadMemo null } ?: emptyList())
        buildString {
            for (file in files) {
                if (!file.path.startsWith("/data/app/") || file.canonicalFile != file ||
                    file.canWrite() || file.parentFile?.canWrite() != false || !file.isFile
                ) return@InstalledPayloadMemo null
                val s = android.system.Os.lstat(file.path)
                append(listOf(file.path, s.st_dev, s.st_ino, s.st_size, s.st_mode, s.st_mtime, s.st_ctime).joinToString("\u0000"))
                append('\u0000')
            }
        }
    }

    private data class Installation(val apk: String, val libraries: String?, val updated: Long)

    @Suppress("DEPRECATION")
    private fun installed(context: Context, entry: PluginEntry): Installation {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_PERMISSIONS
        val info = context.packageManager.getPackageInfo(entry.packageName, flags)
        val app = requireNotNull(info.applicationInfo)
        require(info.packageName == entry.packageName && app.packageName == entry.packageName)
        require(info.longVersionCode == entry.versionCode && info.versionName == entry.versionName)
        require(app.enabled && app.minSdkVersion == entry.minSdk && Build.VERSION.SDK_INT >= entry.minSdk)
        require(entry.abis.isEmpty() || entry.abis.any { it in Build.SUPPORTED_ABIS })
        require(app.splitSourceDirs.isNullOrEmpty() && info.splitNames.isNullOrEmpty())
        require(app.flags and ApplicationInfo.FLAG_HAS_CODE == 0)
        require(info.requestedPermissions.isNullOrEmpty() && info.permissions.isNullOrEmpty())
        val signer = requireNotNull(info.signingInfo?.apkContentsSigners?.singleOrNull())
        require(Sha256Utils.hash(signer.toByteArray()) == entry.certSha256)
        return Installation(app.sourceDir, app.nativeLibraryDir, info.lastUpdateTime)
    }
}
