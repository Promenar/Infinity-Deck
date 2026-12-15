package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.jupiter.api.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class InfinityDesktopScrollbarTest {
    @Test
    fun `LazyColumn 内无界高度 Box 叠加内联滚动条不触发高度越界`() {
        val longLog = (1..60).joinToString("\n") { index ->
            "[+00:00.$index] line $index: command output payload for scrollbar bounds verification"
        }
        ImageComposeScene(width = 720, height = 900, density = Density(2f)) {
            InfinityTheme(darkTheme = true) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item(key = "expanded-job") {
                        val scrollState = rememberScrollState()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = longLog,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp, max = 200.dp)
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                            InfinityVerticalScrollbar(scrollState = scrollState)
                        }
                    }
                }
            }
        }.use { scene ->
            // 第一帧建立 maxValue > 0，第二帧渲染已激活的滚动条。
            scene.render(0L).close()
            scene.render(16_000_000L).close()
        }
    }

    @Test
    fun `无界高度容器内叠加 LazyList 滚动条不触发高度越界`() {
        ImageComposeScene(width = 720, height = 900, density = Density(2f)) {
            InfinityTheme(darkTheme = true) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    val listState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                        ) {
                            items(40) { index ->
                                Text(text = "Item #$index", modifier = Modifier.padding(8.dp))
                            }
                        }
                        InfinityVerticalScrollbar(listState = listState)
                    }
                }
            }
        }.use { scene ->
            scene.render(0L).close()
            scene.render(16_000_000L).close()
        }
    }
}
