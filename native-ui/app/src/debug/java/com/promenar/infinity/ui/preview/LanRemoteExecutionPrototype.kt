package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ApprovalCard
import com.promenar.infinity.ui.chat.ApprovalDisplayCall
import com.promenar.infinity.ui.chat.ApprovalPreview
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 内网实时交互端与执行端高保真隔离原型 · lan-remote-execution-v1.2
//
// 确认范围：
// 1. 手机端输入浮岛零新增按钮（+0dp 宽、+0dp 高），将「执行端」并入既有盾牌按钮（ExecutionModeButton）弹出的
//    InfinityDropdownMenu 上半段，下半段保持「审批模式」（直接遥控当前执行端）；无在线远端时上半段自动隐藏；
// 2. 切到远端执行端（如 MacBook Pro）后：
//    - 盾牌按钮右下角挂微型主色远端徽标点，与右上角限时免审批点错位；
//    - 顶栏状态行既有 RunMode 槽位同步变为「MacBook Pro · Nexara · main」，点按同样原地切换执行端；
//    - 右上角 ⋮ 菜单顶部保留「执行端 · MacBook Pro」统一兜底入口（覆盖关闭工具的纯对话会话）；
// 3. 手机切后台回连重连态复用顶栏状态行与运行坞，不外挂额外横幅撑高布局（+0px 稳定）；
// 4. 桌面端局域网同步设置页新增「允许已配对设备远端执行」（默认开启）与「插电时息屏待命」开关，单设备卡片
//    保留独立远端执行开关，零散落解释脚注、严格单行文案。
// =================================================================================================

