package com.promenar.infinity.ui.sync

import android.content.Context
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.qrcode.QRCodeReader
import com.promenar.infinity.R
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun SyncQrScannerCard(
    cameraGranted: Boolean,
    invalidCodeHint: Boolean,
    onRequestCameraPermission: () -> Unit,
    onQrScanned: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
                    .background(if (cameraGranted) InfinityPureBlack else scheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (cameraGranted) {
                    CameraXQrPreview(
                        onCameraBound = { camera ->
                            boundCamera = camera
                            hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                        },
                        onCodeDetected = onQrScanned,
                        modifier = Modifier.fillMaxSize(),
                    )
                    ScannerReticleOverlay(modifier = Modifier.size(184.dp))
                    if (hasFlashUnit) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                        ) {
                            InfinityIconButton(
                                icon = if (torchEnabled) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                                contentDescription = stringResource(
                                    if (torchEnabled) R.string.sync_scanner_torch_off_cd else R.string.sync_scanner_torch_on_cd,
                                ),
                                onClick = {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    runCatching { boundCamera?.cameraControl?.enableTorch(next) }
                                },
                                variant = InfinityIconButtonVariant.Surface,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.sync_scanner_permission_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.sync_scanner_permission_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityButton(
                            text = stringResource(R.string.sync_action_grant_camera),
                            onClick = onRequestCameraPermission,
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            icon = Icons.Rounded.QrCodeScanner,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.sync_scanner_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        if (invalidCodeHint) R.string.sync_scanner_invalid_code else R.string.sync_scanner_hint,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (invalidCodeHint) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val animated = rememberAnimationsEnabled()
    val scanProgress = if (animated) {
        val transition = rememberInfiniteTransition(label = "sync_qr_scan_line")
        transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.86f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sync_qr_scan_progress",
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

@Composable
private fun CameraXQrPreview(
    onCameraBound: (Camera) -> Unit,
    onCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestCallback by rememberUpdatedState(onCodeDetected)
    val latestBound by rememberUpdatedState(onCameraBound)
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val paused = remember { AtomicBoolean(false) }

    DisposableEffect(lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null
        val reader = QRCodeReader()
        future.addListener(
            {
                val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
                providerRef = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { proxy ->
                    analyzeSyncFrame(
                        proxy = proxy,
                        reader = reader,
                        paused = paused,
                        context = context,
                        onDetected = { text -> latestCallback(text) },
                    )
                }
                runCatching {
                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                    latestBound(camera)
                }
            },
            mainExecutor,
        )
        onDispose {
            paused.set(true)
            runCatching { providerRef?.unbindAll() }
            executor.shutdownNow()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

private fun analyzeSyncFrame(
    proxy: ImageProxy,
    reader: QRCodeReader,
    paused: AtomicBoolean,
    context: Context,
    onDetected: (String) -> Unit,
) {
    try {
        if (paused.get()) return
        val yPlane = proxy.planes.firstOrNull() ?: return
        val width = proxy.width
        val height = proxy.height
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val buffer = yPlane.buffer
        val luma = ByteArray(width * height)
        if (pixelStride == 1 && rowStride == width) {
            buffer.rewind()
            buffer.get(luma)
        } else {
            val row = ByteArray(rowStride)
            for (y in 0 until height) {
                val start = y * rowStride
                if (start + rowStride <= buffer.capacity()) {
                    buffer.position(start)
                    buffer.get(row, 0, rowStride)
                    for (x in 0 until width) {
                        luma[y * width + x] = row[x * pixelStride]
                    }
                }
            }
        }
        val decoded = SyncQrGraphics.decodeLumaQr(luma, width, height, reader) ?: return
        if (decoded.startsWith("infinitydeck://sync/")) {
            if (paused.compareAndSet(false, true)) {
                ContextCompat.getMainExecutor(context).execute { onDetected(decoded) }
            }
        } else {
            ContextCompat.getMainExecutor(context).execute { onDetected(decoded) }
        }
    } finally {
        proxy.close()
    }
}
