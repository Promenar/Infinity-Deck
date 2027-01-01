package com.promenar.infinity.plugins

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.util.AtomicFile
import com.promenar.infinity.data.exec.PackagedPython
import com.promenar.infinity.domain.capability.PluginDirectory
import com.promenar.infinity.domain.capability.PluginEntry
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile
import kotlin.concurrent.thread
import org.json.JSONObject

/** 独立侧载实验包专用。只接受固定动作，不接受外部目录、命令、脚本或包名。 */
class PluginLabReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (context.packageName != "com.promenar.infinity.debug.barelab" ||
            intent.action !in setOf(TEST, HOLD) || !busy.compareAndSet(false, true)) {
            resultCode = 2
            return
        }
        val pending = goAsync()
        thread(name = "plugin-lab") {
            try {
                pending.resultData = Experiment(context.applicationContext).run(intent.action == HOLD).toString()
                pending.resultCode = 1
            } catch (e: Exception) {
                pending.resultData = "failed_" + e.javaClass.simpleName
                pending.resultCode = 0
            } finally {
                busy.set(false)
                pending.finish()
            }
        }
    }

    private companion object {
        const val TEST = "com.promenar.infinity.pluginlab.TEST"
        const val HOLD = "com.promenar.infinity.pluginlab.HOLD"
        val busy = AtomicBoolean()
    }
}

private fun ByteArray.digest() = MessageDigest.getInstance("SHA-256").digest(this)
    .joinToString("") { "%02x".format(it) }

private class Experiment(private val app: Context) {
    private val certificate = app.assets.open("lab-cert.txt").bufferedReader().use { it.readText().trim() }
    private val pm = app.packageManager
    private val result = JSONObject()
    private val bundled = "sheet.whl" in app.assets.list("infinity").orEmpty()
    private val prefix = "com.promenar.infinity.pluginlab."