private fun remoteExecProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun RemoteExecProtoHost(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(preferences = remoteExecProtoPrefs(dark)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoChatTopBar(
    title: String,
    hostLabel: String,
    workspaceLabel: String,
    gitBranch: String,
    remoteActive: Boolean,
    reconnecting: Boolean = false,
    overflowHighlighted: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val hostTint = when {
        reconnecting -> domain.warning
        remoteActive -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (remoteActive) Icons.Rounded.LaptopMac else Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = hostTint,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (reconnecting) "$hostLabel · 重连中…" else hostLabel,
                        style = InfinityTypography.labelMedium.copy(fontWeight = if (remoteActive) FontWeight.Medium else FontWeight.Normal),
                        color = hostTint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "·",
                        style = InfinityTypography.labelMedium,
                        color = scheme.outline,
                    )
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = workspaceLabel,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!reconnecting) {
                        Text(
                            text = "·",
                            style = InfinityTypography.labelMedium,
                            color = scheme.outline,
                        )
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = gitBranch,
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (overflowHighlighted) scheme.surfaceContainerHigh else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        HorizontalDivider(
            thickness = 0.75.dp,
            color = scheme.outlineVariant.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun ProtoHandoffDivider(label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = 0.55f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Devices,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = InfinityTypography.labelSmall.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.84f),
                maxLines = 1,
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun ProtoUserBubble(text: String) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .widthIn(max = 276.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ProtoLiveTerminalStepCard(
    command: String,
    outputTail: String,
    hostTag: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = command,
                    style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(domain.success),
                )
                Text(
                    text = hostTag,
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerLowest)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = outputTail,
                    style = InfinityTypography.bodySmall.copy(
                        fontFamily = InfinityMonospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// 删除多余的手绘占位审批卡，正式实现与原型统一复用现有 ApprovalCard 组件。

@Composable
private fun ProtoComposerIsland(
    placeholder: String,
    modelLabel: String,
    remoteActive: Boolean,
    shieldHighlighted: Boolean = false,
    pendingApprovalCount: Int = 0,
    runDockLabel: String? = null,
    runDockWarning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDark = scheme.background.red < 0.2f
    val islandSurface = if (isDark) scheme.surfaceContainer else InfinityPureWhite
    val islandBorder = if (isDark) scheme.outlineVariant.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.7f)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = islandSurface,
        border = BorderStroke(0.75.dp, islandBorder),
        shadowElevation = if (isDark) 4.dp else 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (runDockLabel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (runDockWarning) domain.warning else scheme.primary),
                    )
                    Text(
                        text = runDockLabel,
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (runDockWarning) domain.warning else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    thickness = 0.5.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.35f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .padding(horizontal = 13.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // 工具行：严格保持原有 5 个槽位，零新增按钮，不挤压窄屏模型名
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // + 附件按钮 (40dp)
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                // 盾牌按钮 ExecutionModeButton (40dp)：远端执行态在右下角带精致主色微标，待审批时仍优先显示警示数字盾牌
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (shieldHighlighted) scheme.surfaceContainerHigh else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pendingApprovalCount > 0) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = domain.warning,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = pendingApprovalCount.toString(),
                                style = InfinityTypography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = domain.onWarning,
                                modifier = Modifier.offset(y = (-1).dp),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.GppGood,
                            contentDescription = null,
                            tint = if (remoteActive) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        if (remoteActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-7).dp, y = (-7).dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(islandSurface)
                                    .padding(1.dp)
                                    .clip(CircleShape)
                                    .background(domain.success),
                            )
                        }
                    }
                }
                // 模型选择器 + 紧凑思考灯泡 (weight 1f)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .height(32.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = modelLabel,
                                style = InfinityTypography.labelMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Lightbulb,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                // Token 环 (40dp)
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val track = scheme.outlineVariant.copy(alpha = 0.45f)
                    val progress = scheme.primary
                    Canvas(modifier = Modifier.size(20.dp)) {
                        drawArc(
                            color = track,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = progress,
                            startAngle = -90f,
                            sweepAngle = 115f,
                            useCenter = false,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                // 发送键 (40dp)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoShieldCombinedMenu(
    selectedRemote: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDark = scheme.background.red < 0.2f
    val menuContainer = if (isDark) InfinityObsidianMenuContainer else InfinityPureWhite
    val menuEdge = scheme.outlineVariant.copy(alpha = if (isDark) 0.5f else 0.75f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = menuContainer,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, menuEdge),
        shadowElevation = if (isDark) 12.dp else 6.dp,
        modifier = modifier.width(248.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
                text = "执行端",
                style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (!selectedRemote) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "本机",
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Android Linux",
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                selected = !selectedRemote,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )
            InfinityMenuItem(
                leadingIcon = {
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.LaptopMac,
                            contentDescription = null,
                            tint = if (selectedRemote) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(menuContainer)
                                .padding(1.dp)
                                .clip(CircleShape)
                                .background(domain.success),
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "MacBook Pro",
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "macOS · 在线",
                            style = InfinityTypography.bodySmall,
                            color = domain.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                selected = selectedRemote,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                thickness = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.45f),
            )

            Text(
                text = "审批模式",
                style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.GppGood,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "工作区",
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "工作区内自动执行",
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                selected = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.GppMaybe,
                        contentDescription = null,
                        tint = scheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "完全访问",
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "免审批执行全部工具",
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                selected = false,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )
        }
    }
}

@Composable
private fun ProtoOverflowMenuWithHostEntry(
    hostLabel: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.red < 0.2f
    val menuContainer = if (isDark) InfinityObsidianMenuContainer else InfinityPureWhite
    val menuEdge = scheme.outlineVariant.copy(alpha = if (isDark) 0.5f else 0.75f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = menuContainer,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, menuEdge),
        shadowElevation = if (isDark) 12.dp else 6.dp,
        modifier = modifier.width(228.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.LaptopMac,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = {
                    Text(
                        text = "执行端",
                        style = InfinityTypography.labelLarge,
                        maxLines = 1,
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = hostLabel,
                            style = InfinityTypography.labelMedium,
                            color = scheme.primary,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                thickness = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.4f),
            )
            val topItems = listOf(
                Icons.Rounded.Tune to "会话设置",
                Icons.Rounded.Psychology to "会话提示词",
                Icons.Rounded.CleaningServices to "清空历史",
            )
            topItems.forEach { (icon, label) ->
                InfinityMenuItem(
                    leadingIcon = {
                        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    },
                    text = { Text(label, style = InfinityTypography.labelLarge) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.focusProperties { canFocus = false },
                    onClick = {},
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                thickness = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.35f),
            )
            val bottomItems = listOf(
                Icons.Rounded.Edit to "重命名",
                Icons.Rounded.IosShare to "导出会话",
            )
            bottomItems.forEach { (icon, label) ->
                InfinityMenuItem(
                    leadingIcon = {
                        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    },
                    text = { Text(label, style = InfinityTypography.labelLarge) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.focusProperties { canFocus = false },
                    onClick = {},
                )
            }
            InfinityMenuItem(
                leadingIcon = {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = scheme.error, modifier = Modifier.size(20.dp))
                },
                text = { Text("删除会话", style = InfinityTypography.labelLarge, color = scheme.error) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.focusProperties { canFocus = false },
                onClick = {},
            )
        }
    }
}

@Composable
private fun MobileShieldMenuScene(dark: Boolean) {
    RemoteExecProtoHost(dark = dark) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProtoChatTopBar(
                    title = "重构内网远程执行协议",
                    hostLabel = "MacBook Pro",
                    workspaceLabel = "Nexara",
                    gitBranch = "main",
                    remoteActive = true,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProtoUserBubble("先帮我检查一下当前仓库的分支状态，再把测试跑一遍。")
                    ProtoHandoffDivider("Android Linux → MacBook Pro")
                    ProtoLiveTerminalStepCard(
                        command = "./gradlew :shared:testAndroidHostTest",
                        outputTail = "> Task :shared:compileAndroidHostTestKotlin UP-TO-DATE\n> Task :shared:testAndroidHostTest\n  RealtimeSyncExecutionLeaseTest PASSED (12/12)\n  正在汇总剩余用例…",
                        hostTag = "MacBook Pro",
                    )
                    Text(
                        text = "分支干净，单测还在跑，目前核心用例已通过 12 条。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    ProtoComposerIsland(
                        placeholder = "输入消息…",
                        modelLabel = "Gemma-4-26B",
                        remoteActive = true,
                        shieldHighlighted = true,
                    )
                }
            }
            // 紧贴盾牌按钮上缘向上展开的统一执行端+审批模式菜单（与盾牌左缘 60dp 对齐，4dp 贴合零脱节）
            ProtoShieldCombinedMenu(
                selectedRemote = true,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 60.dp, bottom = 64.dp),
            )
        }
    }
}

