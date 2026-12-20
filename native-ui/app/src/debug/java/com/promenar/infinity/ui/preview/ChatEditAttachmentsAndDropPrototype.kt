package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 会话历史消息编辑添加附件 + 桌面端拖放浮层高保真原型 · chat-edit-attachments-v1
//
// 确认范围：
// 1. UserMessageInlineEditorCard 标题行尾新增「添加附件」轻量按钮（与标题同行、零额外行高、零散落脚注）：
//    - 移动端带 ExpandMore（⌄）紧贴锚点展开 2 项 InfinityDropdownMenu（添加图片 / 添加文档）；
//    - 桌面端无 ⌄ 箭头，单点直开统一文件选择器，并同步支持编辑框 ⌘V / 右键贴图与窗口拖放直达编辑卡；
//    - 导入处理态原地显示进度圈，禁止在半截状态误提交；
// 2. 桌面端拖放浮层两类新增语义态（复用 DesktopDropOverlay）：
//    - 编辑历史消息态拖放：「松开添加到正在编辑的消息」；
//    - 剧场房间拖入非角色卡普通图片：「当前剧场暂不支持直接附带普通图片」（不再误报 PNG 无角色卡文本块）。
// =================================================================================================

private fun editAttachProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun EditAttachProtoHost(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(preferences = editAttachProtoPrefs(dark)) {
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
private fun ProtoInlineEditCard(
    mobile: Boolean,
    showDropdownExpanded: Boolean = false,
    importing: Boolean = false,
    showAttachments: Boolean = true,
    subsequentUserTurns: Int = 2,
    text: String = "请结合这两张架构截图和接口说明，重新梳理桌面端拖放路由的修复方案。",
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDark = domain.isDark
    val menuContainer = if (isDark) InfinityObsidianMenuContainer else scheme.surfaceContainerLowest
    val menuEdge = if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.72f)

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = InfinityShapeTokens.ListGroup,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 标题行：左标题 + 右侧「添加附件」按钮（同行排布，零增高）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "编辑消息",
                            style = InfinityTypography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (importing) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.surfaceContainerLowest,
                            border = BorderStroke(0.55.dp, scheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityCircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "正在添加…",
                                    style = InfinityTypography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else {
                        InfinityButton(
                            text = "添加附件",
                            onClick = {},
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.AttachFile,
                            trailingIcon = if (mobile) Icons.Rounded.ExpandMore else null,
                        )
                    }
                }

                // 已有 + 新增附件统一横滑托盘（复用正式 92x64 缩略图与文档芯片）
                if (showAttachments) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProtoThumbTile(label = "原图 1", accent = false)
                        ProtoThumbTile(label = "新增截图", accent = true)
                        ProtoDocChip(name = "drop-routing-spec.md", meta = "14.2 KB")
                    }
                }

                // 文本编辑槽位
                Surface(
                    shape = InfinityShapeTokens.Field,
                    color = scheme.surfaceContainerLowest,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = text,
                            style = InfinityTypography.bodyLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 22.5.sp,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                }

                InfinityPillRow(
                    modifier = Modifier.fillMaxWidth(),
                    spacing = 8.dp,
                    stackedSpacing = 8.dp,
                    reverseWhenStacked = true,
                ) {
                    InfinityPillButton(
                        text = "取消",
                        onClick = {},
                        tone = InfinityPillTone.NEUTRAL,
                    )
                    if (subsequentUserTurns > 0) {
                        InfinityPillButton(
                            text = "分叉并生成",
                            onClick = {},
                            tone = InfinityPillTone.NEUTRAL,
                            icon = Icons.Rounded.ForkRight,
                            enabled = !importing,
                        )
                    }
                    InfinityPillButton(
                        text = if (subsequentUserTurns > 0) "从此重新生成" else "重新生成",
                        onClick = {},
                        tone = InfinityPillTone.PRIMARY,
                        icon = Icons.Rounded.Refresh,
                        enabled = !importing,
                    )
                }
            }
        }

        // 移动端「添加附件 ⌄」紧贴按钮下缘展开的 2 项下拉菜单静态可视化（0dp 脱节空隙）
        if (showDropdownExpanded) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = menuContainer,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.75.dp, menuEdge),
                shadowElevation = if (isDark) 10.dp else 6.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 58.dp, end = 14.dp)
                    .width(168.dp),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    InfinityMenuItem(
                        text = {
                            Text(
                                text = "添加图片",
                                style = InfinityTypography.bodyMedium,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {},
                    )
                    InfinityMenuItem(
                        text = {
                            Text(
                                text = "添加文档",
                                style = InfinityTypography.bodyMedium,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoThumbTile(
    label: String,
    accent: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val bgBrush = if (accent) {
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = 0.28f),
                scheme.tertiary.copy(alpha = 0.20f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                scheme.surfaceContainerHighest,
                scheme.surfaceContainerHigh,
            ),
        )
    }
    Box(
        modifier = Modifier
            .size(width = 92.dp, height = 64.dp)
            .clip(InfinityShapeTokens.Medium)
            .background(bgBrush)
            .border(
                width = if (accent) 1.dp else 0.5.dp,
                color = if (accent) scheme.primary.copy(alpha = 0.52f) else scheme.outlineVariant,
                shape = InfinityShapeTokens.Medium,
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = null,
                tint = if (accent) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = InfinityTypography.labelSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(20.dp)
                .background(scheme.surfaceContainerHighest.copy(alpha = 0.92f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ProtoDocChip(
    name: String,
    meta: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.widthIn(max = 150.dp)) {
                Text(
                    text = name,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "移除文档",
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun MobileEditAttachmentsScreen(dark: Boolean) {
    EditAttachProtoHost(dark = dark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ProtoInlineEditCard(
                mobile = true,
                showDropdownExpanded = false,
                showAttachments = true,
                subsequentUserTurns = 2,
            )
            ProtoInlineEditCard(
                mobile = true,
                showDropdownExpanded = true,
                showAttachments = false,
                subsequentUserTurns = 0,
                text = "补一张报错截图给你看下刚才桌面端拖入时的提示。",
            )
        }
    }
}

@Composable
private fun DesktopEditAndDropScreen(dark: Boolean) {
    EditAttachProtoHost(dark = dark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ProtoInlineEditCard(
                mobile = false,
                importing = false,
                showAttachments = true,
                subsequentUserTurns = 1,
            )

            // 场景 1：桌面端编辑历史消息态拖放浮层
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(312.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            ) {
                DesktopDropOverlay(
                    visible = true,
                    icon = Icons.Rounded.UploadFile,
                    title = "松开添加到正在编辑的消息",
                    subtitle = "图片与文档将直接附加到当前编辑的消息中。",
                    pills = listOf(
                        DesktopDropOverlayPill(Icons.Rounded.Image, "2 张图片", accent = true),
                        DesktopDropOverlayPill(Icons.Rounded.Description, "1 个文件", accent = true),
                    ),
                )
            }

            // 场景 2：剧场房间拖入普通非角色卡图片悬停浮层
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(312.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            ) {
                DesktopDropOverlay(
                    visible = true,
                    icon = Icons.Rounded.ImageNotSupported,
                    title = "当前剧场暂不支持直接附带普通图片",
                    subtitle = "导入角色立绘或场景图，请前往角色编辑或场景资产。",
                    pills = listOf(
                        DesktopDropOverlayPill(Icons.Rounded.Image, "1 张普通图片", accent = false),
                    ),
                )
            }
        }
    }
}

@Preview(name = "Mobile Edit Attachments Dark", widthDp = 390, heightDp = 760, showBackground = true)
@Composable
fun MobileEditAttachmentsDarkPreview() {
    MobileEditAttachmentsScreen(dark = true)
}

@Preview(name = "Mobile Edit Attachments Light", widthDp = 390, heightDp = 760, showBackground = true)
@Composable
fun MobileEditAttachmentsLightPreview() {
    MobileEditAttachmentsScreen(dark = false)
}

@Preview(name = "Desktop Edit & Drop Dark", widthDp = 640, heightDp = 1040, showBackground = true)
@Composable
fun DesktopEditAndDropDarkPreview() {
    DesktopEditAndDropScreen(dark = true)
}

@Preview(name = "Desktop Edit & Drop Light", widthDp = 640, heightDp = 1040, showBackground = true)
@Composable
fun DesktopEditAndDropLightPreview() {
    DesktopEditAndDropScreen(dark = false)
}
