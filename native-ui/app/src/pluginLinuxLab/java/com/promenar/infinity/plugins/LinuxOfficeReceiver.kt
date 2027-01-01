package com.promenar.infinity.plugins

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.linux.LinuxInstallOptions
import com.promenar.infinity.domain.linux.LinuxLaunchSpec
import com.promenar.infinity.domain.linux.LinuxOptionalPackage
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/** 仅用于独立 Linux 对照身份。只运行包内固定样本。 */
class LinuxOfficeReceiver : BroadcastReceiver() {
    private companion object {
        val busy = AtomicBoolean()
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? InfinityApplication ?: return
        if (app.packageName != "com.promenar.infinity.debug.linuxlab" ||
            intent.action !in setOf("lab.PREPARE", "lab.OFFICE") || !busy.compareAndSet(false, true)) return
        val reply = goAsync()
        thread {
            try {
                val runtime = app.linux.runtime
                if (intent.action == "lab.PREPARE") {
                    runtime.startInstall(LinuxInstallOptions(optionalPackages = setOf(LinuxOptionalPackage.PYTHON3)))
                }
                val state = runtime.state.value
                if (intent.action != "lab.OFFICE" || state !is LinuxRuntimeState.Ready) {
                    reply.resultData = state.javaClass.simpleName
                    return@thread
                }
                val work = Files.createTempDirectory(app.cacheDir.toPath(), "office-").toFile()
                try {
                    for (name in listOf("infinity/sheet.whl", "infinity/xml.whl", "plugin_probe.py")) {
                        app.assets.open(name).use { work.resolve(name.substringAfterLast('/')).writeBytes(it.readBytes()) }
                    }
                    val setup = LinuxLaunchSpec(
                        listOf("/bin/sh", "-c", "exec python3 -B plugin_probe.py"), workspace = work,
                        environment = mapOf("PYTHONPATH" to "/workspace/sheet.whl:/workspace/xml.whl", "PYTHONNOUSERSITE" to "1"),
                    )
                    val launch = runBlocking { runtime.prepareLaunch(setup) }
                    val start = System.nanoTime()
                    val process = ProcessBuilder(launch.command).directory(launch.hostWorkingDirectory)
                        .redirectError(File("/dev/null")).apply {
                            environment().clear()
                            environment().putAll(launch.environment)
                        }.start()
                    if (!process.waitFor(7, TimeUnit.SECONDS)) {
                        process.destroyForcibly()
                        error("超时")
                    }
                    val ms = (System.nanoTime() - start) / 1000000
                    check(process.exitValue() == 0)
                    val value = JSONObject(process.inputStream.bufferedReader().use { it.readText() })
                    check(value.getInt("office") == 5)
                    reply.resultData = "office5_ms_$ms"
                    reply.resultCode = 1
                } finally {
                    Files.walk(work.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
                }
            } catch (e: Exception) {
                reply.resultData = "failed_" + e.javaClass.simpleName
            } finally {
                busy.set(false)
                reply.finish()
            }
        }
    }
}
