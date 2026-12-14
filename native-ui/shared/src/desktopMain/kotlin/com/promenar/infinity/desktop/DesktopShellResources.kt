package com.promenar.infinity.desktop

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.sync.protocol.DesktopSyncQrCodec
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_appearance
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_close
import com.promenar.infinity.resources.desktop_commands
import com.promenar.infinity.resources.desktop_copy
import com.promenar.infinity.resources.desktop_inspector
import com.promenar.infinity.resources.desktop_library
import com.promenar.infinity.resources.desktop_menu_edit
import com.promenar.infinity.resources.desktop_menu_file
import com.promenar.infinity.resources.desktop_menu_new_chat
import com.promenar.infinity.resources.desktop_menu_preferences
import com.promenar.infinity.resources.desktop_menu_view
import com.promenar.infinity.resources.desktop_menu_workspace
import com.promenar.infinity.resources.desktop_paste
import com.promenar.infinity.resources.desktop_recording
import com.promenar.infinity.resources.desktop_settings
import com.promenar.infinity.resources.desktop_sync
import com.promenar.infinity.resources.desktop_theater
import com.promenar.infinity.resources.desktop_title
import com.promenar.infinity.ui.common.motion.ComposerHaloAgslSource
import com.promenar.infinity.ui.common.motion.PlatformRuntimeShader
import com.promenar.infinity.ui.common.motion.createPlatformRuntimeShader
import org.jetbrains.compose.resources.stringResource

data class DesktopShellStrings(
    val title: String,
    val file: String,
    val edit: String,
    val view: String,
    val workspace: String,
    val close: String,
    val copy: String,
    val paste: String,
    val inspector: String,
    val appearance: String,
    val commands: String,
    val workspaces: List<String>,
    val library: String = "Library",
    val newChat: String = "New Chat",
    val preferences: String = "Preferences…",
)

@Composable
fun desktopShellStrings(): DesktopShellStrings = DesktopShellStrings(
    title = stringResource(Res.string.desktop_title),
    file = stringResource(Res.string.desktop_menu_file),
    edit = stringResource(Res.string.desktop_menu_edit),
    view = stringResource(Res.string.desktop_menu_view),
    workspace = stringResource(Res.string.desktop_menu_workspace),
    close = stringResource(Res.string.desktop_close),
    copy = stringResource(Res.string.desktop_copy),
    paste = stringResource(Res.string.desktop_paste),
    inspector = stringResource(Res.string.desktop_inspector),
    appearance = stringResource(Res.string.desktop_appearance),
    commands = stringResource(Res.string.desktop_commands),
    workspaces = listOf(
        stringResource(Res.string.desktop_chat), stringResource(Res.string.desktop_theater),
        stringResource(Res.string.desktop_recording), stringResource(Res.string.desktop_sync),
        stringResource(Res.string.desktop_settings),
    ),
    library = stringResource(Res.string.desktop_library),
    newChat = stringResource(Res.string.desktop_menu_new_chat),
    preferences = stringResource(Res.string.desktop_menu_preferences),
)

/** 桌面和 Android 原样共用浮岛光晕的 AGSL/SkSL 源码。 */
fun createDesktopComposerHalo(): PlatformRuntimeShader =
    checkNotNull(createPlatformRuntimeShader(ComposerHaloAgslSource))

/** 样张可扫读，配对内容使用保留域名，避免指向真实设备。 */
fun desktopPrototypePairingMatrix(): Array<BooleanArray> =
    DesktopSyncQrCodec.encodeQrMatrix("https://example.invalid/infinity-deck/pairing-preview", 41)
