package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.desktopPrototypePairingMatrix
import com.promenar.infinity.desktop.service.DesktopSyncImportMode
import com.promenar.infinity.desktop.service.DesktopSyncLayer
import com.promenar.infinity.desktop.service.DesktopSyncMode
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class DesktopSyncVerificationOverlay(
    val lanAddress: String = "192.168.31.18",
    val port: Int = 49152,
    val securityCode6Digit: String = "482917",
    val spkiFingerprintShort: String = "7F3A…91C4",
    val remainingMs: Long = 298_000L,
    val qrMatrix: Array<BooleanArray> = desktopPrototypePairingMatrix(),
)

private data class SyncLayerMeta(
    val layer: DesktopSyncLayer,
    val title: String,
    val subtitle: String,
    val locked: Boolean = false,
)

private val syncLayersMeta = listOf(
    SyncLayerMeta(DesktopSyncLayer.CORE_SETTINGS, "核心配置与模型定价", "提供商、外观主题、剧场默认模型", locked = true),
    SyncLayerMeta(DesktopSyncLayer.LIBRARY_AND_KG, "资料库与知识图谱", "文档切片、向量与合集"),
    SyncLayerMeta(DesktopSyncLayer.SESSIONS_AND_THEATER, "会话记录与剧场房间", "含分支、状态板与房间换装"),
    SyncLayerMeta(DesktopSyncLayer.KEYCHAIN_SECRETS, "API 密钥与 SSH 凭据", "从 macOS 钥匙串安全导出重加密"),
    SyncLayerMeta(DesktopSyncLayer.RECORDINGS, "离线录音与声纹库", "音频、逐字稿与声纹"),
)

