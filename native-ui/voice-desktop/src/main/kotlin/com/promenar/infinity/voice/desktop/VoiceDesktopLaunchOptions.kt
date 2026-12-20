package com.promenar.infinity.voice.desktop

import java.io.File

/**
 * Infinity Voice macOS 桌面客户端启动参数模型：
 * 支持命令行标志与 `-Dinfinity.voice.desktop.*` 系统属性双通道注入，便于本地调试与无污染端到端验收。
 */
internal data class VoiceDesktopLaunchOptions(
    val baseDir: File? = null,
    val ephemeral: Boolean = false,
    val darkTheme: Boolean? = null,
    val initialSessionId: String? = null,
    val importFiles: List<File> = emptyList(),
    val autoStartRecording: Boolean = false,
    val disableTray: Boolean = false,
) {
    /** 首个启动自动导入的外部音视频文件（无则为 `null`）。 */
    val importFile: File?
        get() = importFiles.firstOrNull()

    /** 是否启用原生状态栏菜单图标（一次性验收沙箱默认关闭托盘驻留）。 */
    val enableSystemTray: Boolean
        get() = !ephemeral && !disableTray
}

internal object VoiceDesktopLaunchPropertyKeys {
    const val BASE_DIR = "infinity.voice.desktop.baseDir"
    const val EPHEMERAL = "infinity.voice.desktop.ephemeral"
    const val LIGHT = "infinity.voice.desktop.light"
    const val DARK = "infinity.voice.desktop.dark"
    const val OPEN_SESSION = "infinity.voice.desktop.openSession"
    const val IMPORT_FILE = "infinity.voice.desktop.importFile"
    const val AUTO_START_RECORDING = "infinity.voice.desktop.autoStartRecording"
    const val NO_TRAY = "infinity.voice.desktop.noTray"
}

internal fun parseVoiceDesktopLaunchOptions(
    args: Array<String>,
    systemProperties: (String) -> String? = System::getProperty,
): VoiceDesktopLaunchOptions {
    fun propText(key: String): String? = systemProperties(key)?.trim()?.takeIf(String::isNotEmpty)
    fun propFlag(key: String): Boolean = systemProperties(key)?.trim()?.equals("true", ignoreCase = true) == true

    var baseDirPath = propText(VoiceDesktopLaunchPropertyKeys.BASE_DIR)
    var ephemeral = propFlag(VoiceDesktopLaunchPropertyKeys.EPHEMERAL)
    val propLight = propFlag(VoiceDesktopLaunchPropertyKeys.LIGHT)
    val propDark = propFlag(VoiceDesktopLaunchPropertyKeys.DARK)
    var themeFromPropsConflict = propLight && propDark
    var darkTheme: Boolean? = when {
        propDark && !propLight -> true
        propLight && !propDark -> false
        else -> null
    }
    var openSessionId = propText(VoiceDesktopLaunchPropertyKeys.OPEN_SESSION)
    val importFilePaths = mutableListOf<String>()
    propText(VoiceDesktopLaunchPropertyKeys.IMPORT_FILE)?.let(importFilePaths::add)
    var autoStartRecording = propFlag(VoiceDesktopLaunchPropertyKeys.AUTO_START_RECORDING)
    var disableTray = propFlag(VoiceDesktopLaunchPropertyKeys.NO_TRAY)

    fun readRequiredValue(flag: String, index: Int): String {
        val raw = args.getOrNull(index + 1)?.trim()
        require(!raw.isNullOrEmpty() && !raw.startsWith("--")) {
            "请为 $flag 指定有效参数值"
        }
        return raw
    }

    fun readInlineValue(flag: String, rawArg: String): String {
        val value = rawArg.substringAfter("$flag=").trim()
        require(value.isNotEmpty()) {
            "请为 $flag 指定有效参数值"
        }
        return value
    }

    var index = 0
    while (index < args.size) {
        when (val arg = args[index]) {
            "--base-dir" -> {
                baseDirPath = readRequiredValue("--base-dir", index)
                index += 2
            }
            "--ephemeral" -> {
                ephemeral = true
                index += 1
            }
            "--light" -> {
                darkTheme = false
                themeFromPropsConflict = false
                index += 1
            }
            "--dark" -> {
                darkTheme = true
                themeFromPropsConflict = false
                index += 1
            }
            "--system-theme" -> {
                darkTheme = null
                themeFromPropsConflict = false
                index += 1
            }
            "--open-session" -> {
                openSessionId = readRequiredValue("--open-session", index)
                index += 2
            }
            "--import-file" -> {
                importFilePaths += readRequiredValue("--import-file", index)
                index += 2
            }
            "--auto-start-recording", "--start-recording" -> {
                autoStartRecording = true
                index += 1
            }
            "--no-tray" -> {
                disableTray = true
                index += 1
            }
            else -> when {
                arg.startsWith("--base-dir=") -> {
                    baseDirPath = readInlineValue("--base-dir", arg)
                    index += 1
                }
                arg.startsWith("--open-session=") -> {
                    openSessionId = readInlineValue("--open-session", arg)
                    index += 1
                }
                arg.startsWith("--import-file=") -> {
                    importFilePaths += readInlineValue("--import-file", arg)
                    index += 1
                }
                else -> {
                    // 忽略 macOS LaunchServices 注入的 -psn_* 等宿主参数。
                    index += 1
                }
            }
        }
    }

    require(!themeFromPropsConflict) {
        "系统属性 ${VoiceDesktopLaunchPropertyKeys.LIGHT} 与 ${VoiceDesktopLaunchPropertyKeys.DARK} 不能同时设为 true"
    }

    return VoiceDesktopLaunchOptions(
        baseDir = baseDirPath?.let(::File),
        ephemeral = ephemeral,
        darkTheme = darkTheme,
        initialSessionId = openSessionId,
        importFiles = importFilePaths.map(::File),
        autoStartRecording = autoStartRecording,
        disableTray = disableTray,
    )
}
