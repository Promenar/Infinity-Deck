package com.promenar.infinity.desktop.nativebridge

import com.promenar.infinity.recording.DesktopAudioInputDevice

enum class MacMicrophoneAuthStatus {
    NOT_DETERMINED,
    RESTRICTED,
    DENIED,
    AUTHORIZED,
    UNAVAILABLE,
}

/** 原生桥持有监听器至停止完成。回调须快速返回，释放会话由调用方完成。 */
internal interface MacAudioCaptureListener {
    fun onPcm(samples: ShortArray)
    fun onError(message: String)
}

internal interface MacAudioCaptureBackend {
    fun authorizationStatus(): MacMicrophoneAuthStatus
    fun requestAuthorization(timeoutMs: Long = 30_000L): Boolean
    fun listInputDevices(): List<DesktopAudioInputDevice>
    fun startCapture(deviceUniqueId: String?, listener: MacAudioCaptureListener): Long
    fun stopCapture(handle: Long)
}

internal object MacAudioBridge : MacAudioCaptureBackend {
    val isAvailable: Boolean by lazy {
        System.getProperty("os.name", "").startsWith("Mac") && runCatching {
            NativeDylibLoader.load("macaudio")
            nativeAuthorizationStatus()
        }.isSuccess
    }

    override fun authorizationStatus(): MacMicrophoneAuthStatus {
        if (!isAvailable) return MacMicrophoneAuthStatus.UNAVAILABLE
        return when (nativeAuthorizationStatus()) {
            0 -> MacMicrophoneAuthStatus.NOT_DETERMINED
            1 -> MacMicrophoneAuthStatus.RESTRICTED
            2 -> MacMicrophoneAuthStatus.DENIED
            3 -> MacMicrophoneAuthStatus.AUTHORIZED
            else -> MacMicrophoneAuthStatus.UNAVAILABLE
        }
    }

    /** 首次授权可能等待系统提示，调用方应在 IO 线程调用。 */
    override fun requestAuthorization(timeoutMs: Long): Boolean =
        isAvailable && nativeRequestAuthorization(timeoutMs)

    fun openMicrophonePrivacySettings(): Boolean =
        isAvailable && nativeOpenMicrophonePrivacySettings()

    override fun listInputDevices(): List<DesktopAudioInputDevice> =
        if (isAvailable) decodeInputDevices(nativeListInputDevices()) else emptyList()

    override fun startCapture(deviceUniqueId: String?, listener: MacAudioCaptureListener): Long =
        if (isAvailable) nativeStartCapture(deviceUniqueId, listener) else 0L

    override fun stopCapture(handle: Long) {
        if (handle != 0L) nativeStopCapture(handle)
    }

    /** JNI 按 ID、名称、厂商、默认标记返回每个设备，默认设备排在第一行。 */
    internal fun decodeInputDevices(fields: Array<String>): List<DesktopAudioInputDevice> =
        fields.asList().chunked(4).map { (id, name, manufacturer, isDefault) ->
            DesktopAudioInputDevice(name, manufacturer, id, isDefault == "1")
        }

    @JvmStatic private external fun nativeAuthorizationStatus(): Int
    @JvmStatic private external fun nativeRequestAuthorization(timeoutMs: Long): Boolean
    @JvmStatic private external fun nativeOpenMicrophonePrivacySettings(): Boolean
    @JvmStatic private external fun nativeListInputDevices(): Array<String>
    @JvmStatic private external fun nativeStartCapture(deviceUniqueId: String?, listener: MacAudioCaptureListener): Long
    @JvmStatic private external fun nativeStopCapture(handle: Long)
}