@Composable
internal fun DesktopSyncWorkspace(
    graph: DesktopAppGraph,
    onShowNotice: (String) -> Unit,
    verificationOverlay: DesktopSyncVerificationOverlay? = null,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val syncState by graph.syncService.state.collectAsState()
    val settings by graph.settingsStore.state.collectAsState()

    LaunchedEffect(Unit) {
        runCatching { graph.syncService.refreshEstimates() }
    }

    var selectedMode by remember { mutableStateOf(DesktopSyncMode.SEND) }
    var receiveUri by remember { mutableStateOf("") }
    var receiveImportMode by remember { mutableStateOf(DesktopSyncImportMode.IMPORT_AS_NEW) }
    var confirmCodeInput by remember { mutableStateOf("") }
    var idbkPassphrase by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(syncState.expiresAtEpochMs, syncState.isActive) {
        if (!syncState.isActive || syncState.expiresAtEpochMs == null) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }

    val effectiveLanAddress = verificationOverlay?.lanAddress ?: syncState.lanAddress
    val effectivePort = verificationOverlay?.port ?: syncState.port
    val effectiveCode = verificationOverlay?.securityCode6Digit ?: syncState.securityCode6Digit
    val effectiveSpki = verificationOverlay?.spkiFingerprintShort ?: syncState.spkiFingerprintShort
    val effectiveQr = verificationOverlay?.qrMatrix ?: syncState.qrMatrix
    val remainingMs = verificationOverlay?.remainingMs
        ?: syncState.expiresAtEpochMs?.let { (it - nowMs).coerceAtLeast(0L) }
    val totalSelectedBytes = remember(syncState.selectedLayers, syncState.estimatedBytes) {
        syncState.selectedLayers.sumOf { syncState.estimatedBytes[it] ?: 0L }
    }

    Row(Modifier.fillMaxSize()) {
        // 1. 左栏（272dp）：同步方式导航
        Column(
            modifier = Modifier
                .width(272.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest.copy(alpha = if (settings.frostedSidebar) 0.72f else 1f))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopOneLine("跨设备同步", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            DesktopListGroup {
                val modes = listOf(
                    Triple(DesktopSyncMode.SEND, "发送至手机", "展码等待 Android 端扫码接收"),
                    Triple(DesktopSyncMode.RECEIVE, "从手机接收", "配对码直连或接受手机推送"),
                    Triple(DesktopSyncMode.OFFLINE_IDBK, "离线 .idbk 互导", "与 Android v3 流式加密格式完全互通"),
                )
                modes.forEachIndexed { idx, (mode, title, subtitle) ->
                    val active = selectedMode == mode
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .semantics { selected = active }
                            .clickable(role = Role.Tab) { selectedMode = mode }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        DesktopOneLine(
                            title,
                            color = if (active) scheme.primary else scheme.onSurface,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                        DesktopOneLine(subtitle, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    if (idx < modes.lastIndex) DesktopHairline()
                }
            }
        }
        DesktopVerticalDivider()

        // 2. 右侧主舞台
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val headerTitle = when (selectedMode) {
                        DesktopSyncMode.SEND -> "同内网加密直连 · 发送至手机"
                        DesktopSyncMode.RECEIVE -> "同内网加密直连 · 从手机接收"
                        DesktopSyncMode.OFFLINE_IDBK -> "离线 v3 加密归档 · .idbk 互导"
                    }
                    DesktopOneLine(headerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val endpointSub = if (effectiveLanAddress != null && effectivePort != null) {
                        "TLS 1.3 · EC P-256 · $effectiveLanAddress:$effectivePort"
                    } else {
                        "TLS 1.3 · EC P-256 · 局域网端到端直连（不含 Android 内置代理与 Linux）"
                    }
                    DesktopMono(endpointSub, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                if (remainingMs != null && (syncState.isActive || verificationOverlay != null)) {
                    DesktopBadge("倒计时 ${formatDurationClock(remainingMs)}", tone = DesktopBadgeTone.SUCCESS, mono = true)
                }
                if (selectedMode == DesktopSyncMode.SEND) {
                    if (syncState.isActive || verificationOverlay != null) {
                        DesktopButton(
                            label = "停止监听",
                            icon = Icons.Rounded.Stop,
                            tone = DesktopButtonTone.DANGER,
                            compact = true,
                            onClick = { scope.launch { graph.syncService.stopActiveSession() } },
                        )
                    } else {
                        DesktopButton(
                            label = "生成局域网同步码",
                            icon = Icons.Rounded.QrCode2,
                            tone = DesktopButtonTone.PRIMARY,
                            compact = true,
                            onClick = {
                                scope.launch {
                                    runCatching { graph.syncService.startLanSendSession() }
                                        .onFailure { onShowNotice(it.message ?: "启动同步监听失败") }
                                }
                            },
                        )
                    }
                }
            }
            DesktopHairline()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (!syncState.errorMessage.isNullOrBlank()) {
                    DesktopCard(Modifier.fillMaxWidth(), borderColor = scheme.error.copy(alpha = 0.45f)) {
                        DesktopOneLine(syncState.errorMessage!!, color = scheme.error, fontWeight = FontWeight.Medium)
                    }
                }

                when (selectedMode) {
                    DesktopSyncMode.SEND -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            // 左列：五层同步范围卡片（默认全选）
                            Column(Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopListGroup {
                                    syncLayersMeta.forEachIndexed { idx, meta ->
                                        val checked = meta.layer in syncState.selectedLayers
                                        val sizeBytes = syncState.estimatedBytes[meta.layer] ?: 0L
                                        val desc = if (sizeBytes > 0L) "${meta.subtitle} · ${formatBytesHuman(sizeBytes)}" else meta.subtitle
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                DesktopOneLine(meta.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                DesktopOneLine(desc, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                            }
                                            DesktopSwitch(
                                                checked = checked,
                                                enabled = !meta.locked && !syncState.isActive,
                                                contentDescription = meta.title,
                                                onCheckedChange = {
                                                    runCatching { graph.syncService.toggleLayer(meta.layer) }
                                                        .onFailure { onShowNotice(it.message ?: "无法修改同步层") }
                                                },
                                            )
                                        }
                                        if (idx < syncLayersMeta.lastIndex) DesktopHairline()
                                    }
                                }
                                DesktopOneLine(
                                    text = "预计打包体积：${formatBytesHuman(totalSelectedBytes)} / 512 MB · 导入端按整层导入或明确覆盖目标执行。",
                                    color = scheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }

                            // 右列：纯白静区二维码与 6 位安全核对码卡
                            DesktopCard(
                                modifier = Modifier.weight(0.85f),
                                cornerRadius = 20.dp,
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    val qrMatrix = effectiveQr ?: desktopPrototypePairingMatrix()
                                    SyncQrCodeCanvas(matrix = qrMatrix, sizeDp = 212)

                                    DesktopOneLine("6 位安全核对码", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                    val codeFormatted = effectiveCode?.let { raw ->
                                        if (raw.length == 6) "${raw.substring(0, 3)}  ${raw.substring(3)}" else raw
                                    } ?: "等待配对"
                                    DesktopMono(
                                        text = codeFormatted,
                                        color = scheme.primary,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = InfinityMonospace,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 2.sp,
                                        ),
                                    )
                                    DesktopBadge(
                                        text = "SPKI: ${effectiveSpki ?: "点击顶部生成临时证书"}",
                                        tone = DesktopBadgeTone.NEUTRAL,
                                        mono = true,
                                    )
                                    DesktopOneLine(
                                        text = "在 Android 端「设置 → 跨设备同步 → 扫码接收」对准二维码",
                                        color = scheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }

                    DesktopSyncMode.RECEIVE -> {
                        DesktopCard(Modifier.fillMaxWidth()) {
                            DesktopOneLine("粘贴来自手机端的配对链接", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            DesktopTextField(receiveUri, { receiveUri = it }, "infinity-sync://...")
                            DesktopSegmented(
                                options = listOf("安全导入（保留本地独立记录）", "明确覆盖当前桌面数据"),
                                selectedIndex = if (receiveImportMode == DesktopSyncImportMode.IMPORT_AS_NEW) 0 else 1,
                                onSelect = {
                                    receiveImportMode = if (it == 0) DesktopSyncImportMode.IMPORT_AS_NEW else DesktopSyncImportMode.OVERWRITE_CONFIRMED
                                },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopButton(
                                    label = "连接并接收",
                                    icon = Icons.Rounded.Download,
                                    tone = DesktopButtonTone.PRIMARY,
                                    enabled = !syncState.isActive && receiveUri.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            runCatching { graph.syncService.connectAndReceiveFromPeer(receiveUri, receiveImportMode) }
                                                .onFailure { onShowNotice(it.message ?: "连接失败") }
                                        }
                                    },
                                )
                                if (syncState.isActive) {
                                    DesktopButton("取消接收", tone = DesktopButtonTone.DANGER, onClick = {
                                        scope.launch { graph.syncService.stopActiveSession() }
                                    })
                                }
                            }
                        }

                        if (syncState.awaitingSecurityCodeConfirmation) {
                            DesktopCard(Modifier.fillMaxWidth(), borderColor = MaterialTheme.infinityDomainColors.warning.copy(alpha = 0.55f)) {
                                DesktopOneLine("请核对发送端 6 位安全码并确认放行", fontWeight = FontWeight.SemiBold)
                                DesktopMono("对端摘要码：${syncState.securityCode6Digit ?: "------"}", color = scheme.primary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DesktopTextField(confirmCodeInput, { confirmCodeInput = it.filter(Char::isDigit).take(6) }, "输入 6 位数字核对码", Modifier.weight(1f))
                                    DesktopButton("确认放行", tone = DesktopButtonTone.PRIMARY, onClick = {
                                        runCatching { graph.syncService.confirmSecurityCode(confirmCodeInput) }
                                            .onFailure { onShowNotice(it.message ?: "核对码格式无效") }
                                    })
                                }
                            }
                        }
                    }

                    DesktopSyncMode.OFFLINE_IDBK -> {
                        DesktopCard(Modifier.fillMaxWidth()) {
                            DesktopOneLine("v3 流式加密归档 (.idbk)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            DesktopReading("与 Android 端共用完全一致的 AES-GCM / Argon2id v3 格式，支持离线拷贝或隔空投送互导。")
                            DesktopTextField(
                                value = idbkPassphrase,
                                onValueChange = { idbkPassphrase = it },
                                placeholder = "输入归档加密 / 解密口令（绝不写入日志）",
                                masked = true,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopButton(
                                    label = "导出 .idbk 备份",
                                    icon = Icons.Rounded.Upload,
                                    tone = DesktopButtonTone.PRIMARY,
                                    enabled = idbkPassphrase.isNotEmpty(),
                                    onClick = {
                                        val dest = DesktopHostDialogs.chooseSaveFile("导出加密 .idbk 备份", "infinity-deck-macos.idbk")
                                        if (dest != null) {
                                            val chars = idbkPassphrase.toCharArray()
                                            scope.launch {
                                                try {
                                                    runCatching { graph.syncService.exportOfflineIdbk(dest.absolutePath, chars) }
                                                        .onSuccess { onShowNotice("已导出加密归档：${dest.name}") }
                                                        .onFailure { onShowNotice(it.message ?: "导出失败") }
                                                } finally {
                                                    chars.fill('\u0000')
                                                }
                                            }
                                        }
                                    },
                                )
                                DesktopButton(
                                    label = "导入 .idbk 备份",
                                    icon = Icons.Rounded.Download,
                                    tone = DesktopButtonTone.TONAL,
                                    enabled = idbkPassphrase.isNotEmpty(),
                                    onClick = {
                                        val src = DesktopHostDialogs.chooseOpenFile("选择 .idbk 备份文件")
                                        if (src != null) {
                                            val chars = idbkPassphrase.toCharArray()
                                            scope.launch {
                                                try {
                                                    runCatching { graph.syncService.importOfflineIdbk(src.absolutePath, chars, receiveImportMode) }
                                                        .onSuccess { onShowNotice("已成功恢复 .idbk 归档") }
                                                        .onFailure { onShowNotice(it.message ?: "导入归档失败，请核对口令") }
                                                } finally {
                                                    chars.fill('\u0000')
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                syncState.transferProgress?.let { progress ->
                    val pct = if (progress.totalBytes > 0) (progress.transferredBytes * 100 / progress.totalBytes).coerceIn(0, 100) else 0
                    DesktopCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DesktopOneLine("传输进度：${progress.phase}", fontWeight = FontWeight.Medium)
                            DesktopMono("$pct% · ${formatBytesHuman(progress.transferredBytes)} / ${formatBytesHuman(progress.totalBytes)}", color = scheme.primary)
                        }
                    }
                }
            }
        }
    }
}

/** 相机扫码在深色模式下依赖纯白静区与高对比纯黑模块，此处固定使用黑白以保证扫码可靠性。 */
@Composable
private fun SyncQrCodeCanvas(matrix: Array<BooleanArray>, sizeDp: Int) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(Color.White)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val rows = matrix.size
            if (rows == 0) return@Canvas
            val cols = matrix[0].size
            if (cols == 0) return@Canvas
            val cellW = size.width / cols
            val cellH = size.height / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f),
                        )
                    }
                }
            }
        }
    }
}
