package com.promenar.infinity.plugins

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.ui.settings.PluginAction
import com.promenar.infinity.ui.settings.PluginManagerContent
import com.promenar.infinity.ui.settings.PluginManagerModel
import org.json.JSONObject
import org.json.JSONTokener

/** 实验宿主的技能读入检查。无信任、无启用、无脚本执行，不回传正文或异常详情。 */
internal suspend fun inspectCatalog(app: InfinityApplication, result: JSONObject) {
    val root = app.filesDir.canonicalFile.resolve("catalog-input")
    check(!java.nio.file.Files.isSymbolicLink(root.toPath()))
    val dirs = requireNotNull(root.listFiles()).sortedBy { it.name }
    for (dir in dirs) {
        if (!dir.name.matches(Regex("s[0-9]+"))) continue
        if (!dir.isDirectory || java.nio.file.Files.isSymbolicLink(dir.toPath()) || dir.canonicalFile.parentFile != root) {
            result.put(dir.name, "invalid_directory")
            continue
        }
        val status = try {
            val graph = dir.resolve("graph.json")
            val document = dir.resolve("procedure.md")
            when {
                graph.isFile -> {
                    val obj = JSONTokener(graph.readText()).nextValue()
                    if (obj is JSONObject && obj.length() > 0) "json" else "unexpected"
                }
                document.isFile -> if (document.readText().isNotBlank()) "text" else "empty"
                else -> {
                    val project = SkillWorkspace("lab-" + dir.name, dir)
                    val skill = app.skillCatalog.scan(project).project.singleOrNull()
                    when {
                        skill == null -> "undiscovered"
                        skill.metadata == null -> when {
                            skill.brokenReason?.contains("目录名不一致") == true -> "name_mismatch"
                            skill.brokenReason?.contains("frontmatter") == true -> "frontmatter"
                            skill.brokenReason?.contains("description") == true -> "description"
                            skill.brokenReason?.contains("name") == true -> "name"
                            else -> "broken"
                        }
                        app.skillCatalog.readDocument(skill) == null -> "unreadable"
                        else -> "parsed"
                    }
                }
            }
        } catch (error: Exception) {
            error.javaClass.simpleName
        }
        result.put(dir.name, status)
    }
}

/** 为已有全量安装的测试设备提供可撤销的列表验证。仅模拟安装状态，下载使用真实目录、正式模型及网络。 */
@Composable
fun PluginListLab(onBack: () -> Unit) {
    val model = viewModel<PluginManagerModel>()
    val state by model.state.collectAsState()
    LaunchedEffect(model) {
        model.resume()
    }
    LaunchedEffect(state.items, state.busy) {
        if (!state.busy && state.items.any { it.installedVersion != null && !it.update }) {
            model.state.value = state.copy(items = state.items.mapIndexed { index, item ->
                item.copy(installedVersion = if (index == 2) "0.0" else null, enabled = false, update = index == 2)
            })
        }
    }
    Column(Modifier.fillMaxSize()) {
        Surface {
            Text(
                "仅模拟未安装与更新状态 · 不提交安装",
                modifier = Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        PluginManagerContent(state, onBack) { action, item ->
            if (action in setOf(PluginAction.Refresh, PluginAction.Install, PluginAction.Cancel)) {
                model.run(action, item?.entry)
            }
        }
    }
}
