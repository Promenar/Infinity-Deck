package com.promenar.infinity.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`cross-device-sync-v1`
 *
 * 确认范围（对应方案 1A/2A/3A/4A/5A）：
 * 1. 「跨设备同步」主入口页：顶部「发送数据 | 扫码接收」分段切换、同内网 / 离线热点直连通道卡、
 *    复用现有 5 层模型与实时体量预检（上限 512 MB），底部全宽主行动按钮。
 * 2. 「等待对方扫码」亮码页：纯白静区高对比二维码、通道与倒计时胶囊、一键切换离线热点与取消按钮。
 * 3. 「双端配对确认」底抽屉：6 位等宽安全确认码、将替换分层与含密钥警示、保留未勾选层说明与存储预检。
 * 4. 「实时分块传输进度」与「无 GMS 扫码取景器」（同步在 360dp / 1.15x 浅色下核验窄屏防折行）。
 */

@Composable
private fun SyncProtoTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    }
}

@Composable
private fun SyncProtoTopBar(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = scheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun SyncStatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun SyncBadgePill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color = contentColor.copy(alpha = 0.24f),
    icon: ImageVector? = null,
    useMonospace: Boolean = false,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .border(0.6.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = if (useMonospace) InfinityMonospace else MaterialTheme.typography.labelSmall.fontFamily,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 确定性 21×21 矢量二维码（标准 3 定位符 + 时序线 + 数据点阵），确保在深色模式下依然有纯白静区高对比。 */
@Composable
private fun SyncProtoQrGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cells = 21
        val cellSize = size.width / cells
        fun isFinder(r: Int, c: Int, top: Int, left: Int): Boolean? {
            val dr = r - top
            val dc = c - left
            if (dr !in 0..6 || dc !in 0..6) return null
            if (dr == 0 || dr == 6 || dc == 0 || dc == 6) return true
            if (dr in 2..4 && dc in 2..4) return true
            return false
        }
        for (r in 0 until cells) {
            for (c in 0 until cells) {
                val finder = isFinder(r, c, 0, 0)
                    ?: isFinder(r, c, 0, cells - 7)
                    ?: isFinder(r, c, cells - 7, 0)
                val dark = when {
                    finder != null -> finder
                    (r == 7 && c <= 7) || (c == 7 && r <= 7) -> false
                    (r == 7 && c >= cells - 8) || (c == cells - 8 && r <= 7) -> false
                    (r == cells - 8 && c <= 7) || (c == 7 && r >= cells - 8) -> false
                    r == 6 -> c % 2 == 0
                    c == 6 -> r % 2 == 0
                    else -> ((r * 31 + c * 17 + (r xor c) * 13) % 5) in setOf(0, 2, 3)
                }
                if (dark) {
                    drawRect(
                        color = Color(0xFF0E1014),
                        topLeft = Offset(c * cellSize, r * cellSize),
                        size = Size(cellSize + 0.6f, cellSize + 0.6f),
                    )
                }
            }
        }
    }
}

private enum class ProtoSyncRole { SEND, RECEIVE }
private enum class ProtoSyncTransport { LAN, HOTSPOT }

