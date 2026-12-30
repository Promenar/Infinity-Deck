package com.promenar.infinity.ui.hub

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.domain.usecase.AgentCreationType
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

@PreviewTest
@Preview(name = "新建助手 手机", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Preview(name = "新建助手 大字", widthDp = 340, heightDp = 900, locale = "en", fontScale = 1.3f)
@Composable
fun spectrumCreateProfilePreview() = ProfileSurface(creating = true)

@PreviewTest
@Preview(name = "编辑助手 手机", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Preview(name = "编辑助手 内屏", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun spectrumEditProfilePreview() = ProfileSurface(creating = false)

@PreviewTest
@Preview(name = "编辑助手 未知能力", widthDp = 340, heightDp = 900, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun spectrumUnknownProfilePreview() = ProfileSurface(creating = false, unknown = true)

@Composable
private fun ProfileSurface(creating: Boolean, unknown: Boolean = false) {
    val model = ModelInfo(
        name = if (unknown) "Research Studio Custom" else "Research Studio",
        id = "preview::model", remoteModelId = "model", providerName = "Studio", enabled = true,
        description = "", type = "chat", contextLength = if (unknown) 0 else 131072,
        capabilities = if (unknown) emptyList() else listOf("reasoning", "vision", "toolcalling"),
    )
    val profile = AgentProfileState(
        name = if (creating) "" else "研究助手", model = model.toModelSelectionUiModel(),
        template = if (creating) AgentCreationType.AGENT else null,
        description = "整理访谈和会议记录", prompt = "保留原始出处，按主题汇总并注明争议点。", historyCount = 2,
    )
    InfinityTheme(preferences = InfinityThemePreferences(
        mode = if (unknown) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        colorSource = InfinityColorSource.INFINITY,
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            AgentProfileContent(profile)
        }
    }
}
