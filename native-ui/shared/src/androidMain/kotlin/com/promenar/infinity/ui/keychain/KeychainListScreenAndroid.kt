package com.promenar.infinity.ui.keychain

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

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
    val count by produceState<Int?>(initialValue = null, application) {
        val entriesFlow = try {
            withContext(Dispatchers.IO) { application.keychainRepository.entries() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return@produceState
        entriesFlow
            .map<List<KeychainItem>, Int?> { it.size }
            .catch { emit(null) }
            .flowOn(Dispatchers.IO)
            .collect { value = it }
    }
    return count
}
