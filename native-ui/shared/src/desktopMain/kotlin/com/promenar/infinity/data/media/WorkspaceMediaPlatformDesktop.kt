package com.promenar.infinity.data.media

import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.platform.LegacyContext
import java.io.File
import java.io.InputStream
import javax.imageio.ImageIO
import javax.sound.sampled.AudioSystem
import kotlinx.coroutines.CancellationException

internal actual fun platformWorkspaceMedia(context: LegacyContext): WorkspaceMediaPlatform =
    DesktopWorkspaceMediaPlatform(context.services.paths.filesDir, context.services.paths.cacheDir)

internal class DesktopWorkspaceMediaPlatform(
    override val filesDir: File,
    override val cacheDir: File,
) : WorkspaceMediaPlatform {
    override val metadata = DesktopMediaMetadataReader
    override suspend fun documentUri(root: String, relative: String): String? = null
    override fun openContent(uri: String): InputStream? = null
}

internal object DesktopMediaMetadataReader : WorkspaceMediaMetadataReader {
    override fun read(kind: MediaKind, source: MediaSource, open: () -> InputStream): MediaMetadata {
        return try {
            when (kind) {
                MediaKind.IMAGE -> open().use { input ->
                    val stream = ImageIO.createImageInputStream(input) ?: return MediaMetadata()
                    stream.use {
                        val readers = ImageIO.getImageReaders(it)
                        if (!readers.hasNext()) return MediaMetadata()
                        val reader = readers.next()
                        try {
                            reader.setInput(it, true, true)
                            MediaMetadata(reader.getWidth(0), reader.getHeight(0))
                        } finally { reader.dispose() }
                    }
                }
                MediaKind.AUDIO -> open().buffered().use { input ->
                    AudioSystem.getAudioInputStream(input).use { audio ->
                        val rate = audio.format.frameRate
                        MediaMetadata(durationMs = if (rate > 0 && audio.frameLength >= 0)
                            (audio.frameLength * 1000.0 / rate).toLong() else null)
                    }
                }
                MediaKind.VIDEO, MediaKind.FILE -> MediaMetadata()
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { MediaMetadata() }
    }
}
