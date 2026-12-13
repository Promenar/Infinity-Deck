package com.promenar.infinity.desktop.nativebridge

object MacChromeBridge {
    fun load() = NativeDylibLoader.load("macchrome")

    @JvmStatic external fun install(title: String)
    @JvmStatic external fun setTrafficLights(x: Double, y: Double)
    @JvmStatic external fun setMaterialRect(x: Double, y: Double, width: Double, height: Double, radius: Double, visible: Boolean)
    @JvmStatic external fun setBaseColor(argb: Int)
    @JvmStatic external fun setAppearance(mode: Int)
    @JvmStatic external fun systemDark(): Boolean
    @JvmStatic external fun systemReduceMotion(): Boolean
    @JvmStatic external fun setDragRegions(spec: String)
    @JvmStatic external fun activate()
    @JvmStatic external fun runtimeInfo(): String
}
