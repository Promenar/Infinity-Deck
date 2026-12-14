package com.promenar.infinity.desktop.nativebridge

/** macOS 摄像头权限状态，对应 `AVAuthorizationStatus`。 */
enum class MacCameraAuthStatus {
    NOT_DETERMINED,
    RESTRICTED,
    DENIED,
    AUTHORIZED,
    UNAVAILABLE,
}

/** 摄像头权限异步回调接口（由 JNI 原生代码调用）。 */
interface MacCameraPermissionCallback {
    fun onPermissionResult(granted: Boolean)
}

/** 摄像头实时帧与二维码识别监听接口（由 JNI 原生代码调用）。 */
interface MacQrCameraListener {
    fun onFrame(bgraBytes: ByteArray, width: Int, height: Int)
    fun onQrDetected(payload: String)
    fun onError(message: String)
}

/** macOS 前置摄像头 + Apple Vision 二维码识别原生桥。 */
object MacQrCameraBridge {
    fun load(): Boolean = runCatching {
        NativeDylibLoader.load("maccamera")
        true
    }.getOrDefault(false)

    fun currentAuthStatus(): MacCameraAuthStatus {
        if (!load()) return MacCameraAuthStatus.UNAVAILABLE
        return when (runCatching { authorizationStatus() }.getOrDefault(-1)) {
            0 -> MacCameraAuthStatus.NOT_DETERMINED
            1 -> MacCameraAuthStatus.RESTRICTED
            2 -> MacCameraAuthStatus.DENIED
            3 -> MacCameraAuthStatus.AUTHORIZED
            else -> MacCameraAuthStatus.UNAVAILABLE
        }
    }

    fun isCameraAvailable(): Boolean = load() && runCatching { hasCamera() }.getOrDefault(false)

    @JvmStatic external fun authorizationStatus(): Int
    @JvmStatic external fun hasCamera(): Boolean
    @JvmStatic external fun requestPermission(callback: MacCameraPermissionCallback)
    @JvmStatic external fun startSession(listener: MacQrCameraListener): Long
    @JvmStatic external fun stopSession(handle: Long)
    @JvmStatic external fun decodeQrFromImageFile(path: String): String?
    @JvmStatic external fun decodeQrFromImageBytes(encodedBytes: ByteArray): String?
}
