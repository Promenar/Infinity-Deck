package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.platform.LegacyImageUri

internal data class TheaterImportedPortraitItem(
    val displayName: String?,
    val asset: StoryPortraitAsset,
)

/**
 * 读取裁切后的头像字节并自动清理受管临时裁切文件。
 * 必须在 IO 调度器或协程内调用；严格有界流式读取。
 */
@Composable
internal expect fun rememberTheaterCroppedAvatarReader(): suspend (LegacyImageUri) -> ByteArray

/** 跨平台单文件有界读取选择器（角色卡 PNG/JSON、世界书 JSON 导入）。 */
@Composable
internal expect fun rememberTheaterSingleFilePicker(
    mimeTypes: List<String>,
    maxBytes: Int,
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit

/** 跨平台文件导出保存器（角色卡 PNG/JSON、世界书 JSON 导出）。 */
@Composable
internal expect fun rememberTheaterFileExporter(
    mimeType: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit

/** 跨平台多选立绘批量导入器（按文件名自动匹配情绪槽位）。 */
@Composable
internal expect fun rememberTheaterBatchPortraitPicker(
    catalog: StoryCatalogRepository,
    allowVideo: Boolean,
    onLoadingChange: (Boolean) -> Unit,
    onImported: (List<TheaterImportedPortraitItem>) -> Unit,
    onError: (String) -> Unit,
): () -> Unit
