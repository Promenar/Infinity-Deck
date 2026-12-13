package com.promenar.infinity.ui.chat.components

/** 运行坞主文案的来源；具体文字在界面层按资源取得。 */
internal sealed interface RunDockLabel {
    data class Step(val title: String) : RunDockLabel
    data object Running : RunDockLabel
    data object WaitingApproval : RunDockLabel
    data object WaitingAnswer : RunDockLabel
    data object PlanCompleted : RunDockLabel
    data class Paused(val step: String) : RunDockLabel
    data object BackgroundOnly : RunDockLabel
    data class Board(val title: String) : RunDockLabel
}
