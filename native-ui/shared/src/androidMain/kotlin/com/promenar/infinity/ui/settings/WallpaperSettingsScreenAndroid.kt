package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import kotlinx.coroutines.CompletableDeferred

/** Android 兼容入口：保留原生 [ActivityResultContracts.PickVisualMedia] 图库选择器，提示优先走顶部悬浮胶囊，无宿主时回退 Toast。 */
@Composable
fun WallpaperSettingsScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    val app = context.applicationContext as InfinityApplication
    var pendingPick by remember { mutableStateOf<CompletableDeferred<Uri?>?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        pendingPick?.complete(uri)
        pendingPick = null
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingPick?.cancel()
            pendingPick = null
        }
    }

    WallpaperSettingsScreen(
        themePreferenceStore = app.themePreferenceStore,
        wallpaperAssetStore = app.wallpaperAssetStore,
        onNavigateBack = onNavigateBack,
        pickAndImportPhoto = { onImportStarted ->
            val deferred = CompletableDeferred<Uri?>()
            pendingPick?.cancel()
            pendingPick = deferred
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            val uri = deferred.await() ?: return@WallpaperSettingsScreen null
            onImportStarted()
            app.wallpaperAssetStore.importFromUri(uri)
        },
        onFallbackNotify = { message ->
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.SETTINGS)
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        },
    )
}
