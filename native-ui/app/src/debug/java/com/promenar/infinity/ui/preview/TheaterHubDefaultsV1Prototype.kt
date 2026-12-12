package com.promenar.infinity.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.story.TheaterSelectRow
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 隔离高保真原型：`theater-hub-defaults-v1`
 *
 * 确认范围：
 * 1. 剧场主界面「房间 / 角色 / 设定」三标签保持现有分段滑块外观，底层由 `AnimatedContent` 升级为
 *    `HorizontalPager` + `InfinitySegmentedControl(pagerState)`，支持左右手势跟手滑动切换且滑块实时跟手插值。
 * 2. 「剧场 → 设定 → 剧场默认模型」在「默认聊天模型」下方新增「默认主持人模型」（`Icons.Rounded.Psychology`），
 *    未覆盖时显示「跟随房间默认」，已覆盖时显示模型名称；底部说明收紧为标准屏单行。
 * 3. 「房间设置 → 模型与立绘 → 主持人模型」在房间未覆盖且全局已设「默认主持人模型」时，显示「跟随默认主持人（<模型名>）」。
 */
private enum class ProtoTheaterSubTab { ROOMS, CHARACTERS, SETTINGS }

@Composable
private fun ProtoTheaterSurface(content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.DARK,
            colorSource = InfinityColorSource.INFINITY,
            pureBlack = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            content()
        }
    }
}

@Composable
private fun ProtoTheaterHubSettingsContent(
    title: String,
    tabRooms: String,
    tabChars: String,
    tabSettings: String,
    sectionTitle: String,
    sectionFooter: String,
    chatTitle: String,
    chatValue: String,
    hostTitle: String,
    hostValue: String,
    hostAccent: Boolean,
    speechTitle: String,
    speechValue: String,
    portraitTitle: String,
    portraitValue: String,
    personasHeader: String,
    personasEmpty: String,
    lorebooksHeader: String,
    lorebooksEmpty: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        InfinityTabHeader(title = title) {
            InfinityTabHeaderCircleAction(
                icon = Icons.Rounded.Add,
                contentDescription = "新建",
                onClick = {},
            )
        }
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(ProtoTheaterSubTab.ROOMS, tabRooms, count = 2),
                    InfinitySegment(ProtoTheaterSubTab.CHARACTERS, tabChars, count = 5),
                    InfinitySegment(ProtoTheaterSubTab.SETTINGS, tabSettings),
                ),
                selected = ProtoTheaterSubTab.SETTINGS,
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "theater-global-models") {
                InfinitySettingsSection(
                    title = sectionTitle,
                    footer = sectionFooter,
                    bottomSpacing = 0.dp,
                ) {
                    TheaterSelectRow(
                        icon = Icons.Rounded.SmartToy,
                        title = chatTitle,
                        value = chatValue,
                        onClick = {},
                    )
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.Rounded.Psychology,
                        title = hostTitle,
                        value = hostValue,
                        accentValue = hostAccent,
                        onClick = {},
                    )
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = speechTitle,
                        value = speechValue,
                        onClick = {},
                    )
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = portraitTitle,
                        value = portraitValue,
                        onClick = {},
                    )
                }
            }
            item(key = "personas") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = personasHeader,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    Text(
                        text = personasEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "lorebooks") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = lorebooksHeader,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                    )
                    Text(
                        text = lorebooksEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ProtoRoomSettingsHostInheritContent(
    sectionTitle: String,
    roomModelTitle: String,
    roomModelDesc: String,
    roomModelValue: String,
    hostTitle: String,
    hostDesc: String,
    hostValue: String,
    narratorTitle: String,
    narratorDesc: String,
    narratorValue: String,
    expanderTitle: String,
    expanderDesc: String,
    expanderValue: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        BettboxListGroup {
            TheaterSelectRow(
                icon = Icons.Rounded.SmartToy,
                title = roomModelTitle,
                subtitle = roomModelDesc,
                value = roomModelValue,
                onClick = {},
            )
            InfinityGroupDivider()
            TheaterSelectRow(
                icon = Icons.Rounded.Psychology,
                title = hostTitle,
                subtitle = hostDesc,
                value = hostValue,
                accentValue = false,
                onClick = {},
            )
            InfinityGroupDivider()
            TheaterSelectRow(
                icon = Icons.Rounded.Campaign,
                title = narratorTitle,
                subtitle = narratorDesc,
                value = narratorValue,
                onClick = {},
            )
            InfinityGroupDivider()
            TheaterSelectRow(
                icon = Icons.Rounded.AutoFixHigh,
                title = expanderTitle,
                subtitle = expanderDesc,
                value = expanderValue,
                onClick = {},
            )
        }
    }
}

