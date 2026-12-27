package com.promenar.infinity.ui.media

import coil3.ImageLoader
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.Options
import com.promenar.infinity.domain.media.WorkspaceMediaResolver

actual class WorkspaceMediaFetcher actual constructor(
    private val model: WorkspaceMediaModel,
    private val resolver: WorkspaceMediaResolver,
    private val openContentVideoSource: (String) -> ImageSource?,
) : Fetcher {
    actual override suspend fun fetch(): FetchResult =
        fetchWorkspaceMedia(normalizeDesktopWorkspaceMediaModel(model), resolver, openContentVideoSource)

    actual class Factory actual constructor(
        private val resolver: () -> WorkspaceMediaResolver,
    ) : Fetcher.Factory<WorkspaceMediaModel> {
        actual override fun create(data: WorkspaceMediaModel, options: Options, imageLoader: ImageLoader): Fetcher =
            WorkspaceMediaFetcher(
                model = data,
                resolver = LabWorkspaceMediaResolvers.forSession(data.sessionId) ?: resolver(),
            )
    }
}

private val desktopMediaSchemePattern = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

/**
 * 归一化桌面端工作区媒体相对路径：
 * - 将 `media/foo.png`、`./media/foo.png` 统一规整为 `/media/foo.png`，保持与 `/media/foo.png` 行为一致；
 * - 含协议头、反斜杠、空字节或 `.`/`..` 越界段的路径保持原样交由解析器拒绝，不放宽任何路径边界。
 */
internal fun normalizeDesktopWorkspaceMediaPath(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || '\u0000' in trimmed || '\\' in trimmed || desktopMediaSchemePattern.containsMatchIn(trimmed)) {
        return raw
    }
    var stripped = trimmed
    while (stripped.startsWith("./")) {
        stripped = stripped.removePrefix("./")
    }
    if (stripped.isEmpty()) return raw
    val segments = stripped.split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty() || segments.any { it == "." || it == ".." }) {
        return raw
    }
    return if (stripped.startsWith('/')) stripped else "/$stripped"
}

private fun normalizeDesktopWorkspaceMediaModel(model: WorkspaceMediaModel): WorkspaceMediaModel {
    val normalizedPath = normalizeDesktopWorkspaceMediaPath(model.path)
    return if (normalizedPath == model.path) model else model.copy(path = normalizedPath)
}
