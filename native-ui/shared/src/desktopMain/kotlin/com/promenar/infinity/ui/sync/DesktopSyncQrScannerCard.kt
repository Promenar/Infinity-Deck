package com.promenar.infinity.ui.sync

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.nativebridge.MacCameraAuthStatus
import com.promenar.infinity.desktop.nativebridge.MacCameraPermissionCallback
import com.promenar.infinity.desktop.nativebridge.MacQrCameraBridge
import com.promenar.infinity.desktop.nativebridge.MacQrCameraListener
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_sync_cam_denied_desc
import com.promenar.infinity.resources.desktop_sync_cam_denied_title
import com.promenar.infinity.resources.desktop_sync_cam_live
import com.promenar.infinity.resources.desktop_sync_cam_prompt_desc
import com.promenar.infinity.resources.desktop_sync_cam_prompt_title
import com.promenar.infinity.resources.desktop_sync_cam_start
import com.promenar.infinity.resources.desktop_sync_cam_stop
import com.promenar.infinity.resources.desktop_sync_cam_unavailable_desc
import com.promenar.infinity.resources.desktop_sync_cam_unavailable_title
import com.promenar.infinity.resources.desktop_sync_clipboard_empty
import com.promenar.infinity.resources.desktop_sync_image_no_qr
import com.promenar.infinity.resources.desktop_sync_manual_connect
import com.promenar.infinity.resources.desktop_sync_manual_toggle
import com.promenar.infinity.resources.desktop_sync_paste_image
import com.promenar.infinity.resources.desktop_sync_pick_image
import com.promenar.infinity.resources.desktop_sync_scanner_hint
import com.promenar.infinity.resources.sync_scanner_invalid_code
import com.promenar.infinity.resources.sync_scanner_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

private enum class DesktopCameraState {
    IDLE,
    LIVE,
    DENIED,
    UNAVAILABLE,
}

