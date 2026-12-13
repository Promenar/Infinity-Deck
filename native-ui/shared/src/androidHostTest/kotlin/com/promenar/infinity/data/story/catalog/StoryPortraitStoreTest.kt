package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryPortraitStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun `静态图等比缩放并按实际像素判断透明度`() = runBlocking<Unit> {
        val store = StoryPortraitStore(temporary.newFolder())
        val alpha = store.importAsset(portraitPng(2560, 640, transparent = true))
        assertThat(alpha.mediaKind).isEqualTo(StoryPortraitMediaKind.STATIC_IMAGE)
        assertThat(alpha.width).isEqualTo(2048)
        assertThat(alpha.height).isEqualTo(512)
        assertThat(alpha.hasAlpha).isTrue()
        val bitmap = BitmapFactory.decodeFile(alpha.path)
        try {
            assertThat(bitmap.width).isEqualTo(alpha.width)
            assertThat(Color.alpha(bitmap.getPixel(0, 0))).isLessThan(255)
        } finally {
            bitmap.recycle()
        }
        val solid = store.importAsset(portraitPng(80, 40))
        assertThat(solid.hasAlpha).isFalse()
        assertThat(solid.width).isEqualTo(80)
    }

    @Test fun `GIF 和动态 WebP 完整保留原帧与透明标记`() = runBlocking<Unit> {
        val store = StoryPortraitStore(temporary.newFolder())
        for ((bytes, suffix, width) in listOf(Triple(portraitGif(), "gif", 1), Triple(ANIMATED_WEBP, "webp", 4))) {
            val original = temporary.newFile().apply { writeBytes(bytes) }
            val asset = store.importAssetFromFile(original)
            assertThat(asset.mediaKind).isEqualTo(StoryPortraitMediaKind.ANIMATED_IMAGE)
            assertThat(asset.hasAlpha).isTrue()
            assertThat(asset.width).isEqualTo(width)
            assertThat(File(asset.path).extension).isEqualTo(suffix)
            assertThat(File(asset.path).readBytes()).isEqualTo(bytes)
            val firstFrame = store.renderFaceFirstAvatarPng(asset.path)
            assertThat(StoryPortraitContainer.detect(firstFrame).extension).isEqualTo("png")
            assertThat(File(asset.path).readBytes()).isEqualTo(bytes)
        }
        assertThat(store.importAsset(portraitGif(transparent = false)).hasAlpha).isFalse()
        assertThat(runCatching { store.importAsset(ANIMATED_WEBP.copyOf(20)) }.isFailure).isTrue()
    }

    @Test fun `MP4 WebM 校验时长并生成缩放海报及独立头像`() = runBlocking<Unit> {
        val directory = temporary.newFolder()
        var duration = 20_000L
        val sourcePoster = portraitPng(1600, 800)
        var inspections = 0
        val store = StoryPortraitStore(directory, StoryPortraitStore.VideoInspector {
            inspections++
            StoryPortraitStore.VideoInspection(1920, 1080, duration, sourcePoster)
        })
        for ((bytes, suffix) in listOf(MP4_HEADER to "mp4", WEBM_HEADER to "webm")) {
            val asset = store.importAsset(bytes)
            assertThat(asset.mediaKind).isEqualTo(StoryPortraitMediaKind.LOOP_VIDEO)
            assertThat(asset.durationMs).isEqualTo(20_000L)
            assertThat(asset.width).isEqualTo(1920)
            assertThat(File(asset.path).extension).isEqualTo(suffix)
            assertThat(File(asset.path).readBytes()).isEqualTo(bytes)
            val poster = BitmapFactory.decodeFile(asset.posterPath!!)
            try {
                assertThat(poster.width).isEqualTo(1024)
                assertThat(poster.height).isEqualTo(512)
            } finally {
                poster.recycle()
            }
            val beforeCrop = inspections
            val cropped = store.renderFaceFirstAvatarPng(asset.path)
            assertThat(inspections).isEqualTo(beforeCrop)
            assertCircularAvatar(cropped)
            assertThat(File(asset.path).readBytes()).isEqualTo(bytes)
            asset.paths().forEach { store.discard(it) }
        }
        assertThat(directory.list()).isEmpty()
        duration = 20_001L
        assertThat(runCatching { store.importAsset(MP4_HEADER) }.isFailure).isTrue()
        assertThat(directory.list()).isEmpty()
        assertThat(runCatching { store.importAsset("video.mp4".toByteArray()) }.isFailure).isTrue()
        assertThat(runCatching { store.importAsset(MP4_HEADER.copyOf(24 * 1024 * 1024 + 1)) }.isFailure).isTrue()
    }

    @Test fun `裁切头像与原立绘解耦且受管目录拒绝穿越和链接`() = runBlocking<Unit> {
        val directory = temporary.newFolder("portraits")
        val store = StoryPortraitStore(directory)
        val asset = store.importAsset(portraitPng(180, 100))
        val originalBytes = File(asset.path).readBytes()
        assertCircularAvatar(store.renderFaceFirstAvatarPng(asset.path, cropScale = 2f))
        assertThat(File(asset.path).readBytes()).isEqualTo(originalBytes)
        val traversal = File(directory, "../portraits/${File(asset.path).name}").absolutePath
        assertThat(runCatching { store.renderFaceFirstAvatarPng(traversal) }.isFailure).isTrue()
        val external = temporary.newFile().apply { writeBytes(originalBytes) }
        val link = directory.toPath().resolve("3e893da2-6f6d-4ac5-9971-1617b00eecc9.png")
        Files.createSymbolicLink(link, external.toPath())
        assertThat(runCatching { store.renderFaceFirstAvatarPng(link.toString()) }.isFailure).isTrue()
        assertThat(runCatching { store.discard(link.toString()) }.isFailure).isTrue()
        assertThat(external.readBytes()).isEqualTo(originalBytes)
        store.discard(asset.path)
        assertThat(File(asset.path).exists()).isFalse()
    }

    private fun assertCircularAvatar(bytes: ByteArray) {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        try {
            assertThat(bitmap.width).isEqualTo(bitmap.height)
            assertThat(Color.alpha(bitmap.getPixel(0, 0))).isEqualTo(0)
            assertThat(Color.alpha(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2))).isEqualTo(255)
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        val ANIMATED_WEBP = Base64.getDecoder().decode(
            "UklGRogAAABXRUJQVlA4WAoAAAASAAAAAwAAAQAAQU5JTQYAAAD/////AABBTk1GKgAAAAAAAAAAAAMAAAEAAGQAAABWUDhMEQAAAC8DQAAQDxDzH/MfjDpE9D8AAEFOTUYqAAAAAAAAAAAAAwAAAQAAZAAAAFZQOEwRAAAALwNAABAPEDH/8x+MOkT0PwAA",
        )
        val MP4_HEADER = byteArrayOf(0, 0, 0, 20) + "ftypisom".toByteArray() + ByteArray(4) + "isom".toByteArray()
        val WEBM_HEADER = byteArrayOf(0x1a, 0x45, 0xdf.toByte(), 0xa3.toByte(), 0x80.toByte())
    }
}

internal fun portraitPng(width: Int = 64, height: Int = 64, transparent: Boolean = false): ByteArray {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        bitmap.eraseColor(Color.RED)
        if (transparent) {
            for (x in 0 until minOf(width, 20)) for (y in 0 until minOf(height, 20)) {
                bitmap.setPixel(x, y, Color.TRANSPARENT)
            }
        }
        return ByteArrayOutputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            it.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}

internal fun portraitGif(transparent: Boolean = true): ByteArray {
    val header = "GIF89a".toByteArray() + byteArrayOf(1, 0, 1, 0, 0x80.toByte(), 0, 0) +
        byteArrayOf(0, 0, 0, -1, -1, -1)
    val frame = byteArrayOf(0x21, 0xf9.toByte(), 4, if (transparent) 1 else 0, 10, 0, 0, 0,
        0x2c, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 0x44, 1, 0)
    return header + frame + frame + byteArrayOf(0x3b)
}
