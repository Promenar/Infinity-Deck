package com.promenar.infinity.distribution

expect object AppBuildInfo {
    val debug: Boolean
    val versionCode: Int
    val versionName: String
    val distribution: String
    val allFilesAccessAvailable: Boolean
    val exactAlarmAvailable: Boolean
    val localInferenceAvailable: Boolean
    val gitCommitShort: String
    val githubOAuthClientId: String
    val isDesktop: Boolean
}
