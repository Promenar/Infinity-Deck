package com.promenar.infinity.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.library.*
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.*
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate

/** 正式组件的固定时钟与离线样本。内屏用扣除导航列的可用宽度。 */
@Composable
private fun OverviewSample(
    zh: Boolean = true,
    phone: Boolean = true,
    desktop: Boolean = false,
    dark: Boolean = false,
    extreme: Boolean = false,
    empty: Boolean = false,
    classic: Boolean = false,
    selected: Boolean = false,
) {
    val now = 1_798_430_400_000L
    val today = LocalDate.of(2026, 12, 28)
    val counts = if (empty) List(7) { 0 } else listOf(9, 19, 7, 11, 22, 8, 12)
    val week = counts.mapIndexed { i, n -> LibraryDay(today.minusDays(6L - i), n) }
    val overview = when {
        empty -> LibraryOverview(0, 0, 0, 0, 0, 0)
        extreme -> LibraryOverview(999_999, 128_650, 12, 568_912, 2_000_000, 234_567)
        else -> LibraryOverview(127, 42, 3, 356, 1_204, 87)
    }
    val names = if (zh) listOf("深海观测计划.pdf", "北太平洋声景档案 — 深水水听器多通道校正.md", "潮汐与月相.md", "蓝鲸航次.xlsx", "分镜设计.md")
        else listOf("Ocean survey.pdf", "North Pacific hydrophones.md", "Tide and moon.md", "Survey notes.xlsx", "Script.md")
    val folders = if (zh) listOf("研究笔记", "声音档案", "影像制作") else listOf("Research", "Acoustics", "Film")
    val docs = names.filterNot { empty }.mapIndexed { i, name ->
        LibraryDocumentSummary("d$i", FileRef("kb", "/$name"), name, folders[i % 3], null,
            320_000L + i * 40_000, now - 60_000L * (8 + 34 * i))
    }
    val pending = if (empty || selected) emptyList() else listOf(
        PendingDocument("p", FileRef("kb", "/survey.pdf"), if (zh) "海底地形测绘.pdf" else "Survey.pdf", folders[0], PendingKind.FAILED),
    )
    val cited = docs.take(3).mapIndexed { i, d -> CitedDocument(d.documentId, d.name, 36 - i * 12, d.addedAt, null, null) }
    val pins = folders.map { LibraryNavEntry(it, Icons.Rounded.Folder, it) }
    val day = if (selected) today.minusDays(2) else null
    InfinityTheme(preferences = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        appearance = if (classic) InfinityAppearance.CLASSIC else InfinityAppearance.SILVER,
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                if (phone) {
                    InfinityTabHeader(title = stringResource(Res.string.nav_tab_library)) {
                        InfinityIconButton(Icons.Rounded.FolderOpen, stringResource(Res.string.library_dashboard_places), {},
                            variant = InfinityIconButtonVariant.Surface)
                        Spacer(Modifier.width(5.dp))
                        RemoteTransferHeaderButton(2, {})
                        Spacer(Modifier.width(4.dp))
                        LibraryAddMenu({}, {}, {})
                    }
                    LibraryAskField("", {}, {}, Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                } else {
                    LibraryPageHeader(stringResource(Res.string.library_page_overview), LibraryLeading.Expand(false) {}, null)
                }
                LibraryDashboard(
                    padding = PaddingValues(16.dp), phone = phone, desktop = desktop, overview = overview, latest = docs,
                    week = week, timeline = LibraryTimeline(day, docs), pending = pending, busy = emptySet(), cited = cited,
                    preview = { if (zh) "从黄昏到午夜，记录光线穿过不同水层时的变化。第一段航线沿大陆架延伸。" else "From dusk to midnight, record changes in light at different depths." },
                    open = {}, selectDay = {}, resolve = {}, now = now,
                    pins = if (phone && !empty) ({ LibraryQuickPins(pins, {}, null) }) else null,
                )
            }
        }
    }
}

@PreviewTest
@Preview(name = "Silver", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun libraryOverviewSilver() = OverviewSample()

@PreviewTest
@Preview(name = "Dark", widthDp = 411, heightDp = 880, locale = "zh-rCN")
@Composable
fun libraryOverviewDark() = OverviewSample(dark = true, extreme = true)

@PreviewTest
@Preview(name = "Large", widthDp = 340, heightDp = 844, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun libraryOverviewLarge() = OverviewSample(extreme = true)

@PreviewTest
@Preview(name = "English", widthDp = 360, heightDp = 920, locale = "en", fontScale = 1.3f)
@Composable
fun libraryOverviewEnglish() = OverviewSample(zh = false, classic = true, extreme = true)

@PreviewTest
@Preview(name = "Inner", widthDp = 532, heightDp = 896, locale = "zh-rCN")
@Composable
fun libraryOverviewInner() = OverviewSample(phone = false, extreme = true)

@PreviewTest
@Preview(name = "Wide", widthDp = 934, heightDp = 844, locale = "zh-rCN")
@Composable
fun libraryOverviewWide() = OverviewSample(phone = false, desktop = true, dark = true, classic = true, selected = true)

@PreviewTest
@Preview(name = "Empty", widthDp = 320, heightDp = 760, locale = "zh-rCN")
@Composable
fun libraryOverviewEmpty() = OverviewSample(empty = true)
