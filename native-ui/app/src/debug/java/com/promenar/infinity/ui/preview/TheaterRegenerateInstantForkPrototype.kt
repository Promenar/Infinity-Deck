package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 剧场「重发 / 重新生成即时切入分叉前视图 + 状态面板同步回退」高保真原型（theater-regenerate-instant-fork-v1）：
 * 1) 重生成前（旧分支 1/1）：时间线包含苏晚旧回复与旧旁白，右侧状态面板反映旧分支后续结算后的状态（06:43、体力 95/100）；
 * 2) 点按「重新生成」瞬间：旧回复与后续旧旁白即刻收起淡出，右侧状态面板同步回退至分叉点前（06:41、体力 100/100，与后端新分支生成基准完全一致），苏晚新流式气泡在分叉点正下方原位生长；若中途停止或报错，时间线与状态板原样恢复旧分支；
 * 3) 定稿落库后（新分支 2/2）：流式气泡原位承接新回复并带出 < 2 / 2 > 步进器，状态面板随新分支结算平滑更新，全程无整屏跳变。
 */
private enum class ForkRegenStage {
    BEFORE_REGENERATE,
    INSTANT_PRE_FORK_STREAMING,
    COMMITTED_NEW_BRANCH,
}

@Composable
private fun RegenForkThemeWrapper(
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
            colorSource = InfinityColorSource.INFINITY,
            primaryColor = InfinityDefaultPrimaryColor,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            content()
        }
    }
}

