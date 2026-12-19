package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateCategory
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateSource
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.contracts.RecordingTextReasoningEffort
import com.promenar.infinity.recording.contracts.RecordingTextRequest
import com.promenar.infinity.recording.contracts.RecordingTextResult
import com.promenar.infinity.recording.contracts.RecordingTextTask
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingHotwordExtractorTest {
    @Test
    fun detectsLinksAndShareShellsWithoutTreatingDocumentBodyAsLink() {
        val links = listOf(
            "https://example.invalid/document?a=1",
            "https://example.invalid/a\nhttps://example.invalid/b",
            "【钉钉】点击链接查看： https://alidocs.dingtalk.com/i/nodes/example",
            "IMA 分享链接：https://ima.qq.com/share/example",
            "链接: https://pan.baidu.com/s/example 提取码: ab12",
            "我在钉钉上分享了文档，点击链接查看：https://alidocs.dingtalk.com/i/nodes/example",
            "IMA 知识库 分享链接：https://ima.qq.com/share/example",
            "[查看链接](https://example.invalid/document)",
            "[会议纪要](https://example.invalid/document)",
        )
        for (raw in links) {
            assertTrue(raw, RecordingHotwordExtractor.detectLinksOnly(raw))
            val result = RecordingHotwordExtractor.extractOffline(raw, emptyList(), "分享")
            assertTrue(result.detectedLinksOnly)
            assertFalse(result.detectedStructuredList)
            assertTrue(result.candidates.isEmpty())
            assertEquals("分享", result.sourceLabel)
        }
        assertFalse(RecordingHotwordExtractor.detectLinksOnly(""))
        assertFalse(RecordingHotwordExtractor.detectLinksOnly("提取码：abcd"))
        assertFalse(RecordingHotwordExtractor.detectLinksOnly(
            "https://example.invalid/document\n本次会议确认星海1号将在周五交付。"
        ))
    }

    @Test
    fun structuredGlossaryCleansMarkdownMappingsAndDelimiters() {
        val raw = "\uFEFF# 项目词库\n// 说明\n" + """
            - **超能天地（地标，项目）**
            * `DeepSeek`
            • OKR
            1. **星海1号＝星海一号**
            2、`BGE-M3` = `必基伊M三`
            （3）万科A座、K8s，D-712; 芯片平台；光明园区
            | 热词 | 读法 |
            | :--- | ---: |
            | 金茂府 | 硅基流动 |
        """.trimIndent() + "\n deepseek,超能天地\t飞书"
        assertTrue(RecordingHotwordExtractor.looksLikeStructuredGlossary(raw))
        val result = RecordingHotwordExtractor.extractOffline(
            raw, listOf(RecordingHotword("1", " DEEPSEEK ", enabled = false)), "会议词表"
        )
        assertTrue(result.detectedStructuredList)
        assertEquals("会议词表", result.sourceLabel)
        assertEquals(
            listOf("超能天地", "DeepSeek", "OKR", "星海1号", "BGE-M3", "万科A座", "K8s", "D-712",
                "芯片平台", "光明园区", "金茂府", "硅基流动", "飞书"),
            result.candidates.map { it.text },
        )
        val byText = result.candidates.associateBy { it.text }
        assertEquals("星海一号", byText.getValue("星海1号").spoken)
        assertEquals("必基伊M三", byText.getValue("BGE-M3").spoken)
        assertTrue(byText.getValue("DeepSeek").alreadyExists)
        assertFalse(byText.getValue("DeepSeek").selected)
        assertTrue(byText.getValue("超能天地").selected)
        assertTrue(result.candidates.all { it.source == RecordingHotwordCandidateSource.DIRECT_GLOSSARY })
    }

    @Test
    fun structuredGlossaryValidatesLengthAndLimitsUniqueCandidates() {
        val limit = RecordingHotwordPolicy.MAX_LENGTH
        val longest = "甲".repeat(limit)
        val raw = "$longest\n乙=" + "乙".repeat(limit + 1) + "\n" +
            "丙".repeat(limit + 1) + "\nOKR\nokr\nK8s"
        val result = RecordingHotwordExtractor.extractOffline(raw, emptyList(), maxCandidates = 2)
        assertTrue(result.detectedStructuredList)
        assertEquals(listOf(longest, "OKR"), result.candidates.map { it.text })
        assertTrue(RecordingHotwordExtractor.extractOffline(raw, emptyList(), maxCandidates = 0).candidates.isEmpty())
    }

    @Test
    fun glossaryKeepsExplicitPronunciationWhenPlainWordAppearsFirst() {
        val result = RecordingHotwordExtractor.extractOffline("DeepSeek\nDEEPSEEK=深度求索", emptyList())
        val candidate = result.candidates.single()
        assertEquals("深度求索", candidate.spoken)
    }

    @Test
    fun meetingDocumentExtractsQuotedNamesModelsAndOrganizations() {
        val raw = """
            本次会议讨论超能天地，并前往万科A座。团队确认星海1号将在周五交付，同时采用K8s、BGE-M3、OKR、D-712和DeepSeek。
            参会单位包括远航科技、华清大学，随后介绍《星河计划》、「数据中台」、『青鸟梧桐』、【王小明】和`云桥`，并讨论**端侧推理**。
            项目组梳理云原生架构的实施方案。下周需要评估云原生架构的交付情况。
            参考网址 https://example.invalid/URL-TOKEN/ONLY-URL，普通单词 the 和 and 不需要记入词库。
        """.trimIndent()
        assertFalse(RecordingHotwordExtractor.looksLikeStructuredGlossary(raw))
        val result = RecordingHotwordExtractor.extractOffline(raw, listOf(RecordingHotword("1", "okr")), "纪要")
        assertFalse(result.detectedStructuredList)
        assertEquals("纪要", result.sourceLabel)
        val words = result.candidates.associateBy { it.text }
        for (name in listOf("超能天地", "万科A座", "星海1号", "K8s", "BGE-M3", "OKR", "D-712", "DeepSeek",
            "远航科技", "华清大学", "星河计划", "数据中台", "青鸟梧桐", "王小明", "云桥", "端侧推理")) {
            assertTrue("缺少候选 $name", name in words)
        }
        assertEquals(RecordingHotwordCandidateCategory.PLACE_PROJECT, words.getValue("超能天地").category)
        assertEquals(RecordingHotwordCandidateCategory.PERSON_ORG, words.getValue("远航科技").category)
        assertEquals(RecordingHotwordCandidateCategory.TERM_ACRONYM, words.getValue("K8s").category)
        assertFalse(words.getValue("OKR").selected)
        assertTrue(words.getValue("OKR").alreadyExists)
        assertTrue(words.getValue("DeepSeek").selected)
        assertTrue(result.candidates.all { it.source == RecordingHotwordCandidateSource.DOCUMENT_HEURISTIC })
        assertTrue(listOf("the", "and", "URL-TOKEN", "ONLY-URL").none { it in words })
        val frequent = words.getValue("云原生架构")
        assertEquals(RecordingHotwordCandidateCategory.GENERAL, frequent.category)
        assertFalse(frequent.selected)
        assertTrue(result.candidates.indexOf(frequent) > result.candidates.indexOf(words.getValue("K8s")))
        assertTrue(result.candidates.none { it.text == "云原生" })
        assertEquals(result.candidates.take(3),
            RecordingHotwordExtractor.extractOffline(raw, listOf(RecordingHotword("1", "okr")), maxCandidates = 3).candidates)
    }

    @Test
    fun longProseAndEmptyInputAreNotStructuredGlossaries() {
        assertFalse(RecordingHotwordExtractor.looksLikeStructuredGlossary("  \n# 注释"))
        assertFalse(RecordingHotwordExtractor.looksLikeStructuredGlossary("会议已经开始。\n接下来讨论交付。"))
        assertTrue(RecordingHotwordExtractor.extractOffline("  ", emptyList()).candidates.isEmpty())
    }

    @Test
    fun documentPreservesCombinedSuffixesAndMixedModelNames() {
        val raw = "今天会议主要围绕超能天地项目展开，团队前往翡翠花园考察，并确认采用千问3.5和AI模型。"
        val words = RecordingHotwordExtractor.extractOffline(raw, emptyList()).candidates.map { it.text }
        for (name in listOf("超能天地", "翡翠花园", "千问3.5", "AI模型")) {
            assertTrue("缺少候选 $name", name in words)
        }
        assertFalse("花园" in words)
    }

    @Test
    fun aiExtractsFencedJsonFiltersInvalidItemsAndPrefersCloud() = runBlocking {
        val response = """
            ```json
            [
              {"text":" 超能天地 ","category":"place_project"},
              {"text":"DeepSeek","category":"term_acronym"},
              {"text":"deepseek","category":"term_acronym"},
              {"text":"远航科技","category":"person_org"},
              {"text":"青鸟梧桐","category":"general"},
              {"text":"12345","category":"general"},
              {"text":"一句话。","category":"general"},
              {"text":"长长长长长长长长长长长长长长长长长长长长长长长长长","category":"general"},
              {"text":"","category":"general"},
              {"text":"无效","category":"unknown"},
              {"text":123,"category":"general"},
              {"category":"general"},
              null, "文本"
            ]
            ```
        """.trimIndent()
        val gateway = FakeTextGateway(response, cloud, local)
        val result = RecordingHotwordExtractor.extractWithAi(
            "会议正文需要截断", listOf(RecordingHotword("1", "deepseek")), gateway, "知识库", maxInputChars = 4
        )
        val request = gateway.requests.single()
        assertEquals(RecordingTextTask.HOTWORD_EXTRACTION, request.task)
        assertEquals(cloud, request.cloudTarget)
        assertNull(request.localModelName)
        assertEquals(0, gateway.localLookups)
        assertEquals("会议正文", request.input)
        assertTrue(request.systemInstruction.contains("place_project|person_org|term_acronym|general"))
        assertTrue(result.usedAi)
        assertTrue(result.truncatedInput)
        assertEquals("知识库", result.sourceLabel)
        assertEquals(listOf("超能天地", "DeepSeek", "远航科技", "青鸟梧桐"), result.candidates.map { it.text })
        assertEquals(listOf(
            RecordingHotwordCandidateCategory.PLACE_PROJECT,
            RecordingHotwordCandidateCategory.TERM_ACRONYM,
            RecordingHotwordCandidateCategory.PERSON_ORG,
            RecordingHotwordCandidateCategory.GENERAL,
        ), result.candidates.map { it.category })
        assertTrue(result.candidates.all { it.source == RecordingHotwordCandidateSource.AI_EXTRACTED })
        assertTrue(result.candidates[1].alreadyExists)
        assertFalse(result.candidates[1].selected)
        assertTrue(result.candidates[0].selected)
    }

    @Test
    fun aiFallsBackToLocalAndAcceptsBareArray() = runBlocking {
        val gateway = FakeTextGateway("""<think>推理</think><think>更多推理</think>[{"text":"K8s","category":"term_acronym"}]""", null, local)
        val result = RecordingHotwordExtractor.extractWithAi("正文", emptyList(), gateway)
        assertEquals(local.modelName, gateway.requests.single().localModelName)
        assertNull(gateway.requests.single().cloudTarget)
        assertEquals(RecordingTextReasoningEffort.NONE, gateway.requests.single().reasoningEffort)
        assertEquals("", gateway.requests.single().assistantPrefix)
        assertFalse(result.truncatedInput)
        assertTrue(result.usedAi)
        assertEquals("K8s", result.candidates.single().text)
    }

    @Test
    fun aiWithoutAnyModelFailsBeforeSendingRequest() = runBlocking {
        val gateway = FakeTextGateway("[]", null, null)
        val failure = runCatching {
            RecordingHotwordExtractor.extractWithAi("正文", emptyList(), gateway)
        }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(gateway.requests.isEmpty())
    }

    @Test
    fun aiMalformedResponseFailsAndEmptyArrayIsValid() = runBlocking {
        val invalid = FakeTextGateway("无法处理", cloud, null)
        assertTrue(runCatching {
            RecordingHotwordExtractor.extractWithAi("正文", emptyList(), invalid)
        }.exceptionOrNull() is IllegalStateException)
        val empty = FakeTextGateway("[]", cloud, null)
        assertTrue(RecordingHotwordExtractor.extractWithAi("正文", emptyList(), empty).candidates.isEmpty())
    }

    private val cloud = RecordingCloudTarget("cloud", "云端模型", "cloud-model")
    private val local = RecordingLocalTarget("local-model", "local.gguf")

    private class FakeTextGateway(
        private val response: String,
        private val cloud: RecordingCloudTarget?,
        private val local: RecordingLocalTarget?,
    ) : RecordingTextProcessingGateway {
        val requests = mutableListOf<RecordingTextRequest>()
        var localLookups = 0
            private set

        override fun currentCloudTarget(): RecordingCloudTarget? = cloud

        override fun currentLocalTarget(): RecordingLocalTarget? {
            localLookups++
            return local
        }

        override suspend fun process(request: RecordingTextRequest, onFirstOutput: () -> Unit): RecordingTextResult {
            requests.add(request)
            onFirstOutput()
            return RecordingTextResult(response, cloud?.modelId ?: local?.modelName, request.transcriptRevision)
        }
    }
}
