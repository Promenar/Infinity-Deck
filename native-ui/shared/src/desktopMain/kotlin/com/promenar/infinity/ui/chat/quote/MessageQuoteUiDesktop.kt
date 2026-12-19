package com.promenar.infinity.ui.chat.quote

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import com.promenar.infinity.ui.common.toDesktopRawItem
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable

private class DesktopCopyActionHolder {
    var onClick: ((TextContextMenuSession) -> Unit)? = null
}

internal actual fun extractQuoteClipEntryText(clipEntry: ClipEntry?): CharSequence? = runCatching {
    val transferable = clipEntry?.nativeClipEntry as? Transferable ?: return null
    if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
        transferable.getTransferData(DataFlavor.stringFlavor) as? CharSequence
    } else {
        null
    }
}.getOrNull()

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun Modifier.quotableSelectionContextMenu(
    label: String,
    clipboard: QuoteCapturingClipboard,
    onCapturedText: (String) -> Unit,
): Modifier {
    val copyAction = remember { DesktopCopyActionHolder() }
    return this
        .appendTextContextMenuComponents {
            item(key = QuoteMenuItemKey, label = label) {
                val copy = copyAction.onClick
                if (copy == null) {
                    close()
                } else {
                    clipboard.captureNext(onText = onCapturedText)
                    copy(this)
                }
            }
        }
        .filterTextContextMenuComponents { component ->
            if (component.key == TextContextMenuKeys.CopyKey) {
                val raw = component.toDesktopRawItem()
                copyAction.onClick = if (raw != null && raw.enabled) raw.onClick else null
            }
            true
        }
}
