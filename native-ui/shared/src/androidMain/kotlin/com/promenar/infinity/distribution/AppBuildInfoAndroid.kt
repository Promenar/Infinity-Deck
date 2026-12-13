package com.promenar.infinity.distribution

import com.promenar.infinity.BuildConfig

actual object AppBuildInfo {
    actual val debug: Boolean get() = BuildConfig.DEBUG
    actual val versionCode: Int get() = BuildConfig.VERSION_CODE
    actual val versionName: String get() = BuildConfig.VERSION_NAME
    actual val distribution: String get() = BuildConfig.DISTRIBUTION
    actual val allFilesAccessAvailable: Boolean get() = BuildConfig.ALL_FILES_ACCESS_AVAILABLE
    actual val exactAlarmAvailable: Boolean get() = BuildConfig.EXACT_ALARM_AVAILABLE
    actual val localInferenceAvailable: Boolean get() = BuildConfig.LOCAL_INFERENCE_AVAILABLE
    actual val gitCommitShort: String get() = BuildConfig.GIT_COMMIT_SHORT
    actual val githubOAuthClientId: String get() = BuildConfig.GITHUB_OAUTH_CLIENT_ID
    actual val isDesktop: Boolean = false
}
