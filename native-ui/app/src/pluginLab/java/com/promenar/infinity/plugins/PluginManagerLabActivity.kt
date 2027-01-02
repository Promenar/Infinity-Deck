package com.promenar.infinity.plugins

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.promenar.infinity.data.exec.AndroidProcessGroupSignaller
import com.promenar.infinity.data.exec.BuiltinCommandRunner
import com.promenar.infinity.data.exec.BuiltinExecEnvironment
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.repository.WorkspaceCommandHost
import com.promenar.infinity.data.repository.WorkspaceCommandOutcome
import com.promenar.infinity.ui.settings.PluginManagerScreen
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.util.LocaleHelper
import java.io.File
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/** 仅限独立调试包，直接打开正式页面，安装和授权均由用户操作。 */
class PluginManagerLabActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, LocaleHelper.getSavedLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { InfinityTheme {
            if (intent.action == "lab.ROWS") PluginListLab { finish() }
            else PluginManagerScreen { finish() }
        } }
    }
}

/** 从普通执行入口复测，固定工作负载，不接收命令、路径或会话参数。 */
class PluginExecutionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (context.packageName != "com.promenar.infinity.debug.barelab" ||
            intent.action != "com.promenar.infinity.pluginlab.EXECUTE") return
        val reply = goAsync()
        thread(name = "plugin-execution-check") {
            try {
                val app = context.applicationContext
                val host = object : WorkspaceCommandHost {
                    override suspend fun <T> runCommandInWorkspace(
                        workspaceRootUuid: String, sessionId: String?, block: suspend (File) -> T,
                    ): WorkspaceCommandOutcome<T> {
                        val dir = Files.createTempDirectory(app.cacheDir.toPath(), "exec-probe-").toFile()
                        return try { WorkspaceCommandOutcome(block(dir), changes = null) }
                        finally { dir.deleteRecursively() }
                    }
                }
                val service = BuiltinExecService(
                    host,
                    BuiltinCommandRunner(listOf("/system/bin/setsid"), "/system/bin/sh",
                        AndroidProcessGroupSignaller, { app.cacheDir }),
                    BuiltinExecEnvironment.create(app, pipEnabled = true),
                )
                runBlocking {
                    val python = service.runPython("probe", null, """
                        import openpyxl, infinity_stats
                        book = openpyxl.Workbook()
                        for n in range(100): book.active.append([n+1])
                        book.save("data.xlsx")
                        rows = openpyxl.load_workbook("data.xlsx").active.values
                        assert infinity_stats.summarize([row[0] for row in rows])["mean"] == 50.5
                        print("verified")
                    """.trimIndent(), null, 8)
                    val shell = service.runShell("probe", null, "decksum", null, 5)
                    val py = python.succeeded && python.stdout.trim() == "verified"
                    val cli = shell.succeeded && shell.stdout.trim() == "2147516416"
                    reply.resultData = "python=$py,shell=$cli"
                    reply.resultCode = if (py && cli) 1 else 0
                }
            } catch (e: Exception) {
                reply.resultData = e.javaClass.simpleName
                reply.resultCode = -1
            } finally {
                reply.finish()
            }
        }
    }
}