@Composable
private fun MobileOverflowAndReconnectScene(dark: Boolean) {
    RemoteExecProtoHost(dark = dark) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProtoChatTopBar(
                    title = "分析本地日志并生成补丁",
                    hostLabel = "MacBook Pro",
                    workspaceLabel = "Nexara",
                    gitBranch = "main",
                    remoteActive = true,
                    reconnecting = false,
                    overflowHighlighted = true,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "补丁已生成，接下来检查应用结果并跑一遍单测：",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ApprovalCard(
                        toolName = "shell_exec",
                        description = "",
                        calls = listOf(
                            ApprovalDisplayCall(
                                name = "shell_exec",
                                argumentsSummary = "git apply --check /tmp/patch.diff && ./gradlew :shared:test",
                                riskLabel = "命令执行",
                                executionTarget = "MacBook Pro · Nexara",
                                timedGrantLabel = "终端命令",
                                preview = ApprovalPreview.Preview(
                                    action = ApprovalPreview.Action.SCRIPT,
                                    target = "",
                                    detail = "git apply --check /tmp/patch.diff && ./gradlew :shared:test",
                                    commandRunsInWorkspace = true,
                                ),
                            ),
                        ),
                        onApprove = {},
                        onDecline = {},
                        onApproveTimed = {},
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    ProtoComposerIsland(
                        placeholder = "输入消息…",
                        modelLabel = "Claude Sonnet 4",
                        remoteActive = true,
                        pendingApprovalCount = 1,
                        runDockLabel = "等待批准 · MacBook Pro",
                        runDockWarning = true,
                    )
                }
            }
            // 紧贴右上角 ⋮ 按钮下缘展开的兜底菜单（覆盖纯对话无盾牌场景）
            ProtoOverflowMenuWithHostEntry(
                hostLabel = "MacBook Pro",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 12.dp),
            )
        }
    }
}

@Composable
private fun DesktopSettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    iconTint: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {},
            modifier = Modifier.focusProperties { canFocus = false },
        )
    }
}