/**
 * macOS 桌面端跨设备同步扫码接收卡片（供「设置 → 跨设备同步 · 接收」与「初始化引导 → 从其它设备同步恢复」共用）：
 * - 前置摄像头实时取景 + Apple Vision 二维码识别（按需启动，退出自动销毁）；
 * - 选择二维码图片（PNG/JPG/WebP/HEIC）与 `⌘V` 粘贴剪贴板截图识码；
 * - 手动输入配对链接默认折叠收起，避免突兀裸文本框。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopSyncQrScannerCard(
    invalidCodeHint: Boolean,
    onQrScanned: (String) -> Unit,
    compact: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val inspection = LocalInspectionMode.current
    val latestOnQrScanned by rememberUpdatedState(onQrScanned)

    val cameraAvailable = remember(inspection) {
        if (inspection) true else MacQrCameraBridge.isCameraAvailable()
    }
    var cameraState by remember(cameraAvailable) {
        mutableStateOf(
            when {
                !cameraAvailable -> DesktopCameraState.UNAVAILABLE
                !inspection && MacQrCameraBridge.currentAuthStatus() in setOf(
                    MacCameraAuthStatus.DENIED,
                    MacCameraAuthStatus.RESTRICTED,
                ) -> DesktopCameraState.DENIED
                else -> DesktopCameraState.IDLE
            },
        )
    }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var sessionHandle by remember { mutableLongStateOf(0L) }
    var localErrorText by remember { mutableStateOf<String?>(null) }
    var manualExpanded by remember { mutableStateOf(false) }
    var manualPayload by remember { mutableStateOf("") }
    var decoding by remember { mutableStateOf(false) }
    val scanDispatched = remember { AtomicBoolean(false) }
    val cardFocusRequester = remember { FocusRequester() }

    val noQrErrorText = stringResource(Res.string.desktop_sync_image_no_qr)
    val emptyClipErrorText = stringResource(Res.string.desktop_sync_clipboard_empty)

    fun stopCameraSession() {
        val handle = sessionHandle
        sessionHandle = 0L
        if (handle != 0L) {
            scope.launch(Dispatchers.IO) {
                runCatching { MacQrCameraBridge.stopSession(handle) }
            }
        }
        previewBitmap = null
        if (cameraState == DesktopCameraState.LIVE) {
            cameraState = DesktopCameraState.IDLE
        }
    }

    fun startAuthorizedCamera() {
        if (!cameraAvailable || inspection) {
            cameraState = DesktopCameraState.UNAVAILABLE
            return
        }
        stopCameraSession()
        scanDispatched.set(false)
        localErrorText = null
        val listener = object : MacQrCameraListener {
            override fun onFrame(bgraBytes: ByteArray, width: Int, height: Int) {
                val frame = bgraBytesToImageBitmap(bgraBytes, width, height) ?: return
                scope.launch(Dispatchers.Main) {
                    if (sessionHandle != 0L) {
                        previewBitmap = frame
                    }
                }
            }

            override fun onQrDetected(payload: String) {
                val trimmed = payload.trim()
                if (trimmed.isEmpty()) return
                if (trimmed.startsWith("infinitydeck://sync/")) {
                    if (scanDispatched.compareAndSet(false, true)) {
                        scope.launch(Dispatchers.Main) {
                            stopCameraSession()
                            latestOnQrScanned(trimmed)
                        }
                    }
                } else {
                    scope.launch(Dispatchers.Main) {
                        localErrorText = noQrErrorText
                    }
                }
            }

            override fun onError(message: String) {
                scope.launch(Dispatchers.Main) {
                    stopCameraSession()
                    localErrorText = message
                }
            }
        }
        scope.launch {
            val handle = withContext(Dispatchers.IO) {
                runCatching { MacQrCameraBridge.startSession(listener) }.getOrDefault(0L)
            }
            if (handle != 0L) {
                sessionHandle = handle
                cameraState = DesktopCameraState.LIVE
            } else {
                cameraState = if (MacQrCameraBridge.currentAuthStatus() in setOf(
                        MacCameraAuthStatus.DENIED,
                        MacCameraAuthStatus.RESTRICTED,
                    )
                ) {
                    DesktopCameraState.DENIED
                } else {
                    DesktopCameraState.UNAVAILABLE
                }
            }
        }
    }

    fun requestAndStartCamera() {
        if (!enabled || !cameraAvailable) return
        if (inspection) {
            cameraState = DesktopCameraState.LIVE
            return
        }
        when (MacQrCameraBridge.currentAuthStatus()) {
            MacCameraAuthStatus.AUTHORIZED -> startAuthorizedCamera()
            MacCameraAuthStatus.NOT_DETERMINED -> {
                MacQrCameraBridge.requestPermission(
                    object : MacCameraPermissionCallback {
                        override fun onPermissionResult(granted: Boolean) {
                            scope.launch(Dispatchers.Main) {
                                if (granted) startAuthorizedCamera() else cameraState = DesktopCameraState.DENIED
                            }
                        }
                    },
                )
            }
            MacCameraAuthStatus.DENIED, MacCameraAuthStatus.RESTRICTED -> {
                cameraState = DesktopCameraState.DENIED
            }
            MacCameraAuthStatus.UNAVAILABLE -> {
                cameraState = DesktopCameraState.UNAVAILABLE
            }
        }
    }

    fun handleDecodeOutcome(outcome: DesktopQrDecodeOutcome, emptyText: String) {
        when (outcome) {
            is DesktopQrDecodeOutcome.Decoded -> {
                localErrorText = null
                stopCameraSession()
                latestOnQrScanned(outcome.payload.trim())
            }
            DesktopQrDecodeOutcome.NotFound -> {
                localErrorText = noQrErrorText
            }
            DesktopQrDecodeOutcome.EmptyClipboard -> {
                localErrorText = emptyText
            }
        }
    }

    fun pickQrImage() {
        if (!enabled || decoding) return
        decoding = true
        localErrorText = null
        scope.launch {
            try {
                val picked = withContext(Dispatchers.IO) {
                    uiActions.pickFiles(
                        mimeTypes = listOf("image/png", "image/jpeg", "image/webp", "image/heic", "image/*"),
                        allowMultiple = false,
                    ).firstOrNull()
                } ?: return@launch
                val file = resolvePickedLocalFile(picked.pathOrUri)
                if (file == null || !file.isFile) {
                    localErrorText = noQrErrorText
                    return@launch
                }
                val outcome = DesktopSyncQrDecoder.decodeFromFile(file)
                handleDecodeOutcome(outcome, noQrErrorText)
            } finally {
                decoding = false
            }
        }
    }

    fun pasteClipboardQr() {
        if (!enabled || decoding) return
        decoding = true
        localErrorText = null
        scope.launch {
            try {
                val outcome = DesktopSyncQrDecoder.decodeFromClipboard()
                handleDecodeOutcome(outcome, emptyClipErrorText)
            } finally {
                decoding = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            manualPayload = ""
            val handle = sessionHandle
            sessionHandle = 0L
            if (handle != 0L) {
                runCatching { MacQrCameraBridge.stopSession(handle) }
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { cardFocusRequester.requestFocus() }
    }

    val viewportHeight = if (compact) 224.dp else 268.dp
    val effectiveError = localErrorText ?: if (invalidCodeHint) stringResource(Res.string.sync_scanner_invalid_code) else null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(cardFocusRequester)
            .focusTarget()
            .onPreviewKeyEvent { event ->
                if (
                    !manualExpanded &&
                    event.type == KeyEventType.KeyDown &&
                    event.key == Key.V &&
                    (event.isMetaPressed || event.isCtrlPressed)
                ) {
                    pasteClipboardQr()
                    true
                } else {
                    false
                }
            }
            .testTag("desktop_sync_qr_scanner_card"),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .background(if (cameraState == DesktopCameraState.LIVE) InfinityPureBlack else scheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (cameraState == DesktopCameraState.LIVE) {
                    val frame = previewBitmap
                    if (frame != null) {
                        Image(
                            bitmap = frame,
                            contentDescription = stringResource(Res.string.desktop_sync_cam_live),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { scaleX = -1f },
                        )
                    }
                    DesktopScannerReticleOverlay(modifier = Modifier.size(if (compact) 156.dp else 180.dp))
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = InfinityPureBlack.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(domain.success),
                            )
                            Text(
                                text = stringResource(Res.string.desktop_sync_cam_live),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                    ) {
                        InfinityButton(
                            text = stringResource(Res.string.desktop_sync_cam_stop),
                            onClick = ::stopCameraSession,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.VideocamOff,
                        )
                    }
                } else {
                    val (icon, titleRes, descRes) = when (cameraState) {
                        DesktopCameraState.DENIED -> Triple(
                            Icons.Rounded.VideocamOff,
                            Res.string.desktop_sync_cam_denied_title,
                            Res.string.desktop_sync_cam_denied_desc,
                        )
                        DesktopCameraState.UNAVAILABLE -> Triple(
                            Icons.Rounded.QrCodeScanner,
                            Res.string.desktop_sync_cam_unavailable_title,
                            Res.string.desktop_sync_cam_unavailable_desc,
                        )
                        else -> Triple(
                            Icons.Rounded.CameraAlt,
                            Res.string.desktop_sync_cam_prompt_title,
                            Res.string.desktop_sync_cam_prompt_desc,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (cameraState == DesktopCameraState.IDLE) {
                            InfinityButton(
                                text = stringResource(Res.string.desktop_sync_cam_start),
                                onClick = ::requestAndStartCamera,
                                enabled = enabled,
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Standard,
                                icon = Icons.Rounded.CameraAlt,
                                modifier = Modifier.testTag("desktop_sync_start_camera"),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = stringResource(Res.string.sync_scanner_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = effectiveError ?: stringResource(Res.string.desktop_sync_scanner_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (effectiveError != null) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.desktop_sync_pick_image),
                        onClick = ::pickQrImage,
                        enabled = enabled && !decoding,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Image,
                        modifier = Modifier.testTag("desktop_sync_pick_qr_image"),
                    )
                    InfinityButton(
                        text = "${stringResource(Res.string.desktop_sync_paste_image)} ⌘V",
                        onClick = ::pasteClipboardQr,
                        enabled = enabled && !decoding,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.ContentPaste,
                        modifier = Modifier.testTag("desktop_sync_paste_qr_image"),
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { manualExpanded = !manualExpanded }
                        .padding(vertical = 4.dp)
                        .testTag("desktop_sync_manual_toggle"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(Res.string.desktop_sync_manual_toggle),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (manualExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                AnimatedVisibility(
                    visible = manualExpanded,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfinityTextField(
                            value = manualPayload,
                            onValueChange = { manualPayload = it },
                            enabled = enabled,
                            singleLine = true,
                            textStyle = LocalTextStyle.current.forInput().copy(fontFamily = InfinityMonospace),
                            placeholder = { Text("infinitydeck://sync/…") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("desktop_sync_manual_input"),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.desktop_sync_manual_connect),
                            onClick = {
                                val payload = manualPayload.trim()
                                manualPayload = ""
                                if (payload.isNotEmpty()) {
                                    stopCameraSession()
                                    latestOnQrScanned(payload)
                                }
                            },
                            enabled = enabled && manualPayload.isNotBlank(),
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.testTag("desktop_sync_manual_connect"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopScannerReticleOverlay(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val animated = rememberAnimationsEnabled()
    val scanProgress = if (animated) {
        val transition = rememberInfiniteTransition(label = "desktop_sync_qr_scan_line")
        transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.86f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "desktop_sync_qr_scan_progress",
        ).value
    } else {
        0.46f
    }

    Canvas(modifier = modifier) {
        val corner = 24.dp.toPx()
        val stroke = 3.dp.toPx()
        drawLine(primary, Offset(0f, 0f), Offset(corner, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(0f, 0f), Offset(0f, corner), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(size.width - corner, 0f), Offset(size.width, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(size.width, 0f), Offset(size.width, corner), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(0f, size.height - corner), Offset(0f, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(0f, size.height), Offset(corner, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(size.width, size.height - corner), Offset(size.width, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(primary, Offset(size.width - corner, size.height), Offset(size.width, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(
            color = primary.copy(alpha = 0.68f),
            start = Offset(10.dp.toPx(), size.height * scanProgress),
            end = Offset(size.width - 10.dp.toPx(), size.height * scanProgress),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun bgraBytesToImageBitmap(bytes: ByteArray, width: Int, height: Int): ImageBitmap? {
    if (width <= 0 || height <= 0 || bytes.size < width * height * 4) return null
    val bitmap = SkiaBitmap()
    var handedOff = false
    return try {
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        if (!bitmap.installPixels(info, bytes, width * 4)) return null
        bitmap.setImmutable()
        val result = bitmap.asComposeImageBitmap()
        handedOff = true
        result
    } finally {
        if (!handedOff) runCatching { bitmap.close() }
    }
}

private fun resolvePickedLocalFile(pathOrUri: String): File? {
    val trimmed = pathOrUri.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.startsWith("file:", ignoreCase = true)) {
        runCatching { File(URI(trimmed)) }.getOrNull()
    } else {
        File(trimmed)
    }
}
