package com.promenar.infinity.ui.chat

import com.promenar.infinity.R

/** Android 兼容入口：保留原始 `@StringRes Int` 映射，供既有宿主契约单测与 Android 调用方使用。 */
internal fun ChatPage.inspectorTabLabelRes(): Int = when (this) {
    ChatPage.Run -> R.string.chat_inspector_tab_overview
    ChatPage.Execution -> R.string.chat_inspector_tab_execution
    ChatPage.Explorer -> R.string.chat_inspector_tab_resources
    ChatPage.Git -> R.string.chat_inspector_tab_git
    ChatPage.Browser -> R.string.chat_inspector_tab_browser
    ChatPage.Canvas -> R.string.chat_inspector_tab_canvas
    ChatPage.State -> R.string.chat_inspector_tab_state
    ChatPage.Production -> R.string.chat_inspector_tab_production
}
