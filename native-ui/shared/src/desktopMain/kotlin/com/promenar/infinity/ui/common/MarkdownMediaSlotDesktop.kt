package com.promenar.infinity.ui.common

/** 桌面端默认媒体槽位，待 Wave 2 上浮工作区媒体组件后接入完整卡片与查看器。 */
private object DesktopMarkdownMediaSlot : MarkdownMediaSlot

internal actual fun defaultMarkdownMediaSlot(): MarkdownMediaSlot = DesktopMarkdownMediaSlot
