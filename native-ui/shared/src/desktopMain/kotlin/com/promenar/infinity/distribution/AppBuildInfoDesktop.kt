package com.promenar.infinity.distribution

import com.promenar.infinity.data.local.inference.LocalHardwareProfile

actual object AppBuildInfo {
    actual val debug: Boolean get() = System.getProperty("infinity.debug")?.toBooleanStrictOrNull() ?: false
    actual val versionCode: Int = DesktopGeneratedBuildInfo.VERSION_CODE
    /** 桌面端展示版本号与打包产物 Info.plist 的 `packageVersion`（`1.<次>.<补丁>`）单源一致；若未来启用桌面检查更新，需按桌面发行线比对。 */
    actual val versionName: String = DesktopGeneratedBuildInfo.VERSION_NAME
    actual val distribution: String = "desktop"
    actual val allFilesAccessAvailable: Boolean = true
    actual val exactAlarmAvailable: Boolean = false
    actual val localInferenceAvailable: Boolean get() = LocalHardwareProfile.isAppleSiliconMac()
    actual val gitCommitShort: String get() = System.getProperty("infinity.gitCommit") ?: DesktopGeneratedBuildInfo.GIT_COMMIT_SHORT
    actual val githubOAuthClientId: String get() = System.getProperty("infinity.githubOAuthClientId") ?: DesktopGeneratedBuildInfo.GITHUB_OAUTH_CLIENT_ID
    actual val isDesktop: Boolean = true
}
