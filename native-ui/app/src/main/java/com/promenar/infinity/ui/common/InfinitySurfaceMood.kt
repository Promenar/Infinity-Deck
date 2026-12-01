package com.promenar.infinity.ui.common

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 界面表面语境分层：
 * - [Standard]：首页、资料库、设置与常规管理页（采用熏黑前类 MD3 精修浮层与轻描边表单，适配密集列表与多控件区域）；
 * - [Obsidian]：会话页（聊天画布、毛玻璃浮岛、检视器及会话内弹层/菜单/弹窗保持完整黑曜石熏黑体系）。
 */
enum class InfinitySurfaceMood {
    Standard,
    Obsidian,
}

val LocalInfinitySurfaceMood = staticCompositionLocalOf { InfinitySurfaceMood.Standard }
