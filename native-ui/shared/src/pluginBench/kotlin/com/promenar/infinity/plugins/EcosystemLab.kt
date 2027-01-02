package com.promenar.infinity.plugins

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.domain.model.SessionRunMode
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import org.json.JSONArray
import org.json.JSONObject

/** 只向回环传送有限枚举和样本统计，服务端不能指定脚本、路径或任意命令。 */
internal object EcosystemLab {
    val cases = setOf("lab.FIXED", "lab.REUSE", "lab.AGENT", "lab.RETEST")
    private val actions = listOf("probe", "pip_a", "npm_a", "pip_b", "npm_b", "py_a", "js_a",
        "py_b", "js_b", "markdown", "csv_parse", "wheel", "addon", "portable", "ccrun", "direct")

    private fun select(context: Context, history: JSONArray): List<String> {
        val key = context.filesDir.resolve("eco-key").readText().trim()
        require(key.matches(Regex("[a-f0-9]{64}")))
        return Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", 19373), 3000)
            socket.soTimeout = 90000
            val input = JSONObject().put("key", key).put("history", history)
            socket.getOutputStream().write((input.toString() + "\n").toByteArray())
            val line = socket.getInputStream().bufferedReader().use { reader ->
                buildString {
                    while (length <= 512) {
                        val c = reader.read()
                        if (c == -1) break
                        append(c.toChar())
                    }
                }
            }
            require(line.length <= 512)
            val batch = JSONArray(line)
            require(batch.length() <= actions.size)
            List(batch.length()) { batch.getString(it).also { op -> require(op in actions) } }.distinct()
        }
    }

    suspend fun run(context: Context, service: BuiltinExecService, mode: SessionRunMode,
                    id: String, root: File, which: String, result: JSONObject) {
        context.assets.open("ecosystem.py").use { source ->
            root.resolve("ecosystem.py").outputStream().use { source.copyTo(it) }
        }
        val history = JSONArray()
        result.put("history", history)
        val agent = which == "lab.AGENT"
        val checks = listOf("py_a", "js_a", "py_b", "js_b")
        val required = if (agent || which == "lab.FIXED")
            actions.filterNot { it == if (mode == SessionRunMode.LINUX) "ccrun" else "direct" }
        else checks
        val missing = required.toMutableSet()
        val failed = mutableSetOf<String>()
        result.put("missing", JSONArray(required))
        result.put("end", "interrupted")
        val start = System.nanoTime()
        for (step in 1..8) {
            val batch = when {
                agent -> select(context, history)
                else -> required
            }
            if (batch.isEmpty()) {
                result.put("end", "model")
                break
            }
            check(history.length() + batch.size <= 32)
            val report = root.resolve("report.json")
            if (report.exists()) check(report.delete())
            val command = "python3 -B ecosystem.py " + batch.joinToString(" ")
            val run = service.runShell(id, id, command, null, 240, expectedMode = mode)
            result.put("exit", run.exitCode)
            if (!report.isFile || run.exitCode != 0) break
            val items = JSONArray(report.readText())
            check(items.length() == batch.size)
            for (i in batch.indices) {
                val item = items.getJSONObject(i)
                check(item.getString("action") == batch[i])
                history.put(item.put("turn", step))
                missing.remove(batch[i])
                if (item.getBoolean("ok")) failed.remove(batch[i]) else failed.add(batch[i])
            }
            result.put("missing", JSONArray(missing.toList()))
            result.put("failed", JSONArray(failed.toList()))
            if (!agent) {
                result.put("end", "fixed")
                break
            }
            if (step == 8) result.put("end", "limit")
        }
        result.put("durationMs", (System.nanoTime() - start) / 1000000)
    }

    fun icons(context: Context, result: JSONObject) {
        val names = listOf(context.packageName) + listOf("network", "office", "science", "developer")
            .map { "com.promenar.infinity.plugin.$it" }
        val out = Bitmap.createBitmap(1200, 480, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.rgb(18, 26, 37))
        names.forEachIndexed { i, name ->
            val icon = context.packageManager.getApplicationIcon(name) as AdaptiveIconDrawable
            val x = i * 240 + 24
            icon.setBounds(x, 24, x + 192, 216)
            icon.draw(canvas)
            if (Build.VERSION.SDK_INT >= 33) {
                val mono = icon.monochrome
                if (mono != null) {
                    val themed = AdaptiveIconDrawable(android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.rgb(174, 210, 245)), mono.mutate().apply {
                        setTint(android.graphics.Color.rgb(12, 42, 69))
                    })
                    themed.setBounds(x, 264, x + 192, 456)
                    themed.draw(canvas)
                    result.put(name, true)
                }
            }
        }
        context.filesDir.resolve("icons.png").outputStream().use {
            check(out.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
