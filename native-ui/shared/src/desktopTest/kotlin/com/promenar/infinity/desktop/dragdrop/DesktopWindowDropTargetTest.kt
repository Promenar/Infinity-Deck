package com.promenar.infinity.desktop.dragdrop

import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.DesktopDropRegistry
import com.promenar.infinity.ui.common.DesktopDropTargetHandler
import java.awt.Canvas
import java.awt.Image
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DnDConstants
import java.awt.image.BaseMultiResolutionImage
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.StringReader
import java.net.URL
import javax.imageio.ImageIO
import javax.swing.JFrame
import javax.swing.JPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test
    fun `extractor handles text uri-list InputStream Reader and file URL flavors from macOS apps`() {
        val streamFlavor = DataFlavor("text/uri-list;class=java.io.InputStream")
        val streamTransferable = singleFlavorTransferable(
            streamFlavor,
            ByteArrayInputStream("file:///tmp/from-stream%20file.png\n".toByteArray(Charsets.UTF_8)),
        )
        assertTrue(DesktopTransferableExtractor.supportsDropFlavors(streamTransferable.transferDataFlavors))
        assertEquals(listOf(File("/tmp/from-stream file.png")), DesktopWindowDropTarget.extractFileListOnly(streamTransferable))

        val readerFlavor = DataFlavor("text/uri-list;class=java.io.Reader")
        val readerTransferable = singleFlavorTransferable(
            readerFlavor,
            StringReader("file:///tmp/from-reader.md\n"),
        )
        assertEquals(listOf(File("/tmp/from-reader.md")), DesktopWindowDropTarget.extractFileListOnly(readerTransferable))

        val urlFlavor = DataFlavor("application/x-java-url;class=java.net.URL")
        val urlTransferable = singleFlavorTransferable(urlFlavor, URL("file:///tmp/from-url.pdf"))
        assertTrue(DesktopTransferableExtractor.supportsDropFlavors(urlTransferable.transferDataFlavors))
        assertEquals(listOf(File("/tmp/from-url.pdf")), DesktopWindowDropTarget.extractFileListOnly(urlTransferable))
    }

    @Test
    fun `extractor handles image png stream and macOS Retina MultiResolutionImage cleanly`() {
        val small = BufferedImage(16, 12, BufferedImage.TYPE_INT_ARGB)
        val retina = BufferedImage(64, 48, BufferedImage.TYPE_INT_ARGB)
        val pngBytes = ByteArrayOutputStream().also { ImageIO.write(retina, "png", it) }.toByteArray()

        val pngStreamFlavor = DataFlavor("image/png;class=java.io.InputStream")
        val pngTransferable = singleFlavorTransferable(pngStreamFlavor, ByteArrayInputStream(pngBytes))
        assertTrue(DesktopTransferableExtractor.supportsDropFlavors(pngTransferable.transferDataFlavors))
        assertTrue(DesktopTransferableExtractor.hasClipboardImages(pngTransferable))
        val droppedFromStream = DesktopWindowDropTarget.extractDroppedFiles(pngTransferable)
        assertEquals(1, droppedFromStream.size)
        assertTrue(droppedFromStream.first().isFile && droppedFromStream.first().length() > 0L)
        droppedFromStream.first().delete()

        val multiRes: Image = BaseMultiResolutionImage(small, retina)
        val materialized = DesktopTransferableExtractor.materializeAwtImage(multiRes)
        assertNotNull(materialized)
        assertEquals(64, materialized!!.width)
        assertEquals(48, materialized.height)

        val imageTransferable = singleFlavorTransferable(DataFlavor.imageFlavor, multiRes)
        val clipboardFiles = DesktopTransferableExtractor.extractClipboardImageFiles(imageTransferable)
        assertEquals(1, clipboardFiles.size)
        assertTrue(clipboardFiles.first().isFile && clipboardFiles.first().length() > 0L)
        clipboardFiles.first().delete()
    }

    @Test
    fun `extractor reads plain text from both stringFlavor and text plain Reader flavor`() {
        val stringTransferable = singleFlavorTransferable(DataFlavor.stringFlavor, "来自系统剪贴板的文本")
        assertTrue(DesktopTransferableExtractor.hasClipboardText(stringTransferable))
        assertEquals("来自系统剪贴板的文本", DesktopTransferableExtractor.readClipboardPlainText(stringTransferable))

        val readerFlavor = DataFlavor("text/plain;class=java.io.Reader")
        val readerTransferable = singleFlavorTransferable(readerFlavor, StringReader("外部应用纯文本流"))
        assertTrue(DesktopTransferableExtractor.hasClipboardText(readerTransferable))
        assertEquals("外部应用纯文本流", DesktopTransferableExtractor.readClipboardPlainText(readerTransferable))
    }

    @Test
    fun `resolveAcceptedDropAction accepts COPY MOVE and LINK without rejecting non-copy macOS sources`() {
        assertEquals(
            DnDConstants.ACTION_COPY,
            DesktopWindowDropTarget.resolveAcceptedDropAction(DnDConstants.ACTION_MOVE, DnDConstants.ACTION_COPY_OR_MOVE),
        )
        assertEquals(
            DnDConstants.ACTION_MOVE,
            DesktopWindowDropTarget.resolveAcceptedDropAction(DnDConstants.ACTION_MOVE, DnDConstants.ACTION_MOVE),
        )
        assertEquals(
            DnDConstants.ACTION_LINK,
            DesktopWindowDropTarget.resolveAcceptedDropAction(DnDConstants.ACTION_LINK, DnDConstants.ACTION_LINK),
        )
        assertEquals(
            DnDConstants.ACTION_LINK,
            DesktopWindowDropTarget.resolveAcceptedDropAction(DnDConstants.ACTION_NONE, DnDConstants.ACTION_LINK),
        )
    }

    @Test
    fun `attach covers nested components beyond depth 3 and restores clean state on close`() {
        if (java.awt.GraphicsEnvironment.isHeadless()) return
        val frame = JFrame()
        val level1 = JPanel()
        val level2 = JPanel()
        val level3 = JPanel()
        val level4 = JPanel()
        val deepCanvas = Canvas()
        level4.add(deepCanvas)
        level3.add(level4)
        level2.add(level3)
        level1.add(level2)
        frame.contentPane.add(level1)

        val registry = DesktopDropRegistry()
        val handle = DesktopWindowDropTarget.attach(frame, registry)
        try {
            assertNotNull("超过 3 层嵌套的 SkiaLayer/Canvas 也必须挂载 DropTarget", deepCanvas.dropTarget)
            assertTrue(
                (deepCanvas.dropTarget.defaultActions and (DnDConstants.ACTION_COPY_OR_MOVE or DnDConstants.ACTION_LINK)) ==
                    (DnDConstants.ACTION_COPY_OR_MOVE or DnDConstants.ACTION_LINK),
            )
        } finally {
            handle.close()
            frame.dispose()
        }
        assertNull(deepCanvas.dropTarget)
    }

    private fun singleFlavorTransferable(flavor: DataFlavor, payload: Any): Transferable = object : Transferable {
        override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(flavor)
        override fun isDataFlavorSupported(f: DataFlavor): Boolean = f.equals(flavor)
        override fun getTransferData(f: DataFlavor): Any {
            if (!isDataFlavorSupported(f)) throw UnsupportedFlavorException(f)
            return payload
        }
    }
}
