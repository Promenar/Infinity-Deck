package com.promenar.infinity.ui.welcome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.onboarding_choose_language
import com.promenar.infinity.resources.welcome_lang_chinese
import com.promenar.infinity.resources.welcome_lang_english
import com.promenar.infinity.resources.welcome_slogan
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 选中语言后等字标压暗再推进；语言切换可能重建宿主界面。 */
private const val LanguageDisperseMillis = 420L

@Composable
internal fun OnboardingIntro(onLanguageSelected: (String) -> Unit, busy: Boolean) {
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current
    var selecting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val select: (String) -> Unit = { code ->
        if (!selecting && !busy) {
            selecting = true
            scope.launch {
                if (animate) delay(LanguageDisperseMillis)
                onLanguageSelected(code)
                // 语言未能保存时引导停在本页，字标恢复后可再次选择。
                delay(1_000)
                selecting = false
            }
        }
    }
    val wordmark: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            OnboardingWordmark(Modifier.fillMaxWidth().heightIn(max = 200.dp).weight(1f, fill = false).fillMaxHeight(), dispersed = selecting)
            Text(
                stringResource(Res.string.welcome_slogan),
                style = OnboardingType.body().copy(fontSize = 12.5.sp, letterSpacing = 0.32.em),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val choices: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier
                .widthIn(max = OnboardingDimens.CenteredMaxWidth)
                .fillMaxWidth()
                .padding(start = OnboardingDimens.PageMargin, end = OnboardingDimens.PageMargin, top = 24.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RiseIn(0) {
                Text(
                    stringResource(Res.string.onboarding_choose_language),
                    style = OnboardingType.caption(),
                    color = onboardingFaintText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            RiseIn(1) {
                OnboardingCard {
                    LanguageRow("文", stringResource(Res.string.welcome_lang_chinese), "zh", enabled = !selecting && !busy, onClick = select)
                    HorizontalDivider(color = onboardingLineColor)
                    LanguageRow("A", stringResource(Res.string.welcome_lang_english), "en", enabled = !selecting && !busy, onClick = select)
                }
            }
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag(OnboardingTags.step(OnboardingStep.LANGUAGE)),
    ) {
        if (maxWidth > maxHeight && maxHeight < 480.dp) {
            // 横屏矮窗口：字标与语言按钮左右并排，按钮列可滚动，放大字号也能点到。
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                wordmark(Modifier.weight(1f).fillMaxHeight().padding(vertical = InfinitySpacing.Large))
                Box(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) { choices(Modifier) }
            }
        } else {
            // 竖屏与折叠屏内屏：居中单栏。
            Column(
                Modifier.fillMaxSize().padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                wordmark(Modifier.weight(1f).widthIn(max = OnboardingDimens.CenteredMaxWidth).fillMaxWidth())
                choices(Modifier)
            }
        }
    }
}

/** 语言卡片里的一行：字形小图块、语言名与右侧箭头。 */
@Composable
private fun LanguageRow(glyph: String, label: String, code: String, enabled: Boolean, onClick: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .infinityPointerHand(enabled)
            .clickable(enabled = enabled, role = Role.Button) { onClick(code) }
            .heightIn(min = OnboardingDimens.RowMinHeight)
            .padding(horizontal = 16.dp)
            .testTag(OnboardingTags.LANGUAGE_PREFIX + code),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OnboardingIconTile(Modifier.clearAndSetSemantics {}) {
            Text(glyph, style = OnboardingType.caption().copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, style = OnboardingType.rowTitle(), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForwardIos,
            contentDescription = null,
            tint = onboardingFaintText,
            modifier = Modifier.size(12.dp),
        )
    }
}
