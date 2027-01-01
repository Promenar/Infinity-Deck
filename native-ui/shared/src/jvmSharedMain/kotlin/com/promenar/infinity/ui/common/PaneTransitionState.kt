package com.promenar.infinity.ui.common

import androidx.compose.runtime.compositionLocalOf

/**
 * 标记当前页面所在分栏是否正处于展开或收起过渡动画期。
 * 下游重型背景绘制、图表测宽与列表浮动选中态可在动画期间切换到零额外离屏分配的轻量路径，
 * 过渡结束后立即恢复稳态缓存；严禁借此做拉伸或低清降级。
 */
val LocalPaneTransitioning = compositionLocalOf { false }
