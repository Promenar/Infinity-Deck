package com.promenar.infinity.ui.sync

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication

/** Android NavGraph 入口薄壳：装配权限申请与 CameraX 扫码槽位 [SyncQrScannerCard]，委托跨端 [CrossDeviceSyncScreen]。 */
@Composable
fun CrossDeviceSyncScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val viewModel: CrossDeviceSyncViewModel = viewModel(
        factory = CrossDeviceSyncViewModel.factory(app),
    )
    val hotspotPermission = remember(viewModel) { viewModel.hotspotPermission() }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var pendingHotspotStart by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        cameraGranted = granted
    }
    val hotspotPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.refreshEstimate()
        val granted = results[hotspotPermission] == true
        if (granted && pendingHotspotStart) {
            pendingHotspotStart = false
            viewModel.switchToHotspotAndSend()
        } else {
            pendingHotspotStart = false
        }
    }

    val launchHotspotOrRequestPermission: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, hotspotPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.switchToHotspotAndSend()
        } else {
            pendingHotspotStart = true
            val permissions = if (hotspotPermission == Manifest.permission.ACCESS_FINE_LOCATION) {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                arrayOf(hotspotPermission)
            }
            hotspotPermissionLauncher.launch(permissions)
        }
    }

    CrossDeviceSyncScreen(
        onNavigateBack = onNavigateBack,
        viewModel = viewModel,
        realtimeCoordinator = app.realtimeSyncCoordinator,
        scannerContent = { invalidCodeHint, onQrScanned ->
            SyncQrScannerCard(
                cameraGranted = cameraGranted,
                invalidCodeHint = invalidCodeHint,
                onRequestCameraPermission = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                onQrScanned = onQrScanned,
            )
        },
        onRequestHotspotSend = launchHotspotOrRequestPermission,
    )
}
