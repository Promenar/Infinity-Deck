package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ExternalAudioImportFormatsTest {
    @Test
    fun recognizesAllWhitelistedExtensionsCaseInsensitively() {
        val expected = setOf("mp3", "m4a", "wav", "aac", "flac", "mp4", "mov")
        assertEquals(expected, ExternalAudioImportFormats.supportedExtensions)

        for (ext in expected) {
            assertTrue(ExternalAudioImportFormats.isSupportedExtension(ext))
            assertTrue(ExternalAudioImportFormats.isSupportedExtension(".$ext"))
            assertTrue(ExternalAudioImportFormats.isSupportedExtension(ext.uppercase()))
            assertTrue(ExternalAudioImportFormats.isSupportedFileName("lecture_2026.12.$ext"))
            assertTrue(ExternalAudioImportFormats.isSupportedFileName("/tmp/中文目录/会议录音.${ext.uppercase()}"))
            assertTrue(ExternalAudioImportFormats.isSupportedFile(File("/tmp/sample.$ext")))
        }
    }

    @Test
    fun rejectsUnsupportedOrMissingExtensions() {
        val unsupported = listOf(
            "voice.ogg",
            "voice.opus",
            "movie.mkv",
            "movie.avi",
            "movie.webm",
            "legacy.wma",
            "notes.txt",
            "no_extension",
            ".mp3",
            "trailing_dot.",
        )
        for (name in unsupported) {
            assertFalse(ExternalAudioImportFormats.isSupportedFileName(name), "不应接受：$name")
        }
        assertFalse(ExternalAudioImportFormats.isSupportedExtension("ogg"))
        assertFalse(ExternalAudioImportFormats.isSupportedExtension(""))
    }

    @Test
    fun mapsCanonicalAndAliasMimeTypesWithCodecParameters() {
        assertEquals("audio/mpeg", ExternalAudioImportFormats.canonicalMimeTypeForExtension("MP3"))
        assertEquals("audio/mp4", ExternalAudioImportFormats.canonicalMimeTypeForExtension(".m4a"))
        assertEquals("audio/wav", ExternalAudioImportFormats.canonicalMimeTypeForFileName("clip.WAV"))
        assertEquals("audio/aac", ExternalAudioImportFormats.canonicalMimeTypeForExtension("aac"))
        assertEquals("audio/flac", ExternalAudioImportFormats.canonicalMimeTypeForExtension("flac"))
        assertEquals("video/mp4", ExternalAudioImportFormats.canonicalMimeTypeForExtension("mp4"))
        assertEquals("video/quicktime", ExternalAudioImportFormats.canonicalMimeTypeForExtension("mov"))
        assertNull(ExternalAudioImportFormats.canonicalMimeTypeForExtension("mkv"))

        val supportedMimes = listOf(
            "audio/mpeg",
            "AUDIO/MP3",
            "audio/mp4; codecs=\"mp4a.40.2\"",
            "audio/x-m4a",
            "audio/wav",
            "audio/x-wav",
            "audio/vnd.wave",
            "audio/aac",
            "audio/flac",
            "audio/x-flac",
            "video/mp4; codecs=\"avc1.640028, mp4a.40.2\"",
            "video/quicktime",
        )
        for (mime in supportedMimes) {
            assertTrue(ExternalAudioImportFormats.isSupportedMimeType(mime), "应支持 MIME：$mime")
            assertTrue(ExternalAudioImportFormats.extensionsForMimeType(mime).isNotEmpty())
        }

        assertEquals("mp3", ExternalAudioImportFormats.primaryExtensionForMimeType("audio/mpeg"))
        assertEquals("m4a", ExternalAudioImportFormats.primaryExtensionForMimeType("audio/x-m4a"))
        assertEquals("wav", ExternalAudioImportFormats.primaryExtensionForMimeType("audio/x-wav"))
        assertEquals("flac", ExternalAudioImportFormats.primaryExtensionForMimeType("audio/x-flac"))
        assertEquals("mp4", ExternalAudioImportFormats.primaryExtensionForMimeType("video/mp4; codecs=mp4a.40.2"))
        assertEquals("mov", ExternalAudioImportFormats.primaryExtensionForMimeType("video/quicktime"))

        assertFalse(ExternalAudioImportFormats.isSupportedMimeType("audio/ogg"))
        assertFalse(ExternalAudioImportFormats.isSupportedMimeType("video/x-matroska"))
        assertFalse(ExternalAudioImportFormats.isSupportedMimeType(null))
        assertFalse(ExternalAudioImportFormats.isSupportedMimeType("   "))
    }

    @Test
    fun distinguishesVideoContainersAndWavFastPath() {
        assertTrue(ExternalAudioImportFormats.isWavFile(File("record.WAV")))
        assertFalse(ExternalAudioImportFormats.isWavFile(File("record.m4a")))

        assertTrue(ExternalAudioImportFormats.isVideoContainer(fileName = "screen.MP4"))
        assertTrue(ExternalAudioImportFormats.isVideoContainer(fileName = "clip.mov"))
        assertTrue(ExternalAudioImportFormats.isVideoContainer(mimeType = "video/quicktime"))
        assertFalse(ExternalAudioImportFormats.isVideoContainer(fileName = "voice.m4a", mimeType = "audio/mp4"))
    }

    @Test
    fun validatesModelsAndExceptionClassification() {
        val progressMid = ExternalAudioDecodeProgress.of(decodedMs = 500L, totalMs = 2_000L)
        assertEquals(0.25f, progressMid.fraction, 1e-6f)

        val progressZeroTotal = ExternalAudioDecodeProgress.of(decodedMs = 100L, totalMs = 0L)
        assertEquals(0.0f, progressZeroTotal.fraction, 1e-6f)

        val progressClamped = ExternalAudioDecodeProgress.of(decodedMs = 2_500L, totalMs = 2_000L)
        assertEquals(1.0f, progressClamped.fraction, 1e-6f)

        assertThrows<IllegalArgumentException> {
            ExternalAudioMetadata("bad.wav", -1L, 100L, 16_000, 1, false)
        }
        assertThrows<IllegalArgumentException> {
            ExternalAudioMetadata("bad.wav", 100L, 100L, 0, 1, false)
        }
        assertThrows<IllegalArgumentException> {
            ExternalAudioDecodeProgress(0L, 100L, Float.NaN)
        }

        assertEquals(
            ExternalAudioImportError.NO_AUDIO_TRACK,
            ExternalAudioImportException(ExternalAudioImportError.NO_AUDIO_TRACK, "无音轨").toExternalAudioImportError(),
        )
        assertEquals(
            ExternalAudioImportError.CANCELLED,
            CancellationException("用户取消").toExternalAudioImportError(),
        )
        assertEquals(
            ExternalAudioImportError.IO_ERROR,
            IOException("磁盘满").toExternalAudioImportError(),
        )
        assertEquals(
            ExternalAudioImportError.CORRUPT_MEDIA,
            IllegalStateException("未知损坏").toExternalAudioImportError(),
        )
    }
}
