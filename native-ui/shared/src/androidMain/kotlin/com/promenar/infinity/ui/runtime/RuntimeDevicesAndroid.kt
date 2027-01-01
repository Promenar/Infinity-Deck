package com.promenar.infinity.ui.runtime

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.promenar.infinity.ui.sync.SyncQrScannerCard

@Composable
internal actual fun RuntimeDevicesScanner(invalid: Boolean, onScanned: (String) -> Unit) {
    val context = LocalContext.current
    val permission = Manifest.permission.CAMERA
    var granted by remember(context) {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    SyncQrScannerCard(cameraGranted = granted, invalidCodeHint = invalid,
        onRequestCameraPermission = { launcher.launch(permission) }, onQrScanned = onScanned)
}
