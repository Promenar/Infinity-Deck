package com.promenar.infinity.recording

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class RecordingHotwordsTest {
    private fun word(text: String, spoken: String = "") = RecordingHotword(text, text, spoken)
    private val vocabulary = "张永模型中文夹英文".toSet()

    @Test fun recognizerSeparatesCjkAndPreservesLatinFragments() {
        assertEquals(listOf("张 永", "中 文 Infinity Deck 2 模 型", "Zipformer"), recordingRecognizerHotwords(listOf(
            word("张永"), word("中文Infinity Deck 2模型"), word("Zipformer", "Zipformer"),
        ), vocabulary))
    }

    @Test fun recognizerCleansSeparatorsUsesSpokenAndExcludesUnknownHan() {
        assertEquals(listOf("张 永 Infinity Deck", "Lama CPP"), recordingRecognizerHotwords(listOf(
            word("张永/Infinity\nDeck"), word("llama.cpp", "Lama CPP"), word("蔺永"),
        ), vocabulary))
        assertEquals(listOf('蔺'), unknownRecordingCharacters("蔺永蔺", vocabulary))
    }

    @Test fun tokenCharactersAcceptPlainAndSentencePiecePrefix() {
        val tokens = recordingTokenCharacters(sequenceOf("张 1", "▁永 2", "▁ABC 3", "<blk> 0", ""))
        assertEquals(setOf('张', '永'), tokens)
    }

    @Test fun replacementHandlesCaseWhitespaceAndLatinBoundaries() {
        val replace = RecordingHotwordReplacer(listOf(word("llama.cpp", "Lama CPP"), word("GGUF", "G G U F")))
        assertEquals("llama.cpp llama.cpp llama.cpp，GGUF", replace.replace("Lama CPP lama  cpp LAMACPP，g g u f"))
        assertEquals("xLamaCPP LamaCPP2 myGGUF", replace.replace("xLamaCPP LamaCPP2 myGGUF"))
        assertEquals("用llama.cpp和GGUF", replace.replace("用LamaCPP和G G U F"))
    }

    @Test fun replacementPrefersLongestAndDoesNotCascade() {
        val replace = RecordingHotwordReplacer(listOf(word("Deck", "Infinity Deck"), word("X", "Deck"), word("Y", "Infinity")))
        assertEquals("Deck X Y", replace.replace("Infinity Deck Deck Infinity"))
        assertEquals("$1\\path", RecordingHotwordReplacer(listOf(word("$1\\path", "Lama"))).replace("lama"))
    }

    @Test fun pinyinLoadsFullTableAndAddsPolyphonicReadings() {
        assertEquals(listOf("gui"), RecordingChinesePinyin.readings('硅'))
        assertEquals(listOf("lv"), RecordingChinesePinyin.readings('吕'))
        assertEquals(setOf("di", "de"), RecordingChinesePinyin.readings('地').toSet())
        assertEquals(setOf("chang", "zhang"), RecordingChinesePinyin.readings('长').toSet())
        assertEquals(setOf("sha", "xia"), RecordingChinesePinyin.readings('厦').toSet())
        assertEquals(setOf("zhong", "chong"), RecordingChinesePinyin.readings('重').toSet())
        assertEquals(listOf("hua"), RecordingChinesePinyin.readings('华'))
        assertTrue(RecordingChinesePinyin.readings('A').isEmpty())
        assertTrue(RecordingChinesePinyin.readings('。').isEmpty())
        assertEquals("cao", RecordingChinesePinyin.fuzzyPinyin("chao"))
        assertEquals("nen", RecordingChinesePinyin.fuzzyPinyin("neng"))
        assertEquals("nin", RecordingChinesePinyin.fuzzyPinyin("ling"))
        assertEquals("zan", RecordingChinesePinyin.fuzzyPinyin("zhang"))
        assertEquals("san", RecordingChinesePinyin.fuzzyPinyin("shang"))
        assertEquals("fan", RecordingChinesePinyin.fuzzyPinyin("fang"))
        assertEquals("ran", RecordingChinesePinyin.fuzzyPinyin("rang"))
    }

    @Test fun importedChineseWordsCorrectExactHomophonesAndPolyphonicCharacters() {
        val (entries, result) = RecordingHotwordPolicy.import(
            "超能天地、硅基流动、长隆、厦门、重庆",
            emptyList(),
        )
        assertEquals(RecordingHotwordImport(5, 0, 0), result)
        val replace = RecordingHotwordReplacer(entries)
        assertEquals(
            "超能天地、超能天地、硅基流动、长隆、长隆、厦门、重庆",
            replace.replace("朝能天敌、超能天帝、归机流东、常隆、张隆、夏门、虫庆"),
        )
    }

    @Test fun longerChineseWordsAllowOnlyControlledFuzzyReadings() {
        val replace = RecordingHotwordReplacer(listOf(word("超能天地"), word("滨江金茂府"), word("蓝天河"), word("蓝天芳"), word("蓝天荣")))
        assertEquals("超能天地、超能天地、滨江金茂府、蓝天河", replace.replace("操能天地、超嫩天地、冰江金贸府、南天河"))
        val unchanged = "超嫩 天地、超嫩，天地、蓝天航、蓝天龙"
        assertEquals(unchanged, replace.replace(unchanged))
    }

    @Test fun shortChineseWordsAllowExactButNeverFuzzyOrSingleCharacterReplacement() {
        val replace = RecordingHotwordReplacer(listOf(word("陈默"), word("金茂"), word("苏晚"), word("芯")))
        assertEquals("陈默、岑默、金茂、苏晚、心", replace.replace("沉默、岑默、金贸、酥碗、心"))
    }

    @Test fun mixedWordsUseExactReadingsAsciiBoundariesAndOptionalScriptSpaces() {
        val replace = RecordingHotwordReplacer(listOf(
            word("星海1号"), word("千问3"), word("万科A座"), word("AI星海"), word("甲A"), word("Infinity Deck模型"),
        ))
        assertEquals(
            "星海1号、千问3、万科A座、AI星海",
            replace.replace("兴海 1 号、谦问3、万棵 a 坐、ai 兴海"),
        )
        val unchanged = "兴海2号、谦问33、万棵AB坐、xai兴海、兴 海1号、万棵 a，坐、假A、心海1号"
        assertEquals(unchanged, replace.replace(unchanged))
        assertEquals("星海1号、万科A座", replace.replace("兴害 1 号、万科a座"))
        assertEquals("Infinity Deck模型", replace.replace("infinity  deck 磨形"))
        assertEquals("InfinityDeck磨形", replace.replace("InfinityDeck磨形"))
    }

    @Test fun homophonesRespectExplicitAndCorrectWrittenRanges() {
        val replace = RecordingHotwordReplacer(listOf(
            word("硅基流动"), word("归机流东", "指定读法"), word("陈默"), word("沉默"),
            word("超能天地"), word("别名", "超能天帝"), word("星海1号"),
            word("苏晚").copy(enabled = false), word("别的", "别字").copy(enabled = false),
        ))
        assertEquals(
            "归机流东、归机流东、沉默、陈默、别名、超能天地、酥碗、别字",
            replace.replace("指定读法、归机流东、沉默、陈默、超能天帝、朝能天敌、酥碗、别字"),
        )
        val explicit = RecordingHotwordReplacer(listOf(word("陈默"), word("沉默", "口令")))
        assertEquals("沉默", explicit.replace("口令"))
        val explicitOverlap = RecordingHotwordReplacer(listOf(word("超能天地"), word("特例", "天敌")))
        assertEquals("朝能特例", explicitOverlap.replace("朝能天敌"))
        val correctOverlap = RecordingHotwordReplacer(listOf(word("超能天地"), word("天敌")))
        assertEquals("它的天敌与超能天地", correctOverlap.replace("它的天敌与朝能天敌"))
    }

    @Test fun homophonesPreferLongestOverlappingWordAndExactOverFuzzyAtSameLength() {
        val longest = RecordingHotwordReplacer(listOf(word("天帝"), word("超能天地"), word("能天迪")))
        assertEquals("超能天地", longest.replace("朝能天敌"))
        // 较长的命中即使从后一个字符开始，也应优先占用重叠区间。
        val overlapping = RecordingHotwordReplacer(listOf(word("朝能"), word("能天地府")))
        assertEquals("超能天地府", overlapping.replace("超能天敌辅"))
        val exact = RecordingHotwordReplacer(listOf(word("操能天地"), word("超能天地")))
        assertEquals("超能天地", exact.replace("朝能天敌"))
        val sameReadings = RecordingHotwordReplacer(listOf(word("陈默"), word("沉默")))
        assertEquals("陈默", sameReadings.replace("晨莫"))
    }

    @Test fun pureWordsWorkInStreamingAndSenseVoiceRefinement() {
        val entries = listOf(word("超能天地"), word("硅基流动"))
        val fake = object : RecordingDecoder {
            override fun accept(pcm: ShortArray) = RecordingRecognition("朝能天敌", decodedMs = 120L)
            override fun restartAtOnset(onset: Int, pcm: ShortArray) = RecordingRecognition("操能天地")
            override fun finish() = "归机流东"
            override fun reset() = Unit
        }
        val decoder = RecordingReplacingDecoder(fake, entries)
        assertEquals(RecordingRecognition("超能天地", decodedMs = 120L), decoder.accept(ShortArray(1)))
        assertEquals("超能天地", decoder.restartAtOnset(0, ShortArray(1)).text)
        assertEquals("硅基流动", decoder.finish())
        assertEquals("超能天地，硅基流动！", sanitizeSenseVoiceOutput(
            "<|zh|><|Speech|> 朝能天敌，归机流东！<|itn|>", entries,
        ))
    }

    @Test fun importCountsBothEqualsBlankDuplicateInvalidAndLimit() {
        val (entries, result) = RecordingHotwordPolicy.import("\n张永\nllama.cpp=Lama CPP\nGGUF＝G G U F\nLLAMA.CPP\n=读法\na=b=c\n${"长".repeat(51)}", emptyList())
        assertEquals(RecordingHotwordImport(3, 1, 3), result)
        assertEquals(result, RecordingHotwordPolicy.previewImport(
            "张永\nllama.cpp=Lama CPP\nGGUF＝G G U F\nLLAMA.CPP\n=读法\na=b=c\n${"长".repeat(51)}", emptyList(),
        ))
        assertEquals("G G U F", entries.last().spoken)
        val full = List(1000) { word("word$it") }
        assertEquals(RecordingHotwordImport(0, 1, 1), RecordingHotwordPolicy.import("word1\nnew", full).second)
    }

    @Test fun importSupportsBomCommentsAndMultiplePureWordsWithoutSplittingExplicitPairs() {
        val raw = "\uFEFF# 热词\n  // 注释=a=b\n\n 超能天地、万科翡翠，滨江金茂府,硅基流动；陈默;苏晚;; " +
            "\nLLAMA.CPP=Lama, CPP\n甲，乙＝甲；乙\nllama.cpp\n=a\na＝b=c"
        val (entries, result) = RecordingHotwordPolicy.import(raw, emptyList())
        assertEquals(RecordingHotwordImport(8, 1, 2), result)
        assertEquals(result, RecordingHotwordPolicy.previewImport(raw, emptyList()))
        assertEquals(
            listOf("超能天地", "万科翡翠", "滨江金茂府", "硅基流动", "陈默", "苏晚", "LLAMA.CPP", "甲，乙"),
            entries.map { it.text },
        )
        assertTrue(entries.take(6).all { it.spoken.isEmpty() })
        assertEquals("Lama, CPP", entries[6].spoken)
        assertEquals("甲；乙", entries[7].spoken)
        assertEquals(listOf("首词", "次词"), RecordingHotwordPolicy.import("\uFEFF首词;次词", emptyList()).first.map { it.text })
        val almostFull = List(999) { word("word$it") }
        assertEquals(RecordingHotwordImport(1, 2, 2), RecordingHotwordPolicy.import(
            "new;word1;new;${"长".repeat(51)};overflow", almostFull,
        ).second)
    }

    @Test fun validationTrimsRejectsDuplicatesAndOverlongFields() {
        assertEquals("张永", RecordingHotwordPolicy.normalize(word(" 张永 ")).text)
        for (entries in listOf(listOf(word("One"), word("one")), listOf(word(" ")), listOf(word("x", "a".repeat(51))))) {
            assertThrows(IllegalArgumentException::class.java) { RecordingHotwordPolicy.validate(entries) }
        }
    }

    @Test fun effectiveWordsRespectEnabledLibraryAndSessionPreference() {
        val session = RecordingSession("id", 1, "标题", hotwords = listOf("张永"))
        val library = listOf(word("张永", "张勇"), word("GGUF"), word("disabled").copy(enabled = false))
        assertEquals(listOf("张永", "GGUF"), effectiveRecordingHotwords(session, library).map { it.text })
        assertEquals("张勇", effectiveRecordingHotwords(session, library).first().spoken)
        assertEquals(listOf("张永"), effectiveRecordingHotwords(session.copy(useHotwordLibrary = false), library).map { it.text })
        assertEquals(400, recordingHotwordGlossary(List(20) { word("词".repeat(50)) }).length)
    }

    @Test fun transcriptHighlightsLongestWrittenTermsWithoutPartialLatinWords() {
        val pattern = requireNotNull(recordingHotwordPattern(listOf(word("Deck"), word("Infinity Deck"), word("张永"), word("llama.cpp", "Lama CPP"))))
        val text = "用INFINITY Deck和张永开会，提到llama.cpp、Lama CPP、Deck2和myDeck。"
        assertEquals(listOf("INFINITY Deck", "张永", "llama.cpp"), pattern.findAll(text).map { it.value }.toList())
        assertNull(recordingHotwordPattern(emptyList()))
    }

    @Test fun oldDefaultGlossaryStaysEmptyAndCustomGlossaryMigrates() {
        fun decode(glossary: String) = decodeRecordingSession("""{"id":"id","createdAt":1,"title":"标题","glossary":${Json.encodeToString(glossary)}}""")
        assertTrue(decode("Infinity Deck、Zipformer、GGUF、llama.cpp").hotwords.isEmpty())
        val migrated = decode(" 张永、Zipformer,GGUF，llama.cpp\nzipformer ")
        assertEquals(listOf("张永", "Zipformer", "GGUF", "llama.cpp"), migrated.hotwords)
        assertTrue(migrated.useHotwordLibrary)
        assertFalse(Json.encodeToString(migrated).contains("glossary"))
        val explicit = decodeRecordingSession("""{"id":"id","createdAt":1,"title":"标题","glossary":"旧词","hotwords":["新词"],"useHotwordLibrary":false}""")
        assertEquals(listOf("新词"), explicit.hotwords)
        assertFalse(explicit.useHotwordLibrary)
    }

    @Test fun previewAndCommittedSegmentBothUseWrittenForm() {
        val fake = object : RecordingDecoder {
            override fun accept(pcm: ShortArray) = RecordingRecognition("lama CPP")
            override fun finish() = "LamaCPP"
            override fun reset() = Unit
        }
        val decoder = RecordingReplacingDecoder(fake, listOf(word("llama.cpp", "Lama CPP")))
        val segmentation = RecordingSegmentation(0)
        assertEquals("llama.cpp", segmentation.accept(ShortArray(640), decoder.accept(ShortArray(640)).text, false).frame.partial)
        assertEquals("llama.cpp", segmentation.finish(decoder.finish()).segment?.text)
    }

    @Test fun longerHomophoneStillMatchesWhenShorterPrefixHotwordIsAlsoPresent() {
        val replacer = RecordingHotwordReplacer(listOf(word("超能"), word("超能天地"), word("陈默"), word("沉默")))
        assertEquals("参观超能天地和超能项目", replacer.replace("参观超能天敌和超能项目"))
        assertEquals("沉默不语的陈默", replacer.replace("沉默不语的沉墨"))
    }
}
