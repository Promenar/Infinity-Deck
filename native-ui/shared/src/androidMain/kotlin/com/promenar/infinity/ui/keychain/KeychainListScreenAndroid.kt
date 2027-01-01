package com.promenar.infinity.ui.keychain

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Composable
internal actual fun rememberKeychainPlatformFeedback(): ((String) -> Unit)? {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(context, noticeController) {
        { message ->
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.SUCCESS, message, source = InfinityNoticeSource.KEYCHAIN)
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
internal actual fun rememberKeychainCount(): Int? {
    val context = LocalContext.current
    val application = context.applicationContext as InfinityApplication
    val items by remember(application) {
        application.keychainRepository.entries().map<List<KeychainItem>, List<KeychainItem>?> { it }.catch { emit(null) }
    }.collectAsState(initial = null)
    return items?.size
}
