package com.promenar.infinity.ui.runtime

import androidx.compose.runtime.Composable
import com.promenar.infinity.ui.sync.DesktopSyncQrScannerCard

@Composable
internal actual fun RuntimeDevicesScanner(invalid: Boolean, onScanned: (String) -> Unit) {
    DesktopSyncQrScannerCard(invalidCodeHint = invalid, onQrScanned = onScanned)
}
