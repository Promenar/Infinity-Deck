package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.media.ImageAnnotation
import com.promenar.infinity.domain.media.ImageAnnotationKind
import org.junit.Test

class ChatFilmstripTest {
    @Test
    fun 旧工具返回的图组保留全部原始顺序及重复图片() {
        val urls = List(30) { "/image-${it % 9}.png" }
        val raw = urls.joinToString(prefix = "[", postfix = "]") { """{"localPath":"$it"}""" }
        assertThat(extractToolImageModels(raw)).containsExactlyElementsIn(urls).inOrder()
    }

    @Test
    fun 画板比例取实际尺寸且缺失和异常元数据均可稳定展示() {
        val portrait = ImageAnnotation(ImageAnnotationKind.SKETCH, 400, 800, "/layer.png")
        assertThat(chatFilmAspect(portrait)).isEqualTo(.5f)
        assertThat(chatFilmAspect(portrait.copy(height = 0))).isEqualTo(1.5f)
        assertThat(chatFilmAspect(portrait.copy(width = -2))).isEqualTo(1.5f)
        assertThat(chatFilmAspect(null)).isEqualTo(1.5f)
    }

    @Test
    fun 长图仅在解码尺寸有效且超过界限时显示角标() {
        assertThat(isChatLongImage(100, 220)).isFalse()
        assertThat(isChatLongImage(100, 221)).isTrue()
        assertThat(isChatLongImage(0, 800)).isFalse()
    }
}
