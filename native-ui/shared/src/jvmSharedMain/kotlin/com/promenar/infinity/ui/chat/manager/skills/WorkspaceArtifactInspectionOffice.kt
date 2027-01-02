package com.promenar.infinity.ui.chat.manager.skills

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

private const val MAX_EXPANDED = 16 * 1024 * 1024
private const val MAX_PART = 4 * 1024 * 1024
private const val MAX_ENTRIES = 512
private const val CONTENT_TYPES = "[Content_Types].xml"
private val worksheetPart = Regex("xl/worksheets/sheet[0-9]+\\.xml")
private val slidePart = Regex("ppt/slides/slide[0-9]+\\.xml")

/** 只统计实际出现的结构。按流读完各条目校验 CRC，不解包到磁盘，不执行公式或跟随关系链接。 */
internal suspend fun inspectOffice(bytes: ByteArray, format: String): JsonObject {
    val context = currentCoroutineContext()
    val parts = OfficeParts(format, context)
    val names = mutableSetOf<String>()
    val buffer = ByteArray(16384)
    var expanded = 0
    ZipInputStream(bytes.inputStream()).use { zip ->
        while (true) {
            context.ensureActive()
            val entry = zip.nextEntry ?: break
            if (names.size >= MAX_ENTRIES || entry.name.length > 512) throw InspectionLimit()
            require(names.add(entry.name))
            val root = parts.rootFor(entry.name)
            val output = if (root != null) ByteArrayOutputStream() else null
            while (true) {
                context.ensureActive()
                val count = zip.read(buffer)
                if (count < 0) break
                expanded += count
                if (expanded > MAX_EXPANDED || (output != null && output.size() + count > MAX_PART)) throw InspectionLimit()
                output?.write(buffer, 0, count)
            }
            if (root != null) parts.read(root, requireNotNull(output).toByteArray())
        }
    }
    // ZipInputStream 只看本地条目，另核对尾部目录，防止把截断文件当作完整结构。
    require(CONTENT_TYPES in names)
    checkDirectory(bytes, names)
    return parts.summary()
}

private fun checkDirectory(bytes: ByteArray, names: Set<String>) {
    val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    fun short(offset: Int) = data.getShort(offset).toInt() and 0xffff
    val end = (bytes.size - 22 downTo maxOf(0, bytes.size - 22 - 65535)).first {
        data.getInt(it) == 0x06054b50 && it + 22 + short(it + 20) == bytes.size
    }
    require(short(end + 8) == names.size && short(end + 10) == names.size)
    var position = data.getInt(end + 16)
    require(position in 0 until end && data.getInt(end + 12) == end - position)
    val remaining = names.toMutableSet()
    repeat(names.size) {
        require(position <= end - 46 && data.getInt(position) == 0x02014b50)
        val length = short(position + 28)
        require(length <= 2048)
        require(remaining.remove(bytes.decodeToString(position + 46, position + 46 + length, throwOnInvalidSequence = true)))
        position += 46 + length + short(position + 30) + short(position + 32)
    }
    require(position == end)
}

private class OfficeParts(private val format: String, private val context: CoroutineContext) {
    private val namespace = when (format) {
        "XLSX" -> "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        "DOCX" -> "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        "PPTX" -> "http://schemas.openxmlformats.org/presentationml/2006/main"
        else -> error("不支持的文档格式")
    }
    private val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
    private var main = false
    private var declared = 0
    private var children = 0
    private var rows = 0
    private var cells = 0
    private var formulas = 0
    private var paragraphs = 0
    private var tables = 0
    private var body = false

    fun rootFor(name: String): String? = when {
        name == CONTENT_TYPES -> "Types"
        format == "XLSX" && name == "xl/workbook.xml" -> "workbook"
        format == "XLSX" && worksheetPart.matches(name) -> "worksheet"
        format == "PPTX" && name == "ppt/presentation.xml" -> "presentation"
        format == "PPTX" && slidePart.matches(name) -> "sld"
        format == "DOCX" && name == "word/document.xml" -> "document"
        else -> null
    }

    fun read(root: String, bytes: ByteArray) {
        // 仅按严格 UTF-8 字符流解析，固定字符集后在送入解析器前拒绝 DTD，阻断实体展开。
        val xml = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        require("<!DOCTYPE" !in xml)
        val expected = if (root == "Types") "http://schemas.openxmlformats.org/package/2006/content-types" else namespace
        val stack = ArrayList<String>()
        parser.parse(InputSource(xml.reader()), object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
                throw SAXException("不允许引用外部实体")

            override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
                context.ensureActive()
                if (stack.size >= 64) throw InspectionLimit()
                if (stack.isEmpty()) require(uri == expected && localName == root)
                val parent = stack.lastOrNull()
                stack.add(if (uri == expected) localName else "")
                if (uri != namespace) return
                when (root) {
                    "workbook" -> if (localName == "sheet" && parent == "sheets") declared++
                    "presentation" -> if (localName == "sldId" && parent == "sldIdLst") declared++
                    "worksheet" -> when {
                        localName == "row" && parent == "sheetData" -> rows++
                        localName == "c" && parent == "row" -> cells++
                        localName == "f" && parent == "c" -> formulas++
                    }
                    "document" -> when (localName) {
                        "body" -> if (parent == "document") body = true
                        "p" -> paragraphs++
                        "tbl" -> tables++
                    }
                }
            }

            override fun endElement(uri: String, localName: String, qName: String) {
                stack.removeAt(stack.lastIndex)
            }
        })
        when (root) {
            "workbook", "presentation", "document" -> main = true
            "worksheet", "sld" -> children++
        }
    }

    fun summary(): JsonObject = buildJsonObject {
        require(main)
        put("status", "structure_only")
        put("format", format)
        if (format == "DOCX") {
            require(body)
            put("paragraphs", paragraphs)
            put("tables", tables)
        } else {
            require(children > 0 && children == declared)
            if (format == "PPTX") {
                put("slides", children)
            } else {
                put("sheets", children)
                put("rows", rows)
                put("cells", cells)
                put("formulas", formulas)
            }
        }
    }
}
