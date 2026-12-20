package com.promenar.infinity.voice.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.promenar.infinity.data.local.inference.LocalInferenceRuntimeGate
import com.promenar.infinity.recording.RecordingAndroidHostBridge
import com.promenar.infinity.recording.RecordingAndroidHostRegistry
import com.promenar.infinity.recording.RecordingController
import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import com.promenar.infinity.voice.runtime.createAndroidVoiceRuntimeGraph

/**
 * Infinity Voice Android 应用进程入口：
 * 1. 启动早期注册本地 GGUF 构建门控与轻量宿主桥接（确保磁贴、深链跳板、前台服务与后台重试随时可唤醒）；
 * 2. 延迟按需初始化完整 [VoiceRuntimeGraph]，避免无界面系统唤醒抢占主线程启动预算；
 * 3. 注册与维护 Android 启动器动态快捷方式及桌面固定快捷方式。
 */
public class VoiceApplication : Application() {

    public val brandConfig: VoiceBrandConfig by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        VoiceAndroidIntentParser.defaultBrandConfig()
    }

    @Volatile
    private var initializedRuntime: VoiceRuntimeGraph? = null

    public val runtimeGraph: VoiceRuntimeGraph by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createAndroidVoiceRuntimeGraph(
            context = this,
            brand = brandConfig,
            registerAndroidHostBridge = true,
            launchIntentFactory = { ctx, autoStart ->
                VoiceMainActivity.createLaunchIntent(context = ctx, autoStart = autoStart)
            },
        ).also { created ->
            initializedRuntime = created
        }
    }

    override fun onCreate() {
        super.onCreate()
        LocalInferenceRuntimeGate.registerHostBuildAvailability { BuildConfig.LOCAL_INFERENCE_AVAILABLE }
        installLazyRecordingHostBridge()
        registerDynamicShortcuts()
    }

    override fun onTerminate() {
        initializedRuntime?.close()
        super.onTerminate()
    }

    public fun isPinShortcutSupported(): Boolean =
        runCatching {
            getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true
        }.getOrDefault(false)

    public fun requestPinStartRecordingShortcut(context: Context): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!manager.isRequestPinShortcutSupported) return false
        return runCatching {
            val shortcut = ShortcutInfo.Builder(context, PINNED_SHORTCUT_START_RECORDING_ID)
                .setShortLabel(context.getString(R.string.voice_shortcut_start_short))
                .setLongLabel(context.getString(R.string.voice_shortcut_start_long))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_shortcut_record))
                .setIntent(VoiceMainActivity.createLaunchIntent(context = context, autoStart = true))
                .build()
            manager.requestPinShortcut(shortcut, null)
        }.getOrDefault(false)
    }

    private fun installLazyRecordingHostBridge() {
        RecordingAndroidHostRegistry.register(
            object : RecordingAndroidHostBridge {
                override val brandConfig: RecordingBrandConfig
                    get() = this@VoiceApplication.brandConfig.toRecordingBrandConfig()

                override fun controller(context: Context): RecordingController =
                    this@VoiceApplication.runtimeGraph.controller

                override fun createLaunchIntent(context: Context, autoStart: Boolean): Intent =
                    VoiceMainActivity.createLaunchIntent(context = context, autoStart = autoStart)
            },
        )
    }

    private fun registerDynamicShortcuts() {
        val manager = getSystemService(ShortcutManager::class.java) ?: return
        runCatching {
            val importShortcut = ShortcutInfo.Builder(this, DYNAMIC_SHORTCUT_IMPORT_MEDIA_ID)
                .setShortLabel(getString(R.string.voice_shortcut_import_short))
                .setLongLabel(getString(R.string.voice_shortcut_import_long))
                .setIcon(Icon.createWithResource(this, R.drawable.ic_shortcut_import))
                .setIntent(VoiceMainActivity.createLaunchIntent(context = this, openImportPicker = true))
                .build()
            manager.dynamicShortcuts = listOf(importShortcut)
        }
    }

    public companion object {
        public const val DYNAMIC_SHORTCUT_IMPORT_MEDIA_ID: String = "dynamic_import_media"
        public const val PINNED_SHORTCUT_START_RECORDING_ID: String = "pin_start_recording"

        public fun from(context: Context): VoiceApplication =
            context.applicationContext as VoiceApplication
    }
}
