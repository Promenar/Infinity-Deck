package com.promenar.infinity.ui.preview

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 本地原生多模态视觉编码器（libmtmd + 配套 mmproj）高保真 UI 原型（v1.0）：
 * 1. 模型编辑页「本地文件与录音」区块新增「视觉编码器（mmproj）」三态管理（已就绪 / 下载中 / 未配置可一键补装或导入）；
 * 2. 「本机模型」仅在已绑定有效 mmproj 时诚实展示「视觉」能力，不误标纯文本模型；
 * 3. 「推荐下载」标注配套视觉编码器体积，支持新模型一键连带下载、已装主模型一键「补装视觉」以及二阶段平滑进度。
 */

@Composable
private fun LocalVisionProtoTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Composable
private fun VisionSoftTag(
    text: String,
    container: Color,
    content: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = content,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

private sealed interface ProjectorProtoState {
    data class Ready(
        val fileName: String,
        val sizeText: String,
        val sharedNote: String? = null,
    ) : ProjectorProtoState

    data class Downloading(
        val fileName: String,
        val progressText: String,
        val progress: Float,
    ) : ProjectorProtoState

    data class Unconfigured(
        val recommendedSizeText: String?,
        val sharedNote: String? = null,
    ) : ProjectorProtoState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisionProjectorSettingsRow(
    state: ProjectorProtoState,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                tint = when (state) {
                    is ProjectorProtoState.Ready -> domain.success
                    is ProjectorProtoState.Downloading -> scheme.primary
                    is ProjectorProtoState.Unconfigured -> scheme.onSurfaceVariant
                },
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "视觉编码器（mmproj）",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    when (state) {
                        is ProjectorProtoState.Ready -> VisionSoftTag(
                            text = "已就绪",
                            container = domain.successContainer.copy(alpha = 0.72f),
                            content = domain.success,
                        )
                        is ProjectorProtoState.Downloading -> VisionSoftTag(
                            text = "${(state.progress * 100).toInt()}%",
                            container = scheme.primaryContainer.copy(alpha = 0.72f),
                            content = scheme.primary,
                        )
                        is ProjectorProtoState.Unconfigured -> VisionSoftTag(
                            text = "未配置",
                            container = scheme.surfaceContainerHighest,
                            content = scheme.onSurfaceVariant,
                        )
                    }
                }
                when (state) {
                    is ProjectorProtoState.Ready -> {
                        Text(
                            text = "${state.fileName} · ${state.sizeText}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InfinityMonospace,
                                fontSize = 11.5.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.sharedNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 2,
                            )
                        }
                    }
                    is ProjectorProtoState.Downloading -> {
                        Text(
                            text = state.progressText,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    is ProjectorProtoState.Unconfigured -> {
                        val hint = if (state.recommendedSizeText != null) {
                            "当前仅支持纯文本，可一键补装推荐视觉编码器（${state.recommendedSizeText}）或手动导入 .gguf"
                        } else {
                            "当前仅支持纯文本，可手动导入对应架构的 mmproj .gguf 文件开启识图"
                        }
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 3,
                        )
                        state.sharedNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.primary.copy(alpha = 0.9f),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            if (state is ProjectorProtoState.Downloading) {
                InfinityPillButton(
                    text = "取消",
                    onClick = {},
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }
        }

        when (state) {
            is ProjectorProtoState.Downloading -> {
                InfinityLinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (compact) 0.dp else 38.dp)
                        .height(5.dp),
                )
            }
            is ProjectorProtoState.Ready -> {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (compact) 0.dp else 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "更换 .gguf",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Compact,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "解绑并移除",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            is ProjectorProtoState.Unconfigured -> {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (compact) 0.dp else 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.recommendedSizeText != null) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (compact) "补装视觉" else "补装推荐视觉编码器（${state.recommendedSizeText}）",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "手动导入 .gguf",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelEditorVisionStatesPreviewBody(
    dark: Boolean,
    compact: Boolean,
) {
    LocalVisionProtoTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = {},
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "模型编辑 · 本地文件与视觉编码器三态",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "视觉能力仅在有效 mmproj 就绪时自动点亮，支持运行中热挂卸载",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InfinityPillButton(
                    text = "测试连接",
                    onClick = {},
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                )
            }

            // 模拟已绑定 mmproj 的本地模型身份与动态能力摘要
            InfinitySettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModelBrandTile(
                        modelId = "Qwen3.5-0.8B",
                        brandOverride = "qwen",
                        fallbackIcon = Icons.Rounded.AutoAwesome,
                        size = 42.dp,
                        shape = RoundedCornerShape(12.dp),
                        withHairlineBorder = true,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Qwen3.5-0.8B",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            VisionSoftTag(
                                text = "视觉已就绪",
                                container = scheme.primaryContainer.copy(alpha = 0.72f),
                                content = scheme.primary,
                            )
                        }
                        Text(
                            text = "Qwen3.5-0.8B-Q4_K_M-6ab4614.gguf",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InfinityMonospace,
                                fontSize = 11.5.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
            }

            // 状态 A：已就绪
            InfinitySettingsSection(
                title = "本地文件与录音（态 A · 已就绪）",
                typographicFooter = true,
            ) {
                InfinitySettingsItem(
                    title = "本地文件",
                    subtitleSegments = listOf("qwen35", "Q4_K_M", "533 MB"),
                    icon = Icons.Rounded.Storage,
                    onClick = {},
                )
                InfinityGroupDivider()
                VisionProjectorSettingsRow(
                    state = ProjectorProtoState.Ready(
                        fileName = "Qwen3.5-0.8B-mmproj-F16-6ab4614.gguf",
                        sizeText = "195.5 MB · F16",
                    ),
                    compact = compact,
                )
                InfinityGroupDivider()
                SettingsToggle(
                    title = "设为默认录音整理模型",
                    description = "离线录音转写整理优先调用此端侧模型",
                    icon = Icons.Rounded.PushPin,
                    checked = true,
                    onCheckedChange = {},
                )
            }

            // 状态 B：下载中（原地零跳动）
            InfinitySettingsSection(
                title = "本地文件与录音（态 B · 下载中）",
                typographicFooter = true,
            ) {
                VisionProjectorSettingsRow(
                    state = ProjectorProtoState.Downloading(
                        fileName = "Qwen3.5-0.8B-mmproj-F16-6ab4614.gguf",
                        progressText = "正在下载配套视觉编码器 · 128.4 MB / 195.5 MB",
                        progress = 0.66f,
                    ),
                    compact = compact,
                )
            }

            // 状态 C：未配置（含共享推荐配套）
            InfinitySettingsSection(
                title = "本地文件与录音（态 C · 未配置 / 可一键补装）",
                typographicFooter = true,
            ) {
                VisionProjectorSettingsRow(
                    state = ProjectorProtoState.Unconfigured(
                        recommendedSizeText = "1.11 GB",
                        sharedNote = "与 Gemma-4-26B-A4B 共享同一视觉编码器，安装一次即可双模型复用",
                    ),
                    compact = compact,
                )
            }
        }
    }
}