@Composable
private fun ProtoSendHubScreen() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .padding(bottom = 20.dp),
    ) {
        SyncProtoTopBar(title = "跨设备同步")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(
                        value = ProtoSyncRole.SEND,
                        label = "发送数据",
                        leading = {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    ),
                    InfinitySegment(
                        value = ProtoSyncRole.RECEIVE,
                        label = "扫码接收",
                        leading = {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    ),
                ),
                selected = ProtoSyncRole.SEND,
                onSelect = {},
                fillWidth = true,
            )

            InfinitySettingsSection(
                title = "连接方式",
                footer = "同内网优先，无共用 Wi-Fi 时切离线热点",
                bottomSpacing = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment(
                                value = ProtoSyncTransport.LAN,
                                label = "同内网直连",
                                leading = {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                            InfinitySegment(
                                value = ProtoSyncTransport.HOTSPOT,
                                label = "离线热点直连",
                                leading = {
                                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                        ),
                        selected = ProtoSyncTransport.LAN,
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SyncStatusDot(color = domain.success)
                    Text(
                        text = "已连接 Wi-Fi · Studio-5G",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    SyncBadgePill(
                        text = "192.168.31.108",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurfaceVariant,
                        borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                        useMonospace = true,
                    )
                }
            }

            InfinitySettingsSection(
                title = "同步范围",
                trailingHeader = "预计 48.6 MB / 512 MB",
                footer = "仅替换勾选层，未勾选层与本机状态保持不变",
                bottomSpacing = 0.dp,
            ) {
                ProvideUniformRowHeight(twoLine = true) {
                    InfinitySettingsRowLayout(
                        title = "核心配置与资产",
                        subtitleSegments = listOf("12.4 MB", "始终包含", "模型、智能体、角色与技能"),
                        subtitleMaxLines = 1,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "始终包含",
                            tint = scheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        title = "知识库",
                        subtitleSegments = listOf("18.2 MB", "资料文档、标签、图谱与向量"),
                        subtitleMaxLines = 1,
                    ) {
                        Switch(checked = true, onCheckedChange = null)
                    }
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        title = "会话与剧场",
                        subtitleSegments = listOf("18.0 MB", "对话记录、剧场进度与状态板"),
                        subtitleMaxLines = 1,
                    ) {
                        Switch(checked = true, onCheckedChange = null)
                    }
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        title = "工作区文件",
                        subtitleSegments = listOf("146.5 MB", "会话与工作区实体文件"),
                        subtitleMaxLines = 1,
                    ) {
                        Switch(checked = false, onCheckedChange = null)
                    }
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        title = "API 密钥与凭据",
                        subtitleSegments = listOf("提供商密钥、SSH 私钥与钥匙串"),
                        subtitleMaxLines = 1,
                    ) {
                        Switch(checked = false, onCheckedChange = null)
                    }
                }
            }

            InfinityButton(
                text = "生成同步二维码",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.QrCode2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProtoQrWaitingCard() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
            shape = InfinityShapeTokens.Large,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SyncBadgePill(
                        text = "同内网直连 · Studio-5G",
                        containerColor = domain.success.copy(alpha = 0.14f),
                        contentColor = domain.success,
                        icon = Icons.Rounded.Wifi,
                    )
                    SyncBadgePill(
                        text = "04:32 后过期",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurfaceVariant,
                        borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                        useMonospace = true,
                    )
                }

                // 强制纯白静区容器，保证深色主题下相机快速对焦识别
                Box(
                    modifier = Modifier
                        .size(204.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(InfinityPureWhite)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SyncProtoQrGraphic(modifier = Modifier.fillMaxSize())
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "本次发送：核心、知识库、会话 · 约 48.6 MB",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "在目标机「跨设备同步 → 扫码接收」中扫描此码",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfinityButton(
                text = "切离线热点",
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.WifiTethering,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "取消同步",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.Close,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoPairConfirmSheetCard() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 顶部拖拽把手示意
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.28f)),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "确认接收数据",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "来自 OPPO Find N5 · 离线热点（TLS 1.3）",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 6 位安全确认码主视觉卡
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .border(0.6.dp, scheme.primary.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .padding(vertical = 14.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "请与发送端核对安全确认码",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "482 917",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                )
            }

            // 覆盖范围与保留边界
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "将替换本机以下分层（共 48.6 MB）",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SyncBadgePill(
                        text = "核心配置 12.4 MB",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SyncBadgePill(
                        text = "知识库 18.2 MB",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SyncBadgePill(
                        text = "会话与剧场 18.0 MB",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SyncBadgePill(
                        text = "含 API 密钥与凭据",
                        containerColor = domain.warning.copy(alpha = 0.16f),
                        contentColor = domain.warning,
                        icon = Icons.Rounded.Shield,
                    )
                }
                InfinityGroupDivider(startInset = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "保留不变：工作区文件 · 可用空间 42.8 GB",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = "拒绝",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Large,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "确认接收",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.Check,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }
}

private enum class ProtoStepStatus { DONE, ACTIVE, PENDING }

@Composable
private fun ProtoTransferStepRow(
    text: String,
    status: ProtoStepStatus,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (status) {
            ProtoStepStatus.DONE -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "已完成",
                tint = domain.success,
                modifier = Modifier.size(16.dp),
            )
            ProtoStepStatus.ACTIVE -> Box(
                modifier = Modifier
                    .size(16.dp)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
            ProtoStepStatus.PENDING -> Box(
                modifier = Modifier
                    .size(16.dp)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .border(1.2.dp, scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (status == ProtoStepStatus.ACTIVE) FontWeight.Medium else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
            color = when (status) {
                ProtoStepStatus.ACTIVE -> scheme.onSurface
                ProtoStepStatus.DONE -> scheme.onSurfaceVariant
                ProtoStepStatus.PENDING -> scheme.onSurfaceVariant.copy(alpha = 0.65f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoTransferProgressCard() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
            shape = InfinityShapeTokens.Large,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "OPPO Find N5",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "同步至",
                            tint = scheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "本机",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary,
                            maxLines = 1,
                        )
                    }
                    SyncBadgePill(
                        text = "离线热点 · TLS",
                        containerColor = domain.success.copy(alpha = 0.14f),
                        contentColor = domain.success,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = "68%",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = InfinityMonospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                        )
                        Text(
                            text = "第 9 / 13 块 · 已校验",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    InfinityLinearProgressIndicator(
                        progress = { 0.68f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoMetricColumn(label = "已确认", value = "33.1/48.6 MB", modifier = Modifier.weight(1.3f))
                    ProtoMetricColumn(label = "速率", value = "24.8 MB/s", modifier = Modifier.weight(1.0f))
                    ProtoMetricColumn(label = "剩余", value = "约 1 秒", modifier = Modifier.weight(0.75f))
                }

                InfinityGroupDivider(startInset = 0.dp)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProtoTransferStepRow("建立加密通道并核对安全码", ProtoStepStatus.DONE)
                    ProtoTransferStepRow("分块流式传输与 SHA-256 校验", ProtoStepStatus.ACTIVE)
                    ProtoTransferStepRow("暂存恢复包并校验完整性", ProtoStepStatus.PENDING)
                    ProtoTransferStepRow("重启应用并原子生效", ProtoStepStatus.PENDING)
                }
            }
        }

        Text(
            text = "切换后台自动保活，断连后支持断点续传",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        InfinityButton(
            text = "取消传输",
            onClick = {},
            variant = InfinityButtonVariant.DestructiveSurface,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.Close,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProtoScannerCard() {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 相机取景框区域（始终深色背景，四枚精密 L 形取景角标 + 中央扫光线）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .background(Color(0xFF0B0D12)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(168.dp)) {
                    val corner = 24.dp.toPx()
                    val stroke = 3.dp.toPx()
                    // 左上
                    drawLine(primary, Offset(0f, 0f), Offset(corner, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(primary, Offset(0f, 0f), Offset(0f, corner), strokeWidth = stroke, cap = StrokeCap.Round)
                    // 右上
                    drawLine(primary, Offset(size.width - corner, 0f), Offset(size.width, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(primary, Offset(size.width, 0f), Offset(size.width, corner), strokeWidth = stroke, cap = StrokeCap.Round)
                    // 左下
                    drawLine(primary, Offset(0f, size.height - corner), Offset(0f, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(primary, Offset(0f, size.height), Offset(corner, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    // 右下
                    drawLine(primary, Offset(size.width, size.height - corner), Offset(size.width, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(primary, Offset(size.width - corner, size.height), Offset(size.width, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    // 扫光中线
                    drawLine(
                        color = primary.copy(alpha = 0.65f),
                        start = Offset(10.dp.toPx(), size.height * 0.46f),
                        end = Offset(size.width - 10.dp.toPx(), size.height * 0.46f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.Rounded.FlashlightOn,
                        contentDescription = "开启手电筒",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "扫描发送端二维码",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "免输密码，扫描后自动建链并核对安全码",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(name = "1. 主入口与发送配置（深色 411dp）", showBackground = true, widthDp = 411, heightDp = 960)
@Composable
fun CrossDeviceSyncHubDarkPreview() {
    SyncProtoTheme(dark = true) {
        ProtoSendHubScreen()
    }
}

@Preview(name = "2. 亮码等待与双端确认抽屉（深色 411dp）", showBackground = true, widthDp = 411, heightDp = 1140)
@Composable
fun CrossDeviceSyncQrAndConfirmDarkPreview() {
    SyncProtoTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SyncProtoTopBar(
                title = "等待对方扫码",
                trailing = {
                    InfinityButton(
                        text = "刷新",
                        onClick = {},
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                },
            )
            ProtoQrWaitingCard()
            ProtoPairConfirmSheetCard()
        }
    }
}

@Preview(name = "3. 传输进度与扫码取景（浅色窄屏 360dp 1.15x）", showBackground = true, widthDp = 360, heightDp = 1040, fontScale = 1.15f)
@Composable
fun CrossDeviceSyncTransferAndScanLightNarrowPreview() {
    SyncProtoTheme(dark = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SyncProtoTopBar(title = "正在同步")
            ProtoTransferProgressCard()
            ProtoScannerCard()
        }
    }
}
