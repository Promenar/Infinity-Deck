package com.promenar.infinity.ui.chat.manager.skills

import com.google.common.truth.Truth.assertThat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class WorkspaceArtifactInspectionTest {
    private val ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private val workbook = """<workbook xmlns="$ns"><sheets><sheet name="样本"/></sheets></workbook>"""
    private val sheet = """<worksheet xmlns="$ns"><sheetData><row><c><f>SUM(A1:A2)</f></c><c/></row></sheetData></worksheet>"""

    private fun archive(vararg parts: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for ((name, xml) in parts) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun book(xml: String = sheet) = archive(
        "[Content_Types].xml" to """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"/>""",
        "xl/workbook.xml" to workbook,
        "xl/worksheets/sheet1.xml" to xml,
    )

    @Test fun `挂载工具按需重读一次并用同份内容返回摘要和结构`() = runBlocking {
        val bytes = book()
        val path = "/mnt/docs/file.xlsx"
        val cachedHash = Sha256Utils.hash("旧内容")
        val entry = FileEntry(
            "external:docs:1", "root", null, "file.xlsx", cachedHash, sizeBytes = bytes.size.toLong(),
            physicalRootPath = "", materializedPath = path, createdAt = 1, updatedAt = 2,
        )
        val mounts = mockk<ExternalWorkspaceAccess> {
            coEvery { entry("session", path) } returns entry
            coEvery { visible("session") } returns emptyList()
            coEvery { workspaceMount("session") } returns null
            coEvery { readStream("session", path, any(), any<suspend (InputStream) -> Any?>()) } coAnswers {
                arg<suspend (InputStream) -> Any?>(3).invoke(bytes.inputStream())
            }
        }
        val repo = MountedWorkspaceRepository(mockk<IWorkspaceRepository>(), mounts, "session")
        val skill = FileReadSkill(mockk<IFileOperationRepository>(), repo)
        val context = object : SkillExecutionContext {
            override val sessionId = "session"
            override val agentId = "agent"
            override val workspaceRootUuid = "root"
            override val workspacePath: String? = null
        }
        suspend fun execute(extra: String) = skill.execute(
            Json.parseToJsonElement("""{"path":"$path","mode":"stat"$extra}""").jsonObject, context,
        )
        val standard = execute("")
        assertThat(standard.content).contains(cachedHash)
        assertThat(standard.data).doesNotContain("inspection")
        val result = execute(""","inspect":true""")
        assertThat(result.content).contains(Sha256Utils.hash(bytes))
        assertThat(result.content).contains("XLSX")
        val facts = Json.parseToJsonElement(requireNotNull(result.data)).jsonObject.getValue("inspection").jsonObject
        assertThat(facts["sheets"].toString()).isEqualTo("1")
        assertThat(facts["rows"].toString()).isEqualTo("1")
        assertThat(facts["cells"].toString()).isEqualTo("2")
        assertThat(facts["formulas"].toString()).isEqualTo("1")
        assertThat(result.content + result.data).doesNotContain("SUM(")
        coVerify(exactly = 1) { mounts.readStream("session", path, any(), any<suspend (InputStream) -> Any?>()) }
    }

    @Test fun `截断缺件和含实体的文件均不返回已解析计数`() = runBlocking {
        val invalid = listOf(
            book().dropLast(22).toByteArray(),
            archive("xl/workbook.xml" to workbook),
            book("<!DOCTYPE worksheet [<!ENTITY x '内容'>]>" + sheet),
            book(sheet.replace("</worksheet>", "")),
            book(sheet.replace(ns, "urn:unrelated")),
        )
        for (bytes in invalid) {
            val result = inspectArtifact(bytes, "test.xlsx")
            assertThat(result["status"].toString()).isEqualTo("\"unverified\"")
            assertThat(result.containsKey("formulas")).isFalse()
        }
    }

    @Test fun `无关文件与超预算的展开内容不做通过推断`() = runBlocking {
        assertThat(inspectArtifact("文本".toByteArray(), "notes.txt").toString()).contains("unsupported")
        val oversized = book(sheet.replace("<row>", " ".repeat(5 * 1024 * 1024) + "<row>"))
        assertThat(inspectArtifact(oversized, "large.xlsx").toString()).contains("limit")
    }

    @Test fun `文档与演示回执只含结构计数且页数不符时不返回计数`() = runBlocking {
        val types = "[Content_Types].xml" to """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"/>"""
        val word = archive(types, "word/document.xml" to """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                <w:body><w:p><w:r><w:t>正文样本</w:t></w:r></w:p><w:tbl/></w:body>
            </w:document>
        """.trimIndent())
        val document = inspectArtifact(word, "file.docx")
        assertThat(document["paragraphs"].toString()).isEqualTo("1")
        assertThat(document["tables"].toString()).isEqualTo("1")
        assertThat(document.toString()).doesNotContain("正文样本")
        val presentationNs = "http://schemas.openxmlformats.org/presentationml/2006/main"
        val main = "ppt/presentation.xml" to """<presentation xmlns="$presentationNs"><sldIdLst><sldId/></sldIdLst></presentation>"""
        val slide = "ppt/slides/slide1.xml" to """<sld xmlns="$presentationNs"/>"""
        val deck = inspectArtifact(archive(types, main, slide), "deck.pptx")
        assertThat(deck["slides"].toString()).isEqualTo("1")
        assertThat(inspectArtifact(archive(types, main), "deck.pptx")).isEqualTo(inspectionStatus("unverified"))
    }

    @Test fun `流长变化会拒绝返回错配的摘要与结构且超预算不解码`() = runBlocking {
        val entry = FileEntry(
            "file", "root", null, "file.docx", Sha256Utils.hash("旧内容"), sizeBytes = 3,
            physicalRootPath = "", materializedPath = "/file.docx", createdAt = 1, updatedAt = 2,
        )
        for (size in listOf(2, 4)) {
            val failure = runCatching {
                workspaceFileStat(entry, false, true) { _, consume -> consume(ByteArray(size).inputStream()) }
            }.exceptionOrNull()
            assertThat((failure as? ExternalFolderException)?.code).isEqualTo("CONFLICT")
        }
        val large = workspaceFileStat(entry.copy(sizeBytes = INSPECTION_BYTES + 1), false, true) { _, _ ->
            error("有缓存摘要的超限文件无需打开")
        }
        assertThat(large.inspection).isEqualTo(inspectionStatus("limit"))
    }

    @Test fun `二维码返回文本摘要而不暴露原文且未解码不判定不存在`() {
        val payload = "infinity-example-0123"
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 256, 256)
        val pixels = IntArray(256 * 256) { if (matrix[it % 256, it / 256]) -16777216 else -1 }
        val facts = imageInspection(256, 256, pixels).toString()
        assertThat(facts).contains(Sha256Utils.hash(payload))
        assertThat(facts).doesNotContain(payload)
        val invisible = IntArray(pixels.size) { pixels[it] and 0x00ffffff }
        assertThat(imageInspection(256, 256, invisible).toString()).contains("undecoded")
        assertThat(imageInspection(256, 256, IntArray(256 * 256)).toString()).contains("undecoded")
        assertThat(imageInspection(10000, 10000, null).toString()).contains("limit")
    }
}