@Preview(name = "剧场设定·已设默认主持人·中文", widthDp = 360, heightDp = 760, locale = "zh-rCN", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun TheaterHubDefaultsConfiguredZhPreview() {
    ProtoTheaterSurface {
        ProtoTheaterHubSettingsContent(
            title = "剧场",
            tabRooms = "房间",
            tabChars = "角色",
            tabSettings = "设定",
            sectionTitle = "剧场默认模型",
            sectionFooter = "房间或角色未单独指定时，自动使用此处默认配置。",
            chatTitle = "默认聊天模型",
            chatValue = "Gemini 3.5 Flash Lite",
            hostTitle = "默认主持人模型",
            hostValue = "DeepSeek V4.1",
            hostAccent = false,
            speechTitle = "默认语音模型",
            speechValue = "跟随系统语音模型",
            portraitTitle = "默认立绘样式",
            portraitValue = "卡片映影",
            personasHeader = "玩家人设",
            personasEmpty = "还没有玩家人设。创建一个人设来定义你在故事中的身份。",
            lorebooksHeader = "世界书",
            lorebooksEmpty = "还没有世界书。创建世界书可按关键词自动注入背景设定。",
        )
    }
}

@Preview(name = "剧场设定·跟随默认态·英文1.2x", widthDp = 360, heightDp = 760, locale = "en", fontScale = 1.2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun TheaterHubDefaultsFollowEnPreview() {
    ProtoTheaterSurface {
        ProtoTheaterHubSettingsContent(
            title = "Theater",
            tabRooms = "Rooms",
            tabChars = "Characters",
            tabSettings = "Setup",
            sectionTitle = "Theater Default Models",
            sectionFooter = "Used when no room or seat override is set.",
            chatTitle = "Default Chat Model",
            chatValue = "Gemini 3.5 Flash Lite",
            hostTitle = "Default Host Model",
            hostValue = "Follow Room Default",
            hostAccent = false,
            speechTitle = "Default Speech Model",
            speechValue = "Follow System Speech Model",
            portraitTitle = "Default Portrait Style",
            portraitValue = "Card Backdrop",
            personasHeader = "Player Personas",
            personasEmpty = "No personas yet. Create one to define your role.",
            lorebooksHeader = "Lorebooks",
            lorebooksEmpty = "No lorebooks yet. Add world lore injected by keywords.",
        )
    }
}

@Preview(name = "房间设置·继承默认主持人·中文", widthDp = 360, heightDp = 520, locale = "zh-rCN", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun TheaterRoomSettingsInheritHostZhPreview() {
    ProtoTheaterSurface {
        ProtoRoomSettingsHostInheritContent(
            sectionTitle = "模型与立绘",
            roomModelTitle = "房间通用模型",
            roomModelDesc = "未单独指定模型的角色与旁白默认使用此模型",
            roomModelValue = "跟随剧场默认（Gemini 3.5 Flash Lite）",
            hostTitle = "主持人模型",
            hostDesc = "幕后调度、暗骰与状态结算逻辑推理",
            hostValue = "跟随默认主持人（DeepSeek V4.1）",
            narratorTitle = "旁白模型",
            narratorDesc = "仅负责环境描写、氛围转场与镜头推进",
            narratorValue = "跟随房间（Gemini 3.5 Flash Lite）",
            expanderTitle = "主角指令扩写模型",
            expanderDesc = "将简短意图扩写为符合剧场文风的正文",
            expanderValue = "跟随房间（Gemini 3.5 Flash Lite）",
        )
    }
}
