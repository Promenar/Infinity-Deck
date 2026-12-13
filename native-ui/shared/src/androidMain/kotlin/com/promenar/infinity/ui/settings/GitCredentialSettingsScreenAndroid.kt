package com.promenar.infinity.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.promenar.infinity.R

/** Android 兼容入口：复制设备码并用系统浏览器打开验证页；只接受 https 的 github.com 地址。 */
internal fun openGitHubVerification(context: Context, verificationUri: String, userCode: String) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.github_login_code_label), userCode))
    val safeUri = Uri.parse(sanitizeGitHubVerificationUrl(verificationUri))
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, safeUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // 没有浏览器时代码已复制，用户可在其它设备打开验证页。
    }
}
