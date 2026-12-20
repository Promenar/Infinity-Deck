package com.promenar.infinity.recording

import android.content.Context
import android.content.Intent
import com.promenar.infinity.recording.contracts.RecordingBrandConfig

/**
 * Android 录音系统入口（前台服务、快捷设置磁贴、深链跳板与后台重试任务）的宿主桥接契约。
 *
 * 宿主应用在 `Application.onCreate()` 早期通过 [RecordingAndroidHostRegistry.register] 注入实现，
 * 使 `:core-recording` 无需引用宿主 `Application` 或界面 `Activity` 即可驱动系统级入口。
 */
public interface RecordingAndroidHostBridge {
    public val brandConfig: RecordingBrandConfig
        get() = RecordingBrandConfig()

    public fun controller(context: Context): RecordingController

    public fun createLaunchIntent(context: Context, autoStart: Boolean = false): Intent
}

public object RecordingAndroidHostRegistry {
    @Volatile
    private var current: RecordingAndroidHostBridge? = null

    public fun register(bridge: RecordingAndroidHostBridge) {
        current = bridge
    }

    public fun getOrNull(): RecordingAndroidHostBridge? = current

    public fun require(): RecordingAndroidHostBridge =
        checkNotNull(current) { "RecordingAndroidHostBridge 尚未在 Application.onCreate() 中注册" }

    public fun resetForTesting() {
        current = null
    }
}
