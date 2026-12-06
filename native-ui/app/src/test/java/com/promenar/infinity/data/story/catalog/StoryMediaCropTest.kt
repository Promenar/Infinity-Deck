package com.promenar.infinity.data.story.catalog

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.Test

class StoryMediaCropTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun `裁切后旋转输出为偶数边且限制长边`() {
        val rect = NormalizedCropRect(0f, 0f, 0.5f, 1f)
        assertThat(videoCropSize(1920, 1080, rect, 90, 1080)).isEqualTo(1080 to 960)
        assertThat(videoCropSize(3001, 2001, NormalizedCropRect.FULL, 0, 1079)).isEqualTo(1078 to 718)
        assertThrows(IllegalArgumentException::class.java) {
            videoCropSize(1920, 1080, rect, 45, 1080)
        }
    }

    @Test fun `只发布非空且时长尺寸合规的视频`() = runBlocking<Unit> {
        val output = File(directory.root, "portrait.mp4")
        val rejected = runCatching {
            publishCroppedVideo(output, 1080, { StoryVideoMetadata(1080, 960, 20_001) }) { file ->
                file.writeBytes(byteArrayOf(1))
            }
        }
        assertThat(rejected.isFailure).isTrue()
        assertThat(directory.root.listFiles()?.toList()).isEmpty()
        val published = publishCroppedVideo(output, 1080, { StoryVideoMetadata(1080, 960, 20_000) }) { file ->
            file.writeBytes(byteArrayOf(2))
        }
        assertThat(published.readBytes()).isEqualTo(byteArrayOf(2))
        assertThat(directory.root.listFiles()?.toList()).containsExactly(output)
    }
}
