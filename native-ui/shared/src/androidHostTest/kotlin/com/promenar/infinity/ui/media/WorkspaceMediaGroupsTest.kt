package com.promenar.infinity.ui.media

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.ui.common.MarkdownMediaReference
import org.junit.Test

class WorkspaceMediaGroupsTest {
    private fun ref(path: String) = MarkdownMediaReference(path, null, isLink = false)

    @Test
    fun `画带完整保留三十张图片及重复项，查看器页码可反查混排位置`() {
        val items = (0 until 30).map { ref("media/a.png") }.toMutableList()
        items.add(2, ref("media/video.mp4"))
        val indices = mediaGroupImageIndices(items)
        assertThat(indices).containsExactlyElementsIn((0..30).filterNot { it == 2 }).inOrder()
        indices.forEachIndexed { page, index -> assertThat(mediaGroupImageViewerStart(items, index)).isEqualTo(page) }
        assertThat(mediaGroupImageIndices(emptyList())).isEmpty()
    }

    @Test
    fun `工具结果只合并连续的图片和影片并保留音频与文件原位`() {
        assertThat(toolMediaSections(emptyList())).isEmpty()
        val kinds = listOf(MediaKind.AUDIO, MediaKind.IMAGE, MediaKind.VIDEO, MediaKind.FILE, MediaKind.IMAGE)
        assertThat(toolImagePositions(kinds)).containsExactly(1, 4).inOrder()
        assertThat(toolImagePositions(listOf(MediaKind.IMAGE, MediaKind.FILE, MediaKind.IMAGE)))
            .containsExactly(0, 2).inOrder()
        assertThat(toolMediaSections(kinds)).containsExactly(0..0, 1..2, 3..3, 4..4).inOrder()
    }

    @Test
    fun `长图限于尺寸有效且高宽比超过二点二的图片`() {
        val ref = MediaRef("a.png", "image/png", MediaKind.IMAGE, 12L, width = 100, height = 221)
        assertThat(ref.isTallImage()).isTrue()
        assertThat(ref.copy(height = 220).isTallImage()).isFalse()
        assertThat(ref.copy(width = null).isTallImage()).isFalse()
        assertThat(ref.copy(width = 0).isTallImage()).isFalse()
        assertThat(ref.copy(kind = MediaKind.VIDEO).isTallImage()).isFalse()
    }

    @Test
    fun `全屏查看器只在组内图片之间切换，视频格不进入图片序列`() {
        val items = listOf(ref("media/a.png"), ref("media/clip.mp4"), ref("media/b.jpg"), ref("media/c.webp"))
        assertThat(mediaGroupImagePaths(items)).containsExactly("media/a.png", "media/b.jpg", "media/c.webp").inOrder()
        assertThat(mediaGroupImageViewerStart(items, 0)).isEqualTo(0)
        assertThat(mediaGroupImageViewerStart(items, 1)).isEqualTo(-1)
        assertThat(mediaGroupImageViewerStart(items, 2)).isEqualTo(1)
        assertThat(mediaGroupImageViewerStart(items, 3)).isEqualTo(2)
        assertThat(mediaGroupImageViewerStart(items, 4)).isEqualTo(-1)
    }

    @Test
    fun `同一路径重复出现时按位置定位`() {
        val items = listOf(ref("media/a.png"), ref("media/a.png"), ref("media/b.png"))
        assertThat(mediaGroupImageViewerStart(items, 1)).isEqualTo(1)
        assertThat(mediaGroupImagePaths(items)).hasSize(3)
    }
}