    @Suppress("DEPRECATION")
    private fun installed(id: String): PackageInfo? = try {
        pm.getPackageInfo(prefix + id, PackageManager.GET_SIGNING_CERTIFICATES)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun trusted(info: PackageInfo): Boolean {
        val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: return false
        return signer.toByteArray().digest() == certificate && info.applicationInfo?.splitSourceDirs.isNullOrEmpty()
    }

    private fun refresh(versions: Map<String, Long>): Map<String, PluginEntry> {
        val directory = PluginDirectory(certificate, lab = true)
        val history = AtomicFile(app.filesDir.resolve("last-directory-$certificate.json"))
        if (history.baseFile.isFile) directory.restoreHistory(history.readFully().decodeToString(), versions)
        val file = app.filesDir.resolve("index.json")
        if (!file.isFile) return directory.snapshot.plugins
        val snapshot = try {
            require(file.length() in 1..262144)
            directory.refresh(file.readText(), versions)
        } catch (_: IllegalArgumentException) {
            result.put("rejected", 1)
            return directory.snapshot.plugins
        }
        result.put("available", snapshot.available.sorted().joinToString(","))
        result.put("updates", snapshot.updates.sorted().joinToString(","))
        result.put("added", snapshot.added.sorted().joinToString(","))
        val out = history.startWrite()
        try {
            out.write(directory.exportHistory().encodeToByteArray())
            history.finishWrite(out)
        } catch (e: Exception) {
            history.failWrite(out)
            throw e
        }
        return snapshot.plugins
    }

    // 插件 ID 从受控目录获取。新增插件只需遵循现有的文件契约。
    private fun stage(id: String, info: PackageInfo, work: File) {
        val source = checkNotNull(info.applicationInfo)
        val libs = File(source.nativeLibraryDir)
        ZipFile(source.sourceDir).use { zip ->
            fun read(path: String): ByteArray {
                val entry = checkNotNull(zip.getEntry(path))
                require(entry.size in 1..1048576)
                return zip.getInputStream(entry).use { it.readBytes() }
            }
            val manifest = JSONObject(read("assets/infinity/plugin.json").decodeToString())
            require(manifest.getString("id") == id &&
                manifest.getInt("minHostProtocol") <= 1 && manifest.getInt("maxHostProtocol") >= 1)
            val hashes = JSONObject(read("assets/infinity/payload.json").decodeToString())
            require(hashes.length() in 1..16)
            for (path in hashes.keys()) {
                val match = Regex("lib/arm64-v8a/libpyext_([a-z][a-z0-9_]{0,60})[.]so").matchEntire(path)
                val name = path.substringAfterLast('/')
                if (Regex("assets/infinity/[a-z][a-z0-9_]{0,60}[.]whl").matches(path)) {
                    val data = read(path)
                    check(data.digest() == hashes.getString(path))
                    Files.write(work.resolve(name).toPath(), data, java.nio.file.StandardOpenOption.CREATE_NEW)
                } else {
                    require(match != null || Regex("lib/arm64-v8a/libdeck[a-z0-9_]{1,60}[.]so").matches(path))
                    val file = libs.resolve(name)
                    check(file.length() in 1..1048576)
                    check(file.readBytes().digest() == hashes.getString(path))
                    val link = if (match == null) name else match.groupValues[1] + ".so"
                    Files.createSymbolicLink(work.resolve(link).toPath(), file.toPath())
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun discover(): Map<String, PackageInfo> {
        val found = mutableMapOf<String, PackageInfo>()
        for (entry in pm.queryIntentActivities(Intent(prefix + "DISCOVER"), 0)) {
            val name = entry.activityInfo.packageName
            if (!name.startsWith(prefix)) continue
            val id = name.removePrefix(prefix)
            val info = installed(id) ?: continue
            if (trusted(info)) found[id] = info else result.put("untrusted", 1)
        }
        return found
    }

    private fun identity(entries: Map<String, PackageInfo>) = entries.mapValues { (_, info) ->
        Triple(info.longVersionCode, info.lastUpdateTime, info.applicationInfo?.sourceDir)
    }

    fun run(hold: Boolean): JSONObject {
        val work = Files.createTempDirectory(app.cacheDir.toPath(), "probe-").toFile()
        try {
            ZipFile(app.applicationInfo.sourceDir).use { z ->
                check(z.entries().asSequence().none { "proot" in it.name || "alpine-minirootfs" in it.name })
            }
            var original = emptyMap<String, Triple<Long, Long, String?>>()
            val versions = mutableMapOf<String, Long>()
            result.put("full", if (bundled) 1 else 0)
            if (bundled) {
                for (name in listOf("sheet.whl", "xml.whl")) {
                    app.assets.open("infinity/$name").use { work.resolve(name).writeBytes(it.readBytes()) }
                }
                val libs = File(app.applicationInfo.nativeLibraryDir)
                for ((link, target) in mapOf("infinity_stats.so" to "libpyext_infinity_stats.so", "libdecksum.so" to "libdecksum.so")) {
                    Files.createSymbolicLink(work.resolve(link).toPath(), libs.resolve(target).toPath())
                }
                versions.putAll(mapOf("office" to 2L, "runtime" to 1L))
                refresh(versions)
            } else {
                val found = discover()
                original = identity(found)
                versions.putAll(found.mapValues { it.value.longVersionCode })
                result.put("discovered", found.size)
                val allowed = refresh(versions)
                for ((id, info) in found) {
                    val entry = allowed[id] ?: continue
                    if (entry.versionCode == info.longVersionCode) {
                        val apk = File(checkNotNull(info.applicationInfo).sourceDir)
                        check(apk.length() == entry.sizeBytes && apk.length() in 1..4194304)
                        check(apk.readBytes().digest() == entry.sha256)
                    }
                    stage(id, info, work)
                }
            }
            val py = PackagedPython.from(app)
            val args = mutableListOf(py.launcher.path, "-B", "probe.py")
            app.assets.open("plugin_probe.py").use { work.resolve("probe.py").writeBytes(it.readBytes()) }
            val start = System.nanoTime()
            val process = ProcessBuilder(args).directory(work).redirectError(File("/dev/null")).apply {
                environment().clear()
                environment().putAll(py.environment())
                environment().putAll(mapOf("HOME" to work.path, "TMPDIR" to work.path, "PATH" to "/system/bin"))
                val libs = work.listFiles().orEmpty().filter { it.extension == "whl" }.sorted()
                environment()["PYTHONPATH"] = (listOfNotNull(environment()["PYTHONPATH"]) +
                    libs.map { it.path }).joinToString(":")
                if (hold) environment()["LAB_HOLD"] = "1"
            }.start()
            if (!process.waitFor(7, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return result.put("timeout", 1)
            }
            result.put("ms", (System.nanoTime() - start) / 1000000)
            result.put("exit", process.exitValue())
            if (process.exitValue() == 0) {
                val body = JSONObject(process.inputStream.bufferedReader().use { it.readText() })
                for (name in listOf("office", "runtime", "combined", "native")) result.put(name, body.getInt(name))
            }
            if (!bundled && identity(discover()) != original) result.put("changed", 1)
            return result
        } finally {
            Files.walk(work.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
        }
    }
}
