package com.promenar.infinity.domain.model

import kotlinx.serialization.Serializable

/** 会话固定的执行环境；空值由调用方保留为尚未选择，不回退为内置模式。 */
@Serializable
enum class SessionRunMode {
    LINUX,
    BUILTIN;

    companion object {
        fun fromStored(value: String?): SessionRunMode? = entries.firstOrNull { it.name == value }
    }
}

/**
 * 按当前平台能力映射运行态执行模式：
 * 不支持内置 proot Linux 的平台（如 macOS 桌面端）在运行期将持久化的 `LINUX` 会话等效为 `BUILTIN` 宿主沙箱执行，
 * 不改写 Room 中原始 `run_mode` 字段，确保跨端双向同步回手机后原模式无损。
 */
fun SessionRunMode?.effectiveForPlatform(
    supportsLocalLinuxRuntime: Boolean = com.promenar.infinity.platform.defaultPlatformCapabilities().supportsLocalLinuxRuntime,
): SessionRunMode? = if (!supportsLocalLinuxRuntime && this == SessionRunMode.LINUX) SessionRunMode.BUILTIN else this
