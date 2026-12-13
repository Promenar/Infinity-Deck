package com.promenar.infinity.ui.common.network

import androidx.compose.runtime.Composable

/** 系统“移除动画”或桌面“减弱动态效果”开启时返回 false，供全站动效原语统一降级。 */
@Composable
fun rememberAnimationsEnabled(): Boolean = platformRememberAnimationsEnabled()

@Composable
internal expect fun platformRememberAnimationsEnabled(): Boolean
