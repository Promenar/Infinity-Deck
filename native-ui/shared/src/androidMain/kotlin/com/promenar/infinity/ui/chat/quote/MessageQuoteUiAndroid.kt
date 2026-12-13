package com.promenar.infinity.ui.chat.quote

import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry

private class AndroidCopyActionHolder {
    var onClick: ((TextContextMenuSession) -> Unit)? = null
}

internal actual fun extractQuoteClipEntryText(clipEntry: ClipEntry?): CharSequence? =
    clipEntry?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text

@Composable
internal actual fun Modifier.quotableSelectionContextMenu(
    label: String,
    clipboard: QuoteCapturingClipboard,
    onCapturedText: (String) -> Unit,
): Modifier {
    val copyAction = remember { AndroidCopyActionHolder() }
    return this
        .appendTextContextMenuComponents {
            item(key = QuoteMenuItemKey, label = label) {
                val session = this
                val copy = copyAction.onClick
                if (copy == null) {
                    session.close()
                } else {
                    clipboard.captureNext(onText = onCapturedText)
                    copy(session)
                }
            }
        }
        .filterTextContextMenuComponents { component ->
            if (component.key == TextContextMenuKeys.CopyKey && component is TextContextMenuItem) {
                copyAction.onClick = component.onClick
            }
            true
        }
}