@Composable
private fun DesktopLanSyncRemoteExecSettingsScene(dark: Boolean) {
    RemoteExecProtoHost(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "跨设备同步",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )

            // 顶部局域网实时同步主状态卡片（与现有 RealtimeStatusBannerCard 风格一致）
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f), InfinityShapeTokens.Large),
                shape = InfinityShapeTokens.Large,
                colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(domain.success.copy(alpha = 0.13f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = domain.success,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(domain.success),
                                )
                                Text(
                                    text = "局域网实时同步已开启",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                            }
                            InfinityMetaLine(
                                segments = listOf("本机：MacBook Pro", "仅物理局域网"),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Switch(
                            checked = true,
                            onCheckedChange = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                        )
                    }

                    InfinityGroupDivider(startInset = 0.dp)

                    DesktopSettingSwitchRow(
                        icon = Icons.Rounded.Key,
                        title = "密钥同步",
                        subtitle = "已配对设备间同步提供商密钥",
                        checked = true,
                        iconTint = scheme.primary,
                    )

                    InfinityGroupDivider(startInset = 0.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "录音同步",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = "同步逐字稿、整理稿与音频",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "文字与音频",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    InfinityGroupDivider(startInset = 0.dp)

                    DesktopSettingSwitchRow(
                        icon = Icons.Rounded.Devices,
                        title = "允许已配对设备远端执行",
                        subtitle = "允许同内网设备委派运行",
                        checked = true,
                        iconTint = scheme.primary,
                    )

                    InfinityGroupDivider(startInset = 0.dp)

                    DesktopSettingSwitchRow(
                        icon = Icons.Rounded.Bolt,
                        title = "插电时息屏待命",
                        subtitle = "接通电源时阻止空闲休眠",
                        checked = true,
                        iconTint = scheme.primary,
                    )
                }
            }

            // 已配对设备分组标题
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已配对设备（1）",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.primary,
                )
                Text(
                    text = "同内网自动连接",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            // 已配对设备卡片（与现有 RealtimePairedPeerCard 风格一致，补充单设备远端执行开关）
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f), InfinityShapeTokens.Large),
                shape = InfinityShapeTokens.Large,
                colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "OPPO Find N5",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(domain.success.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "在线",
                                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = domain.success,
                                    )
                                }
                            }
                            InfinityMetaLine(
                                segments = listOf("Android", "刚刚同步"),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfinityButton(
                            text = "立即同步",
                            onClick = {},
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Sync,
                            modifier = Modifier.focusProperties { canFocus = false },
                        )
                        InfinityButton(
                            text = "暂停",
                            onClick = {},
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Pause,
                            modifier = Modifier.focusProperties { canFocus = false },
                        )
                        Spacer(Modifier.weight(1f))
                        InfinityButton(
                            text = "解绑",
                            onClick = {},
                            variant = InfinityButtonVariant.DestructiveSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.LinkOff,
                            modifier = Modifier.focusProperties { canFocus = false },
                        )
                    }

                    InfinityGroupDivider(startInset = 0.dp)

                    DesktopSettingSwitchRow(
                        icon = Icons.Rounded.Key,
                        title = "密钥同步",
                        subtitle = "与该设备互同步密钥",
                        checked = true,
                        iconTint = scheme.primary,
                    )

                    InfinityGroupDivider(startInset = 0.dp)

                    DesktopSettingSwitchRow(
                        icon = Icons.Rounded.Terminal,
                        title = "允许远端执行",
                        subtitle = "可委派本机运行会话",
                        checked = true,
                        iconTint = scheme.primary,
                    )
                }
            }
        }
    }
}

@Preview(name = "1. 手机窄屏 · 盾牌菜单集成执行端（深色）", widthDp = 360, heightDp = 780)
@Composable
fun Preview1_MobileShieldMenu_Dark() {
    MobileShieldMenuScene(dark = true)
}

@Preview(name = "2. 手机窄屏 · 顶栏兜底入口与远端审批（深色）", widthDp = 360, heightDp = 880, locale = "zh-rCN")
@Composable
fun Preview2_MobileOverflowAndReconnect_Dark() {
    MobileOverflowAndReconnectScene(dark = true)
}

@Preview(name = "3. 手机窄屏 · 盾牌菜单集成执行端（浅色）", widthDp = 360, heightDp = 780)
@Composable
fun Preview3_MobileShieldMenu_Light() {
    MobileShieldMenuScene(dark = false)
}

@Preview(name = "4. 桌面端 · 局域网同步远端执行与待命设置", widthDp = 640, heightDp = 800)
@Composable
fun Preview4_DesktopLanSyncSettings_Dark() {
    DesktopLanSyncRemoteExecSettingsScene(dark = true)
}