@Composable
private fun LocalModelsVisionListPreviewBody(
    dark: Boolean,
    isDesktop: Boolean,
) {
    LocalVisionProtoTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isDesktop) 28.dp else 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Section 1: 本机模型（诚实展示视觉状态）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsSectionHeader(
                        title = "本机模型",
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isDesktop) "导入 GGUF" else "导入",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                InfinitySettingsGroup(
                    footer = "mmproj 视觉编码器文件自动归属到对应主模型，不会单独占用本机模型列表；点击模型可更换、补装或解绑。",
                ) {
                    ProtoOwnedLocalRow(
                        brandKey = "qwen",
                        title = "Qwen3.5-0.8B",
                        loadedBadge = if (isDesktop) "Metal" else "已加载",
                        hasVision = true,
                        metaSegments = listOf("推理", "533 MB", "Q4_K_M", "32K"),
                        checked = true,
                    )
                    HorizontalDivider()
                    ProtoOwnedLocalRow(
                        brandKey = "gemma",
                        title = "Gemma-4-26B-A4B 中文RP去审查",
                        loadedBadge = null,
                        hasVision = false,
                        metaSegments = listOf("推理", "17.5 GB", "Q4_K_M", "32K"),
                        checked = true,
                    )
                }
            }

            // Section 2: 推荐下载（带配套视觉编码器大小、一键补装视觉与二阶段进度）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsSectionHeader(
                        title = "推荐下载",
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "签名目录 · 热更新",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新推荐目录",
                        onClick = {},
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("全部" to true, "对话" to false, "向量" to false, "重排" to false).forEach { (label, selected) ->
                        InfinityFilterChip(
                            selected = selected,
                            onClick = {},
                            label = { Text(label, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                InfinitySettingsGroup(
                    footer = "多模态推荐模型下载时自动连带安装配套视觉编码器（mmproj），并通过 SHA-256 校验；已安装主模型可直接一键补装视觉。",
                ) {
                    // 1) 主模型 + 视觉均已装
                    ProtoRecommendedRow(
                        brandKey = "qwen",
                        title = "Qwen3.5-0.8B",
                        badgeText = "轻量",
                        primaryBadge = false,
                        metaSegments = listOf("对话", "推理", "视觉", "533 MB", "视觉 195 MB", "Q4_K_M"),
                        actionState = RecActionState.Installed,
                    )
                    HorizontalDivider()
                    // 2) 主模型已装，缺视觉 -> 一键补装视觉
                    ProtoRecommendedRow(
                        brandKey = if (isDesktop) "gemma" else "qwen",
                        title = if (isDesktop) "Gemma-4-26B-A4B 中文RP去审查" else "Qwen3.5-2B",
                        badgeText = if (isDesktop) "去审查" else "推荐",
                        primaryBadge = !isDesktop,
                        metaSegments = if (isDesktop) {
                            listOf("对话", "推理", "视觉", "17.5 GB", "视觉 1.11 GB", "Q4_K_M", "24G+")
                        } else {
                            listOf("对话", "推理", "视觉", "1.28 GB", "视觉 637 MB", "Q4_K_M")
                        },
                        actionState = RecActionState.AddVision,
                    )
                    HorizontalDivider()
                    // 3) 正在下载第二阶段（配套视觉编码器）
                    ProtoRecommendedRow(
                        brandKey = "qwen",
                        title = if (isDesktop) "Qwen3.5-9B" else "Qwen3.5-2B",
                        badgeText = "推荐",
                        primaryBadge = true,
                        metaSegments = listOf("正在下载视觉编码器（2/2）· 412 MB / 876 MB"),
                        actionState = RecActionState.Downloading(0.47f),
                    )
                    HorizontalDivider()
                    // 4) 未下载的多模态模型
                    ProtoRecommendedRow(
                        brandKey = "qwen",
                        title = if (isDesktop) "Qwen4-35B-A3B RP去审查" else "Qwen3.5-0.8B",
                        badgeText = if (isDesktop) "去审查" else "轻量",
                        primaryBadge = false,
                        metaSegments = if (isDesktop) {
                            listOf("对话", "推理", "视觉", "19.8 GB", "视觉 858 MB", "IQ4_XS", "24G+")
                        } else {
                            listOf("对话", "推理", "视觉", "533 MB", "视觉 195 MB", "Q4_K_M")
                        },
                        actionState = RecActionState.Download,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoOwnedLocalRow(
    brandKey: String,
    title: String,
    loadedBadge: String?,
    hasVision: Boolean,
    metaSegments: List<String>,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModelBrandTile(
            modelId = title,
            brandOverride = brandKey,
            fallbackIcon = Icons.Rounded.AutoAwesome,
            size = 38.dp,
            shape = RoundedCornerShape(11.dp),
            withHairlineBorder = true,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (loadedBadge != null) {
                    VisionSoftTag(
                        text = loadedBadge,
                        container = scheme.primaryContainer.copy(alpha = 0.65f),
                        content = scheme.primary,
                    )
                }
                if (hasVision) {
                    VisionSoftTag(
                        text = "视觉",
                        container = scheme.secondaryContainer.copy(alpha = 0.72f),
                        content = scheme.onSecondaryContainer,
                    )
                }
            }
            InfinityMetaLine(
                segments = metaSegments,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

private sealed interface RecActionState {
    data object Installed : RecActionState
    data object AddVision : RecActionState
    data object Download : RecActionState
    data class Downloading(val progress: Float) : RecActionState
}

@Composable
private fun ProtoRecommendedRow(
    brandKey: String,
    title: String,
    badgeText: String,
    primaryBadge: Boolean,
    metaSegments: List<String>,
    actionState: RecActionState,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModelBrandTile(
                modelId = title,
                brandOverride = brandKey,
                fallbackIcon = Icons.Rounded.AutoAwesome,
                size = 38.dp,
                shape = RoundedCornerShape(11.dp),
                withHairlineBorder = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    VisionSoftTag(
                        text = badgeText,
                        container = if (primaryBadge) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerHighest,
                        content = if (primaryBadge) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                InfinityMetaLine(
                    segments = metaSegments,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            when (actionState) {
                RecActionState.Installed -> VisionSoftTag(
                    text = "已下载",
                    container = scheme.surfaceContainerHighest,
                    content = scheme.onSurfaceVariant,
                )
                RecActionState.AddVision -> InfinityPillButton(
                    text = "补装视觉",
                    onClick = {},
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                )
                RecActionState.Download -> InfinityPillButton(
                    text = "下载",
                    onClick = {},
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                )
                is RecActionState.Downloading -> InfinityPillButton(
                    text = "取消",
                    onClick = {},
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }
        }
        if (actionState is RecActionState.Downloading) {
            InfinityLinearProgressIndicator(
                progress = { actionState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 12.dp)
                    .height(5.dp),
            )
        }
    }
}

@Preview(name = "1. 模型编辑页-视觉编码器三态 (桌面深色)", widthDp = 860, heightDp = 920)
@Composable
fun LocalVisionEditorDesktopDarkPreview() {
    ModelEditorVisionStatesPreviewBody(dark = true, compact = false)
}

@Preview(name = "2. 模型编辑页-视觉编码器三态 (手机浅色)", widthDp = 412, heightDp = 960)
@Composable
fun LocalVisionEditorMobileLightPreview() {
    ModelEditorVisionStatesPreviewBody(dark = false, compact = true)
}

@Preview(name = "3. 本地模型列表-视觉与补装状态 (桌面深色)", widthDp = 900, heightDp = 880)
@Composable
fun LocalVisionModelsListDesktopDarkPreview() {
    LocalModelsVisionListPreviewBody(dark = true, isDesktop = true)
}

@Preview(name = "4. 本地模型列表-视觉与补装状态 (手机浅色)", widthDp = 412, heightDp = 920)
@Composable
fun LocalVisionModelsListMobileLightPreview() {
    LocalModelsVisionListPreviewBody(dark = false, isDesktop = false)
}
