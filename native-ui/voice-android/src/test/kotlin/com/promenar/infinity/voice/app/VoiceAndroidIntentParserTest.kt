package com.promenar.infinity.voice.app

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import org.junit.jupiter.api.Test

class VoiceAndroidIntentParserTest {

    @Test
    fun `defaultBrandConfig matches voice-brand properties values`() {
        val brand = VoiceAndroidIntentParser.defaultBrandConfig()

        assertThat(brand.displayName).isEqualTo("Infinity Voice")
        assertThat(brand.applicationId).isEqualTo("com.promenar.infinity.voice")
        assertThat(brand.bundleId).isEqualTo("com.promenar.infinity.voice")
        assertThat(brand.deepLinkScheme).isEqualTo("infinityvoice")
        assertThat(brand.openAction).isEqualTo("com.promenar.infinity.voice.action.OPEN_RECORDING")
        assertThat(brand.openUri).isEqualTo("infinityvoice://recording")
        assertThat(brand.mdnsServiceType).isEqualTo("_infvoice-sync._tcp.local.")
        assertThat(brand.versionName).isEqualTo("0.1.0-beta")
        assertThat(brand.versionCode).isEqualTo(1)
    }

    @Test
    fun `parseDeepLink handles open, start, import, session path and query parameters`() {
        val brand = VoiceBrandConfig.Default

        val openLink = VoiceAndroidIntentParser.parseDeepLink("infinityvoice://recording/open", brand)
        assertThat(openLink).isNotNull()
        assertThat(openLink!!.matchedDeepLink).isTrue()
        assertThat(openLink.autoStartRecording).isFalse()
        assertThat(openLink.viewSessionId).isNull()

        val startLink = VoiceAndroidIntentParser.parseDeepLink("infinityvoice://recording/start", brand)
        assertThat(startLink).isNotNull()
        assertThat(startLink!!.autoStartRecording).isTrue()

        val importLink = VoiceAndroidIntentParser.parseDeepLink("infinityvoice://recording/import", brand)
        assertThat(importLink).isNotNull()
        assertThat(importLink!!.openImportPicker).isTrue()

        val sessionPathLink = VoiceAndroidIntentParser.parseDeepLink(
            "infinityvoice://recording/session/550e8400-e29b-41d4-a716-446655440000",
            brand,
        )
        assertThat(sessionPathLink).isNotNull()
        assertThat(sessionPathLink!!.viewSessionId).isEqualTo("550e8400-e29b-41d4-a716-446655440000")

        val queryLink = VoiceAndroidIntentParser.parseDeepLink(
            "infinityvoice://recording?sessionId=rec-2026-01&autoStart=1",
            brand,
        )
        assertThat(queryLink).isNotNull()
        assertThat(queryLink!!.viewSessionId).isEqualTo("rec-2026-01")
        assertThat(queryLink.autoStartRecording).isTrue()
    }

    @Test
    fun `parseDeepLink rejects foreign schemes, unknown hosts and path traversal session ids`() {
        val brand = VoiceBrandConfig.Default

        assertThat(VoiceAndroidIntentParser.parseDeepLink("infinitydeck://recording/open", brand)).isNull()
        assertThat(VoiceAndroidIntentParser.parseDeepLink("https://infinityware.work/recording", brand)).isNull()
        assertThat(VoiceAndroidIntentParser.parseDeepLink("infinityvoice://settings/open", brand)).isNull()

        val traversal = VoiceAndroidIntentParser.parseDeepLink(
            "infinityvoice://recording?sessionId=../secret",
            brand,
        )
        assertThat(traversal).isNotNull()
        assertThat(traversal!!.viewSessionId).isNull()
    }