@Composable
private fun RegenForkPrototypeCanvas(
    stage: ForkRegenStage,
    stageBadge: String,
    stageCaption: String,
) {
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val textPrimary = scheme.onSurface
    val textSecondary = scheme.onSurfaceVariant
    val textMuted = scheme.onSurfaceVariant.copy(alpha = 0.72f)
    val isStreaming = stage == ForkRegenStage.INSTANT_PRE_FORK_STREAMING
    val stateTime = when (stage) {
        ForkRegenStage.BEFORE_REGENERATE -> "T-7 天 06:43"
        ForkRegenStage.INSTANT_PRE_FORK_STREAMING -> "T-7 天 06:41"
        ForkRegenStage.COMMITTED_NEW_BRANCH -> "T-7 天 06:42"
    }
    val stateStamina = when (stage) {
        ForkRegenStage.BEFORE_REGENERATE -> 95
        ForkRegenStage.INSTANT_PRE_FORK_STREAMING -> 100
        ForkRegenStage.COMMITTED_NEW_BRANCH -> 98
    }
    val stateTag = when (stage) {
        ForkRegenStage.BEFORE_REGENERATE -> "旧分支当前状态"
        ForkRegenStage.INSTANT_PRE_FORK_STREAMING -> "已回退至分叉前基准"
        ForkRegenStage.COMMITTED_NEW_BRANCH -> "新分支结算状态"
    }
    val stateNote = when (stage) {
        ForkRegenStage.BEFORE_REGENERATE -> "十六号换班已提交"
        ForkRegenStage.INSTANT_PRE_FORK_STREAMING -> "在 602 屋内，拎着关东煮"
        ForkRegenStage.COMMITTED_NEW_BRANCH -> "答应留出十六号档期"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .padding(16.dp),
    ) {
        // 阶段标识横条（仅原型导览）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isStreaming) scheme.primary.copy(alpha = 0.16f) else palette.card,
                border = BorderStroke(
                    0.5.dp,
                    if (isStreaming) scheme.primary.copy(alpha = 0.45f) else palette.hairline,
                ),
            ) {
                Text(
                    text = stageBadge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isStreaming) scheme.primary else textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            Text(
                text = stageCaption,
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 主双栏：左侧剧场时间线 + 右侧状态面板
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 左侧舞台区
            Surface(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(20.dp),
                color = palette.canvas,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    // 保留的共享分叉父消息（玩家私聊）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(bottom = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = "仅 陈默、苏晚",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textMuted,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.chip,
                            ) {
                                Text(
                                    text = "“小晚，16号请一天假吧，在家哪儿都别去，我给你准备了一个惊喜，听话”",
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    when (stage) {
                        ForkRegenStage.BEFORE_REGENERATE -> {
                            PrototypeSuWanRow(
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                textMuted = textMuted,
                                body = "“16号？那天我是夜班接白班啊。陈默，你上次准备惊喜是一盒医用纱布。”",
                                timeLabel = "11:12",
                                branchLabel = null,
                                highlightRefresh = true,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PrototypeNarratorRow(
                                palette = palette,
                                textSecondary = textSecondary,
                                textMuted = textMuted,
                                body = "六点四十三分。门轴还保持着半开的角度，十二月日历上十六号那一栏已记下换班备注……",
                                dimmedHint = "旧分支后续消息（点重生成后即刻收起）",
                            )
                        }

                        ForkRegenStage.INSTANT_PRE_FORK_STREAMING -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TheaterActorAvatar(
                                    name = "苏晚",
                                    avatarPath = null,
                                    avatarColor = "#7A5AF8",
                                    seed = "suwan",
                                    isGm = false,
                                    size = 24.dp,
                                )
                                Text(
                                    text = "苏晚",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = textPrimary,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "仅 陈默、苏晚",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textMuted,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "“16号？我那天连轴啊……你让我请假？欸，陈默，你这语气怎么跟宣布手术成功一样……”",
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                                color = textPrimary,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = scheme.primary.copy(alpha = 0.12f),
                                border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.30f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "新分支原位流式生成中 · 停止或失败将恢复原分支",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.primary,
                                    )
                                }
                            }
                        }

                        ForkRegenStage.COMMITTED_NEW_BRANCH -> {
                            PrototypeSuWanRow(
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                textMuted = textMuted,
                                body = "“16号？我那天连轴啊……你让我请假？欸，陈默，你这语气怎么跟宣布手术成功一样。行，我先信你一次。”",
                                timeLabel = "12:23",
                                branchLabel = "2 / 2",
                                highlightRefresh = false,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PrototypeNarratorRow(
                                palette = palette,
                                textSecondary = textSecondary,
                                textMuted = textMuted,
                                body = "六点四十二分。关东煮的热气在玄关散开，苏晚手背仍停在额头，屋内冷气未散……",
                                dimmedHint = null,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 底部输入浮岛简化对照（展示 RunDock 运行态）
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = palette.card,
                        border = BorderStroke(
                            0.5.dp,
                            if (isStreaming) scheme.primary.copy(alpha = 0.35f) else palette.hairline,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isStreaming) "苏晚 发言中 · 0:04" else "对 苏晚 私聊…",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isStreaming) scheme.primary else textMuted,
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isStreaming) scheme.primary else palette.hairline,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isStreaming) Icons.Rounded.Stop else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (isStreaming) scheme.onPrimary else textMuted,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 右侧状态面板区（同步跟随分叉前 / 新分支状态）
            Surface(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(20.dp),
                color = palette.card,
                border = BorderStroke(
                    0.5.dp,
                    if (isStreaming) scheme.primary.copy(alpha = 0.38f) else palette.hairline,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "状态面板",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isStreaming) scheme.primary.copy(alpha = 0.14f) else palette.canvas,
                            border = BorderStroke(0.5.dp, palette.hairline),
                        ) {
                            Text(
                                text = stateTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isStreaming) scheme.primary else textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    // 世界公开卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.canvas,
                        border = BorderStroke(0.5.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "世界公开",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textSecondary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("倒计时", style = MaterialTheme.typography.bodySmall, color = textMuted)
                                Text(
                                    text = stateTime,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isStreaming) scheme.primary else textPrimary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("地点", style = MaterialTheme.typography.bodySmall, color = textMuted)
                                Text("城东老小区·602", style = MaterialTheme.typography.bodySmall, color = textPrimary)
                            }
                        }
                    }

                    // 主角面板卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.canvas,
                        border = BorderStroke(0.5.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "主角面板（陈默）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textPrimary,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("体力", style = MaterialTheme.typography.bodySmall, color = textMuted)
                                    Text(
                                        text = "$stateStamina / 100",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isStreaming) scheme.primary else textPrimary,
                                    )
                                }
                                InfinityLinearProgressIndicator(
                                    progress = { stateStamina / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp),
                                    color = scheme.primary,
                                    trackColor = palette.hairline,
                                )
                            }
                        }
                    }

                    // 苏晚角色卡
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.canvas,
                        border = BorderStroke(0.5.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TheaterActorAvatar(
                                    name = "苏晚",
                                    avatarPath = null,
                                    avatarColor = "#7A5AF8",
                                    seed = "suwan",
                                    isGm = false,
                                    size = 18.dp,
                                )
                                Text(
                                    text = "苏晚",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textPrimary,
                                )
                            }
                            Text(
                                text = "当前状态：$stateNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isStreaming) scheme.primary else textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrototypeSuWanRow(
    textPrimary: Color,
    textSecondary: Color,
    textMuted: Color,
    body: String,
    timeLabel: String,
    branchLabel: String?,
    highlightRefresh: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TheaterActorAvatar(
                name = "苏晚",
                avatarPath = null,
                avatarColor = "#7A5AF8",
                seed = "suwan",
                isGm = false,
                size = 24.dp,
            )
            Text(
                text = "苏晚",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = textPrimary,
            )
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = textMuted,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "仅 陈默、苏晚",
                style = MaterialTheme.typography.labelSmall,
                color = textMuted,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = textMuted, modifier = Modifier.size(15.dp))
                Icon(Icons.Rounded.VolumeUp, null, tint = textMuted, modifier = Modifier.size(15.dp))
                Surface(
                    shape = CircleShape,
                    color = if (highlightRefresh) scheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                    border = if (highlightRefresh) BorderStroke(1.dp, scheme.primary.copy(alpha = 0.5f)) else null,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "重新生成",
                        tint = if (highlightRefresh) scheme.primary else textMuted,
                        modifier = Modifier
                            .padding(if (highlightRefresh) 4.dp else 0.dp)
                            .size(15.dp),
                    )
                }
                Icon(Icons.Rounded.MoreHoriz, null, tint = textMuted, modifier = Modifier.size(15.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = textMuted)
                if (branchLabel != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            null,
                            tint = textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = branchLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = textSecondary,
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            null,
                            tint = textMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrototypeNarratorRow(
    palette: TheaterObsidianPalette,
    textSecondary: Color,
    textMuted: Color,
    body: String,
    dimmedHint: String?,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(66.dp)
                .background(palette.hairline),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "旁白",
                    style = MaterialTheme.typography.labelMedium,
                    color = textMuted,
                )
                if (dimmedHint != null) {
                    Text(
                        text = dimmedHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = textMuted.copy(alpha = 0.7f),
                    )
                }
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(
    name = "1_重生成前_旧分支与旧状态",
    widthDp = 820,
    heightDp = 500,
    showBackground = true,
)
@Composable
fun TheaterRegenForkBeforePreview() {
    RegenForkThemeWrapper(dark = true) {
        RegenForkPrototypeCanvas(
            stage = ForkRegenStage.BEFORE_REGENERATE,
            stageBadge = "① 点按「重新生成」前",
            stageCaption = "当前在旧分支末尾；右侧状态面板含旧分支后续变更（06:43 · 体力 95）",
        )
    }
}

@Preview(
    name = "2_点按瞬间_立即切分叉前与原位流式",
    widthDp = 820,
    heightDp = 500,
    showBackground = true,
)
@Composable
fun TheaterRegenForkStreamingPreview() {
    RegenForkThemeWrapper(dark = true) {
        RegenForkPrototypeCanvas(
            stage = ForkRegenStage.INSTANT_PRE_FORK_STREAMING,
            stageBadge = "② 点按「重新生成」瞬间",
            stageCaption = "旧尾部即刻收起，新流式气泡原位生长，状态板同步回退至分叉前基准（06:41 · 体力 100）",
        )
    }
}

@Preview(
    name = "3_定稿落库_原位承接新分支2之2",
    widthDp = 820,
    heightDp = 500,
    showBackground = true,
)
@Composable
fun TheaterRegenForkCommittedPreview() {
    RegenForkThemeWrapper(dark = true) {
        RegenForkPrototypeCanvas(
            stage = ForkRegenStage.COMMITTED_NEW_BRANCH,
            stageBadge = "③ 生成定稿落库后",
            stageCaption = "流式原位定稿并带出 < 2 / 2 > 步进器，状态板平滑切换为新分支结果，全程零跳变",
        )
    }
}
