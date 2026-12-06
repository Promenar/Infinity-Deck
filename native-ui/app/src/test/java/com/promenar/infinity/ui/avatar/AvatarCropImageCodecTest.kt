package com.promenar.infinity.ui.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AvatarCropImageCodecTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun `矩形 PNG 保留透明像素而 JPEG 使用白底`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val raw = directory.newFile("source.png")
        val bitmap = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(20, 30, Color.RED)
        try {
            raw.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        val source = AvatarImageCodec.load(resolver, Uri.fromFile(raw), 2f / 3f)
        try {
            assertThat(AvatarImageCodec.hasAlpha(source)).isTrue()
            for (png in listOf(true, false)) {
                val output = directory.newFile(if (png) "out.png" else "out.jpg")
                AvatarImageCodec.exportCropped(resolver, source, source.geometry.initialState(), Uri.fromFile(output),
                    20, 30, preserveAlphaPng = png)
                val result = BitmapFactory.decodeFile(output.path)
                try {
                    assertThat(result.width).isEqualTo(20)
                    assertThat(result.height).isEqualTo(30)
                    val pixel = result.getPixel(0, 0)
                    if (png) {
                        assertThat(Color.alpha(pixel)).isEqualTo(0)
                    } else {
                        assertThat(Color.alpha(pixel)).isEqualTo(255)
                        assertThat(minOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel))).isAtLeast(250)
                    }
                } finally {
                    result.recycle()
                }
            }
        } finally {
            source.preview.recycle()
        }
    }
}