    @Test
    fun `parseRaw resolves explicit extras, quick tile start action and custom brand overrides`() {
        val customBrand = VoiceBrandConfig.Default.withOverrides(
            mapOf(
                VoiceBrandConfig.PROP_DEEP_LINK_SCHEME to "acmevoice",
                VoiceBrandConfig.PROP_OPEN_ACTION to "com.acme.voice.OPEN",
            ),
        )

        val tileStart = VoiceAndroidIntentParser.parseRaw(
            raw = RawVoiceIntentData(
                action = VoiceAndroidIntentParser.ACTION_START_RECORDING,
                autoStartExtra = true,
            ),
            brand = customBrand,
        )
        assertThat(tileStart.autoStartRecording).isTrue()

        val customDeepLink = VoiceAndroidIntentParser.parseRaw(
            raw = RawVoiceIntentData(
                action = "android.intent.action.VIEW",
                dataUri = "acmevoice://recording/session/session-42",
            ),
            brand = customBrand,
        )
        assertThat(customDeepLink.matchedDeepLink).isTrue()
        assertThat(customDeepLink.viewSessionId).isEqualTo("session-42")
    }

    @Test
    fun `parseRaw filters ACTION_SEND audio and video URIs and rejects non-media or unsafe schemes`() {
        val validAudioShare = VoiceAndroidIntentParser.parseRaw(
            RawVoiceIntentData(
                action = "android.intent.action.SEND",
                mimeType = "audio/mp4",
                sendStreamUri = "content://com.android.providers.media.documents/document/audio%3A991",
            ),
        )
        assertThat(validAudioShare.sharedMediaUri)
            .isEqualTo("content://com.android.providers.media.documents/document/audio%3A991")
        assertThat(validAudioShare.sharedMimeType).isEqualTo("audio/mp4")

        val validVideoClipFallback = VoiceAndroidIntentParser.parseRaw(
            RawVoiceIntentData(
                action = "android.intent.action.SEND",
                mimeType = "video/quicktime",
                clipUris = listOf("content://media/external/video/media/42"),
            ),
        )
        assertThat(validVideoClipFallback.sharedMediaUri).isEqualTo("content://media/external/video/media/42")
        assertThat(validVideoClipFallback.sharedMimeType).isEqualTo("video/quicktime")

        val octetStreamWithSupportedExt = VoiceAndroidIntentParser.parseRaw(
            RawVoiceIntentData(
                action = "android.intent.action.SEND",
                mimeType = "application/octet-stream",
                sendStreamUri = "content://downloads/public_downloads/interview_clip.flac",
            ),
        )
        assertThat(octetStreamWithSupportedExt.sharedMediaUri)
            .isEqualTo("content://downloads/public_downloads/interview_clip.flac")

        val rejectedImageShare = VoiceAndroidIntentParser.parseRaw(
            RawVoiceIntentData(
                action = "android.intent.action.SEND",
                mimeType = "image/png",
                sendStreamUri = "content://media/external/images/media/7",
            ),
        )
        assertThat(rejectedImageShare.sharedMediaUri).isNull()

        val rejectedHttpScheme = VoiceAndroidIntentParser.parseRaw(
            RawVoiceIntentData(
                action = "android.intent.action.SEND",
                mimeType = "audio/mpeg",
                sendStreamUri = "https://example.com/sample.mp3",
            ),
        )
        assertThat(rejectedHttpScheme.sharedMediaUri).isNull()
    }

    @Test
    fun `resolveImportStagingFileName preserves valid extensions and maps extensionless MIME names`() {
        val (keptName, keptDisplay) = VoiceAndroidIntentParser.resolveImportStagingFileName(
            displayName = "董事会纪要 2026.m4a",
            mimeType = "audio/mp4",
        )
        assertThat(keptName).isEqualTo("董事会纪要 2026.m4a")
        assertThat(keptDisplay).isEqualTo("董事会纪要 2026.m4a")

        val (mappedName, mappedDisplay) = VoiceAndroidIntentParser.resolveImportStagingFileName(
            displayName = "voice_note_108",
            mimeType = "audio/mpeg",
        )
        assertThat(mappedName).isEqualTo("voice_note_108.mp3")
        assertThat(mappedDisplay).isEqualTo("voice_note_108")

        assertThat(
            VoiceAndroidIntentParser.resolveShareMimeType(listOf("image/png", "image/png")),
        ).isEqualTo("image/png")
        assertThat(
            VoiceAndroidIntentParser.resolveShareMimeType(listOf("audio/wav", "text/markdown")),
        ).isEqualTo("*/*")
    }
}
