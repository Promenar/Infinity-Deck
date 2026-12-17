package com.promenar.infinity.ui.chat

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.promenar.infinity.data.artifact.*
import com.promenar.infinity.ui.canvas.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ArtifactExport(
    val name: String, val mime: String, val id: String, val version: Int, val isPage: Boolean,
)

internal val LocalExportSnapshot = staticCompositionLocalOf<((ArtifactExport) -> Unit)?> { null }

@Composable
private fun VersionActions(
    selected: Int,
    choices: List<Int>,
    select: (Int) -> Unit,
    save: (() -> Unit)?,
    reveal: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val index = choices.indexOf(selected)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (reveal != null) TaskIconButton(Icons.Rounded.FolderOpen, inspectorWords("定位文件", "Show file"), reveal, "output_reveal")
        if (save != null) TaskIconButton(Icons.Rounded.FileDownload, inspectorWords("保存此版本", "Save this version"), save, "output_save")
        Spacer(Modifier.weight(1f))
        if (choices.size > 1 || (index < 0 && choices.isNotEmpty())) {
            InfinityIconButton(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = inspectorWords("上一版", "Previous version"),
                enabled = index > 0, onClick = { choices.getOrNull(index - 1)?.let(select) },
                modifier = Modifier.size(48.dp).testTag("output_previous"),
            )
            Box {
                InfinityButton(
                    text = "V$selected", icon = Icons.Rounded.KeyboardArrowDown,
                    variant = InfinityButtonVariant.Subtle, size = InfinityButtonSize.Compact,
                    onClick = { menu = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("output_versions"),
                )
                InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    choices.asReversed().forEach { version ->
                        InfinityMenuItem(
                            text = { Text("V$version") },
                            trailingIcon = if (selected == version) ({ Icon(Icons.Rounded.Check, null) }) else null,
                            onClick = { menu = false; select(version) },
                            modifier = Modifier.testTag("output_version_$version"),
                        )
                    }
                }
            }
            InfinityIconButton(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = inspectorWords("下一版", "Next version"),
                enabled = index < choices.lastIndex, onClick = { choices.getOrNull(index + 1)?.let(select) },
                modifier = Modifier.size(48.dp).testTag("output_next"),
            )
        } else Text("V$selected", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun TouchPageCard(access: CanvasSessionAccess, page: CanvasInvocation) {
    val meta = access.canvases.find { it.id == page.id }
    val choices = availableVersions(meta?.currentVersion, meta?.versions.orEmpty())
    var selected by rememberSaveable(access.sessionId, page.id, page.version) { mutableIntStateOf(page.version) }
    val export = LocalExportSnapshot.current
    val reveal = meta?.let { canvasRevealPath(it, access.primaryWorkspaceId) }
    val animate = rememberAnimationsEnabled()
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
        Crossfade(selected, animationSpec = if (animate) tween(165) else snap(), label = "touch_page_version") { version ->
            if (version in choices || !access.loaded) {
                CanvasReferenceCard(access, page.copy(version = version), inline = false, versioned = false)
            } else {
                Text(inspectorWords("V$version 已失效", "V$version unavailable"),
                    Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        VersionActions(selected, choices, { selected = it }, save = if (selected in choices && export != null) ({
            export(ArtifactExport(pageExportName(page.title, selected), "text/html", page.id, selected, true))
        }) else null, reveal = reveal?.let { { access.revealInWorkspace(it) } })
    }
}

private data class TouchFilePreview(val snapshot: ArtifactFileSnapshot, val kind: FileArtifactPreview, val text: String?)

@Composable
internal fun TouchFileCard(repo: SessionArtifactRepository, access: CanvasSessionAccess, item: ArtifactInvocation) {
    val id = item.id
    val session = access.sessionId
    val latest = access.artifacts.firstOrNull { it.id == id }?.currentVersion
    var selected by rememberSaveable(session, id, item.version) { mutableIntStateOf(item.version) }
    var retained by remember(session, id, latest) { mutableStateOf<List<Int>?>(null) }
    val export = LocalExportSnapshot.current
    LaunchedEffect(session, id, latest) {
        retained = withContext(Dispatchers.IO) {
            retainedFileVersions(latest ?: 1) { n ->
                try { repo.readFile(session, id, n)?.version == n }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { false }
            }
        }
    }
    val choices = availableVersions(latest, retained.orEmpty())
    val expired = retained != null && selected !in choices
    val preview by produceState<TouchFilePreview?>(null, session, id, selected, latest, expired) {
        val version = selected
        value = null
        if (expired) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                val data = repo.readFile(session, id, version)?.takeIf { it.version == version } ?: return@withContext null
                val type = fileArtifactPreview(data.summary.kind, data.summary.fileName ?: data.file.name, data.file.length())
                val text = if (type == FileArtifactPreview.MARKDOWN || type == FileArtifactPreview.TEXT) {
                    data.file.bufferedReader().use { input ->
                        val buffer = CharArray(768)
                        String(buffer, 0, input.read(buffer).coerceAtLeast(0)).trim()
                    }
                } else null
                TouchFilePreview(data, type, text)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
        }
    }
    val current = preview?.takeIf { !expired && it.snapshot.version == selected && it.snapshot.summary.id == id }
    val data = current?.snapshot
    val summary = data?.summary
    val reveal = summary?.sourcePath?.takeIf { it.isNotBlank() }
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
        Surface(
            shape = InfinityShapeTokens.Large, color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag(UiTags.artifactItem(id)),
        ) {
            Column(Modifier.clickable(enabled = data != null, role = Role.Button) { access.openFile(id, selected) }) {
                val animate = rememberAnimationsEnabled()
                if (item.kind == ArtifactKind.IMAGE || item.kind == ArtifactKind.DOCUMENT) {
                    Crossfade(current, animationSpec = if (animate) tween(150) else snap(), label = "touch_file_preview") { shown ->
                        Box(Modifier.fillMaxWidth().height(if (item.kind == ArtifactKind.IMAGE) 170.dp else 110.dp),
                            contentAlignment = Alignment.Center) {
                            when {
                                shown?.kind == FileArtifactPreview.IMAGE ->
                                    AsyncImage(model = shown.snapshot.file, contentDescription = item.title,
                                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                !shown?.text.isNullOrBlank() -> Text(shown?.text.orEmpty(), Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                else -> ArtifactKindIcon(item.kind)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArtifactKindIcon(item.kind, 28.dp)
                    Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (expired) Text(inspectorWords("已失效", "Unavailable"), style = MaterialTheme.typography.bodySmall)
                    else if (data != null) Icon(Icons.Rounded.ChevronRight, inspectorWords("打开此版本", "Open this version"))
                }
            }
        }
        VersionActions(
            selected, choices, { selected = it },
            save = if (data != null && export != null) ({
                val fileName = data.summary.fileName?.substringAfterLast('/') ?: item.title
                export(ArtifactExport("V${data.version}-$fileName", data.summary.mimeType ?: "application/octet-stream",
                    id, data.version, false))
            }) else null,
            reveal = reveal?.let { path -> { access.revealInWorkspace(path) } },
        )
    }
}
