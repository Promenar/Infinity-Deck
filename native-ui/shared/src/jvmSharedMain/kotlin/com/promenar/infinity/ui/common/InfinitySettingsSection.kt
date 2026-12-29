package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.keepCjkTailTogether

/** 去框化商业级排印脚注：取代“盒中套盒”的描边说明框，用于设置分组底部轻量提示。 */
@Composable
fun InfinityTypographicFootnote(
    text: String,
    modifier: Modifier = Modifier,
) {
    if (text.isBlank()) return
    Text(
        text = text.keepCjkTailTogether(),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/** 含可点击链接的去框化排印脚注。 */
@Composable
fun InfinityTypographicFootnote(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
) {
    if (text.isEmpty()) return
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/** Bettbox 风格设置分组：弱化标题，设置行收进统一圆角色面。 */
@Composable
fun InfinitySettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    headerStartPadding: Dp = 0.dp,
    trailingHeader: String? = null,
    trailingHeaderColor: Color? = null,
    groupBorder: BorderStroke? = null,
    footer: String? = null,
    footerModifier: Modifier = Modifier,
    /** 含可点链接的页脚；给出时代替 [footer]。 */
    linkedFooter: AnnotatedString? = null,
    /** 默认采用去框化 12sp 排印脚注，避免“盒中套盒”描边框；仅需强调卡片时传 false。 */
    typographicFooter: Boolean = true,
    /** 分组底部留白；若外层列表已设组间间距可传 0.dp 避免双倍沟壑。 */
    bottomSpacing: Dp = InfinitySpacing.SectionGap,
    /** 二级设置按实际可见顺序传入，其他场景保持原有分组。 */
    ordinal: Int? = null,
    headerActions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val compactSidebar = LocalSettingsMasterSidebarCompact.current
    if (compactSidebar) {
        Column(modifier = modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
        return
    }
    if (ordinal != null) {
        val spacing = if (bottomSpacing == InfinitySpacing.SectionGap) InfinitySpacing.SequenceGap else bottomSpacing
        val frame = if (groupBorder == null) Modifier else Modifier.border(groupBorder, InfinityShapeTokens.ListGroup)
        SequenceSection(
            ordinal = ordinal,
            title = title,
            modifier = modifier.padding(horizontal = headerStartPadding).padding(bottom = spacing).then(frame),
            trailingHeader = trailingHeader,
            trailingHeaderColor = trailingHeaderColor,
            headerActions = headerActions,
            footer = { SettingsFooter(footer, footerModifier, linkedFooter, typographicFooter) },
            content = content,
        )
        return
    }
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val effectiveBottomSpacing = if (isDesktop && bottomSpacing == InfinitySpacing.SectionGap) 20.dp else bottomSpacing
    val groupHorizontalPadding = headerStartPadding
    Column(modifier = modifier.fillMaxWidth()) {
        if (trailingHeader != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = groupHorizontalPadding + InfinitySpacing.RowHorizontal,
                        end = groupHorizontalPadding + InfinitySpacing.RowHorizontal,
                        bottom = InfinitySpacing.SectionHeaderBottom,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingsSectionHeader(
                    title = title,
                    titleStyle = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = trailingHeader,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (trailingHeaderColor != null) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = trailingHeaderColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            SettingsSectionHeader(
                title = title,
                titleStyle = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(
                    start = groupHorizontalPadding + InfinitySpacing.RowHorizontal,
                    end = groupHorizontalPadding + InfinitySpacing.RowHorizontal,
                    bottom = InfinitySpacing.SectionHeaderBottom,
                ),
            )
        }
        InfinitySettingsGroup(
            footer = footer,
            footerModifier = footerModifier,
            linkedFooter = linkedFooter,
            typographicFooter = typographicFooter,
            bottomSpacing = effectiveBottomSpacing,
            groupBorder = groupBorder,
            modifier = Modifier.padding(horizontal = groupHorizontalPadding),
            content = content,
        )
    }
}

/** 不带重复标题的设置分组，列表中的说明收进统一说明容器并紧邻所属项目。 */
@Composable
fun InfinitySettingsGroup(
    modifier: Modifier = Modifier,
    footer: String? = null,
    footerModifier: Modifier = Modifier,
    /** 含可点链接的页脚；给出时代替 [footer]，不放进可选择文本，避免长按选择抢走点按。 */
    linkedFooter: AnnotatedString? = null,
    /** 默认使用去框化 12sp 排印脚注。 */
    typographicFooter: Boolean = true,
    /** 分组底部留白。 */
    bottomSpacing: Dp = InfinitySpacing.SectionGap,
    groupBorder: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val effectiveBottomSpacing = if (isDesktop && bottomSpacing == InfinitySpacing.SectionGap) 20.dp else bottomSpacing
    val groupShape = if (isDesktop) androidx.compose.foundation.shape.RoundedCornerShape(14.dp) else InfinityShapeTokens.ListGroup
    Column(modifier.fillMaxWidth().padding(bottom = effectiveBottomSpacing)) {
        BettboxListGroup(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (groupBorder != null) {
                        Modifier.border(groupBorder, groupShape)
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )
        SettingsFooter(footer, footerModifier, linkedFooter, typographicFooter)
    }
}

@Composable
private fun SettingsFooter(
    footer: String?,
    footerModifier: Modifier,
    linkedFooter: AnnotatedString?,
    typographicFooter: Boolean,
) {
    if (linkedFooter != null) {
        if (typographicFooter) {
            InfinityTypographicFootnote(
                text = linkedFooter,
                modifier = footerModifier.padding(top = 2.dp),
            )
        } else {
            InfinitySectionFooterCard(
                text = linkedFooter,
                modifier = Modifier.padding(top = InfinitySpacing.FooterTop),
                textModifier = footerModifier,
            )
        }
    } else if (!footer.isNullOrBlank()) {
        if (typographicFooter) {
            InfinityTypographicFootnote(
                text = footer,
                modifier = footerModifier.padding(top = 2.dp),
            )
        } else {
            InfinitySectionFooterCard(
                text = footer,
                modifier = Modifier.padding(top = InfinitySpacing.FooterTop),
                textModifier = footerModifier,
            )
        }
    }
}
