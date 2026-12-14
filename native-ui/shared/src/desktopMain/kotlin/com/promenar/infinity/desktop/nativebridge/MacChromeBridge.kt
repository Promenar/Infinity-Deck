package com.promenar.infinity.desktop.nativebridge

object MacChromeBridge {
    const val STATUS_IDLE = 0
    const val STATUS_RUNNING = 1
    const val STATUS_APPROVAL = 2

    fun load() = NativeDylibLoader.load("macchrome")

    @JvmStatic external fun install(title: String)
    @JvmStatic external fun refreshChrome(title: String)
    @JvmStatic external fun isMaterialActive(): Boolean
    @JvmStatic external fun systemReduceTransparency(): Boolean
    @JvmStatic external fun setTrafficLights(x: Double, y: Double)
    @JvmStatic external fun setMaterialRect(x: Double, y: Double, width: Double, height: Double, radius: Double, visible: Boolean)
    @JvmStatic external fun setBaseColor(argb: Int)
    @JvmStatic external fun setAppearance(mode: Int)
    @JvmStatic external fun systemDark(): Boolean
    @JvmStatic external fun systemReduceMotion(): Boolean
    @JvmStatic external fun setDragRegions(spec: String)
    @JvmStatic external fun activate()
    @JvmStatic external fun hideWindow()
    @JvmStatic external fun setKeepAliveActive(active: Boolean, reason: String)
    @JvmStatic external fun updateStatusItem(
        statusLevel: Int,
        summary: String,
        metrics: String,
        showLabel: String,
        newChatLabel: String,
        backgroundLabel: String,
        quitLabel: String,
    )
    @JvmStatic external fun removeStatusItem()
    @JvmStatic external fun waitHostEvent(timeoutMs: Int): String?
    @JvmStatic external fun requestNotificationPermission()
    @JvmStatic external fun postNotification(identifier: String, title: String, body: String, sessionId: String)
    @JvmStatic external fun setLaunchAtLogin(enabled: Boolean): Boolean
    @JvmStatic external fun isLaunchAtLoginEnabled(): Boolean
    @JvmStatic external fun runtimeInfo(): String
}
