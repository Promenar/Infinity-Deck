package com.promenar.infinity.desktop.dragdrop

import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.DesktopDropRegistry
import com.promenar.infinity.ui.common.DesktopDropTargetHandler
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopWindowDropTargetTest {
    @Test
    fun `registry routes drag and drop to highest priority handler and clears previous hover`() {
        val registry = DesktopDropRegistry()
        var lowHover: DesktopDropPreview? = null
        var highHover: DesktopDropPreview? = null
        var lowDropped: List<File> = emptyList()
        var highDropped: List<File> = emptyList()

        val unregisterLow = registry.register(
            object : DesktopDropTargetHandler {
                override val priority: Int = 10
                override fun onDragChanged(preview: DesktopDropPreview?) { lowHover = preview }
                override fun onDrop(files: List<File>): Boolean { lowDropped = files; return true }
            },
        )
        val preview = DesktopDropPreview(files = listOf(File("/tmp/demo.png")))
        registry.dispatchDragChanged(preview)
        assertEquals(preview, lowHover)

        val unregisterHigh = registry.register(
            object : DesktopDropTargetHandler {
                override val priority: Int = 20
                override fun onDragChanged(preview: DesktopDropPreview?) { highHover = preview }
                override fun onDrop(files: List<File>): Boolean { highDropped = files; return true }
            },
        )
        registry.dispatchDragChanged(preview)
        assertNull(lowHover)
        assertEquals(preview, highHover)

        val dropped = listOf(File("/tmp/portrait.png"))
        assertTrue(registry.dispatchDrop(dropped))
        assertNull(highHover)
        assertTrue(lowDropped.isEmpty())
        assertEquals(dropped, highDropped)

        unregisterHigh()
        unregisterLow()
        assertFalse(registry.hasActiveTarget())
    }

    @Test
    fun `parseUriListFiles ignores comments non-file schemes and decodes percent encoded paths`() {
        val raw = """
            # comment line
            file:///Users/demo/Design%20Assets/report.pdf
            https://example.com/not-local.png
            file:///tmp/notes.md
        """.trimIndent()
        val parsed = DesktopWindowDropTarget.parseUriListFiles(raw)
        assertEquals(
            listOf(File("/Users/demo/Design Assets/report.pdf"), File("/tmp/notes.md")),
            parsed,
        )
    }
}
