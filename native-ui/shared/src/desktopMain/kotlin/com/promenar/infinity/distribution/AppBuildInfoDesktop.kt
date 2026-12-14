package com.promenar.infinity.distribution

actual object AppBuildInfo {
    actual val debug: Boolean get() = System.getProperty("infinity.debug")?.toBooleanStrictOrNull() ?: true
    actual val versionCode: Int = 348
    actual val versionName: String = "0.117.1-beta"
    actual val distribution: String = "desktop"
    actual val allFilesAccessAvailable: Boolean = true
    actual val exactAlarmAvailable: Boolean = false
    actual val localInferenceAvailable: Boolean = false
    actual val gitCommitShort: String get() = System.getProperty("infinity.gitCommit") ?: "desktop"
    actual val githubOAuthClientId: String get() = System.getProperty("infinity.githubOAuthClientId") ?: ""
    actual val isDesktop: Boolean = true
}
