package com.promenar.infinity.ui.canvas

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.R

@Composable
internal actual fun rememberPlatformCanvasMessenger(): PlatformCanvasMessenger {
    val context = LocalContext.current
    return remember(context) { AndroidCanvasMessenger(context) }
}

private class AndroidCanvasMessenger(
    private val context: Context,
) : PlatformCanvasMessenger {
    override fun showActionFailed(detail: String) {
        Toast.makeText(
            context,
            context.getString(R.string.artifact_action_failed, detail),
            Toast.LENGTH_SHORT,
        ).show()
    }

    override fun showBatchPartialFailure(succeeded: Int, failed: Int) {
        Toast.makeText(
            context,
            context.getString(R.string.artifact_candidates_batch_partial_failed, succeeded, failed),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
