package com.promenar.infinity.ui.renderer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class RichContentHeightCacheTest {

    @Before
    fun setUp() {
        RichContentHeightCache.clear()
        clearRichContentDocumentCacheForTesting()
    }

    @After
    fun tearDown() {
        RichContentHeightCache.clear()
        clearRichContentDocumentCacheForTesting()
    }

    @Test
    fun `高度缓存按内容与主题和字号及宽度桶隔离读写`() {
        val htmlA = "<html><body><div>Mermaid A</div></body></html>"
        val htmlB = "<html><body><div>Mermaid B</div></body></html>"

        RichContentHeightCache.put(htmlA, widthDp = 360, fontSize = 14, isDark = true, heightDp = 248)
        RichContentHeightCache.put(htmlA, widthDp = 360, fontSize = 14, isDark = false, heightDp = 252)
        RichContentHeightCache.put(htmlA, widthDp = 360, fontSize = 18, isDark = true, heightDp = 310)
        RichContentHeightCache.put(htmlA, widthDp = 640, fontSize = 14, isDark = true, heightDp = 180)
        RichContentHeightCache.put(htmlB, widthDp = 360, fontSize = 14, isDark = true, heightDp = 120)

        assertThat(RichContentHeightCache.get(htmlA, widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(248)
        assertThat(RichContentHeightCache.get(htmlA, widthDp = 360, fontSize = 14, isDark = false)).isEqualTo(252)
        assertThat(RichContentHeightCache.get(htmlA, widthDp = 360, fontSize = 18, isDark = true)).isEqualTo(310)
        assertThat(RichContentHeightCache.get(htmlA, widthDp = 640, fontSize = 14, isDark = true)).isEqualTo(180)
        assertThat(RichContentHeightCache.get(htmlB, widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(120)

        // 同一 16dp 宽度桶内的微小抖动应命中同一高度缓存。
        assertThat(RichContentHeightCache.widthBucket(360)).isEqualTo(RichContentHeightCache.widthBucket(364))
        assertThat(RichContentHeightCache.get(htmlA, widthDp = 364, fontSize = 14, isDark = true)).isEqualTo(248)

        // 非正高度会被忽略，不污染缓存。
        RichContentHeightCache.put(htmlA, widthDp = 360, fontSize = 14, isDark = true, heightDp = 0)
        RichContentHeightCache.put(htmlA, widthDp = 360, fontSize = 14, isDark = true, heightDp = -10)
        assertThat(RichContentHeightCache.get(htmlA, widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(248)
    }

    @Test
    fun `高度缓存超过 128 条上限时按 LRU 淘汰最久未访问条目`() {
        for (i in 1..RichContentHeightCache.MAX_ENTRIES) {
            RichContentHeightCache.put("<p>block-$i</p>", widthDp = 360, fontSize = 14, isDark = true, heightDp = 100 + i)
        }
        assertThat(RichContentHeightCache.size()).isEqualTo(RichContentHeightCache.MAX_ENTRIES)

        // 访问第 1 条刷新其活跃顺序，再插入第 129 条，应淘汰第 2 条而非第 1 条。
        assertThat(RichContentHeightCache.get("<p>block-1</p>", widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(101)
        RichContentHeightCache.put("<p>block-129</p>", widthDp = 360, fontSize = 14, isDark = true, heightDp = 229)

        assertThat(RichContentHeightCache.size()).isEqualTo(RichContentHeightCache.MAX_ENTRIES)
        assertThat(RichContentHeightCache.get("<p>block-1</p>", widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(101)
        assertThat(RichContentHeightCache.get("<p>block-2</p>", widthDp = 360, fontSize = 14, isDark = true)).isNull()
        assertThat(RichContentHeightCache.get("<p>block-129</p>", widthDp = 360, fontSize = 14, isDark = true)).isEqualTo(229)
    }

    @Test
    fun `secureRichContentDocument 缓存结果一致且跳过重复 Jsoup 解析并遵守 32 条上限`() = runTest {
        val raw = "<html><head><style>body{color:#fff;}</style></head><body><svg><text>图表</text></svg></body></html>"

        val first = prepareRichContentDocument(raw)
        assertThat(richContentDocumentParseCountForTesting()).isEqualTo(1)
        assertThat(peekSecuredRichContentDocument(raw)).isEqualTo(first)

        // 同步安全清洗应命中缓存，返回完全一致的 HTML 且解析计数不变。
        val second = secureRichContentDocument(raw)
        assertThat(second).isEqualTo(first)
        assertThat(richContentDocumentParseCountForTesting()).isEqualTo(1)

        // RichContentDocumentSession 支持直接接收已清洗 HTML，不触发额外解析。
        val session = RichContentDocumentSession()
        val url = session.registerPrepared(raw, first)
        assertThat(session.contentFor(url, isMainFrame = true)).isEqualTo(first)
        assertThat(session.registerPrepared(raw, first)).isEqualTo(url)
        assertThat(richContentDocumentParseCountForTesting()).isEqualTo(1)

        // 超过 32 条上限后缓存大小保持在 32。
        for (i in 1..40) {
            secureRichContentDocument("<html><body><p>item-$i</p></body></html>")
        }
        assertThat(richContentDocumentCacheSizeForTesting()).isEqualTo(32)
    }
}
