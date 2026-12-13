package com.promenar.infinity.ui.chat.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.ParsedSkillDocument
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillSnapshot
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.platform.LegacyApplication
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal data class DesktopSlashCommandDeps(
    val catalog: SkillCatalog,
    val resolveWorkspace: suspend (String) -> SessionWorkspace,
)

internal val LocalDesktopSlashCommandDeps = staticCompositionLocalOf<DesktopSlashCommandDeps?> { null }

private object EmptyDesktopSkillCatalog : SkillCatalog {
    override val userRoot: File = File(System.getProperty("java.io.tmpdir"), "infinity-empty-skills")
    override val revision: StateFlow<Long> = MutableStateFlow(0L)
    override suspend fun scan(workspace: SkillWorkspace?): SkillSnapshot = SkillSnapshot(workspace, emptyList())
    override suspend fun readDocument(skill: DiscoveredSkill): ParsedSkillDocument? = null
    override suspend fun readFile(skill: DiscoveredSkill, path: String): String = ""
    override suspend fun setEnabled(skill: DiscoveredSkill, enabled: Boolean) = Unit
    override suspend fun trust(skill: DiscoveredSkill) = Unit
    override suspend fun acknowledgeModified(skill: DiscoveredSkill) = Unit
    override suspend fun delete(skill: DiscoveredSkill) = Unit
}

internal actual fun platformSlashCommandViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过 LocalDesktopSlashCommandDeps 注入 SlashCommandViewModel 依赖")

@Composable
internal actual fun rememberSlashCommandViewModel(): SlashCommandViewModel {
    val deps = LocalDesktopSlashCommandDeps.current
    return viewModel(
        key = "desktop_slash_command_vm",
        factory = remember(deps) {
            viewModelFactory {
                initializer {
                    SlashCommandViewModel(
                        catalog = deps?.catalog ?: EmptyDesktopSkillCatalog,
                        resolveWorkspace = deps?.resolveWorkspace ?: { SessionWorkspace.Private },
                    )
                }
            }
        },
    )
}
