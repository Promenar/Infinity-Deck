package com.promenar.infinity.data.story.interop

import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SillyTavernCardCodecTest {
    @Test fun `角色灵魂档案在 CCv3 保留简介与第三方扩展并可覆盖字段`() {
        val input = """{"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"旅人","description":"简介",
            "extensions":{"other":{"flag":true},"infinity_deck":{"future":17,"soul":{
                "appearance":"斗篷","speechStyle":"短句","mannerisms":"转笔","boundaries":"守约","vendorHint":42}}}}}"""
        val decoded = SillyTavernCardCodec.decode(input).card
        assertEquals(listOf("斗篷", "短句", "转笔", "守约"),
            listOf(decoded.appearance, decoded.speechStyle, decoded.mannerisms, decoded.boundaries))
        val result = SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(decoded.copy(appearance = "长风衣"))).card
        assertEquals("简介", result.description)
        assertEquals("长风衣", result.appearance)
        assertEquals(JsonPrimitive(42), result.rawExtensionsJson["infinity_deck"]?.jsonObject
            ?.get("soul")?.jsonObject?.get("vendorHint"))
        assertEquals(decoded.rawExtensionsJson["other"], result.rawExtensionsJson["other"])
    }

    @Test fun `V2 V3 金样完整映射并保留未知数据`() {
        for ((version, semver) in listOf(CardSpecVersion.V2 to "2.0", CardSpecVersion.V3 to "3.0")) {
            val fixture = """{
              "spec":"${version.wireName}", "spec_version":"$semver", "vendor_root":{"stable":true},
              "data":{"name":"青羽","description":"简介","personality":"固执","scenario":"雨夜",
                "first_mes":"你好","alternate_greetings":["早","晚"],"mes_example":"例子","system_prompt":"规则",
                "post_history_instructions":"提醒","tags":["奇幻","队友"],"creator":"作者","character_version":"r1",
                "creator_notes":"备注","nickname":"小青","extensions":{"vendor":{"options":[1,true,null]}},
                "assets":[{"uri":"https://example.invalid/a","ext":"png"}],"group_only_greetings":["欢迎全队"],
                "character_book":{"name":"场记","entries":[{"id":"t","keys":["门"],"content":"暗号","enabled":true,"insertion_order":5}]}}
            }"""
            val imported = SillyTavernCardCodec.decode(fixture)
            val card = imported.card
            assertEquals(version, imported.specVersion)
            assertEquals(
                listOf("青羽", "简介", "固执", "雨夜", "你好", "例子", "规则", "提醒", "作者", "r1", "备注", "小青"),
                listOf(card.name, card.description, card.personality, card.scenario, card.firstMessage, card.messageExample,
                    card.systemPrompt, card.postHistoryInstructions, card.creator, card.characterVersion, card.creatorNotes, card.nickname),
            )
            assertEquals(listOf("早", "晚"), card.alternateGreetings)
            assertEquals(listOf("奇幻", "队友"), card.tags)
            assertEquals("暗号", card.characterBook?.entries?.single()?.content)
            assertEquals("https://example.invalid/a", card.rawSpecJson.getValue("assets").jsonArray[0].jsonObject["uri"]?.jsonPrimitive?.content)
            assertEquals(card, SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(card, version)).card)
        }
    }

    @Test fun `应用扩展三类数据独立往返且默认剥离私密和覆盖`() {
        val fixture = """{"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"青羽","extensions":{
          "vendor":{"theme":"dark"},
          "infinity_deck":{"introduction":"面向所有人","secret_notes":"剧情反转","model_override":{"id":"custom"},"tts_override":{"voice":"actor"},"future":17}}}}"""
        val card = SillyTavernCardCodec.decode(fixture).card
        assertEquals("面向所有人", card.introduction)
        assertEquals("剧情反转", card.secretNotes)
        for (version in CardSpecVersion.entries) {
            val publicJson = SillyTavernCardCodec.encode(card, version)
            for (private in listOf("剧情反转", "secret_notes", "model_override", "tts_override", "custom", "actor")) {
                assertFalse(publicJson.contains(private), private)
            }
            val publicCard = SillyTavernCardCodec.decode(publicJson).card
            assertEquals("面向所有人", publicCard.introduction)
            assertEquals(JsonPrimitive(17), publicCard.rawExtensionsJson["infinity_deck"]?.jsonObject?.get("future"))
            assertEquals(card, SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(card, version, true, true)).card)
            assertNull(SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(card, version, includeAppOverrides = true)).card.secretNotes)
            assertNull(SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(card, version, includeSecrets = true)).card.modelOverride)
        }
    }

    @Test fun `角色卡默认导出只包含公开世界书词条`() {
        val book = Lorebook(listOf(
            LorebookEntry("p", content = "公开世界"),
            LorebookEntry("s", content = "GM 独有线索", visibleRoles = listOf("GM")),
            LorebookEntry("x", content = "无人可见的线索", visibleRoles = emptyList()),
        ))
        val card = ExportableCharacterCard("旅人", characterBook = book)
        for (version in CardSpecVersion.entries) {
            val defaultJson = SillyTavernCardCodec.encode(card, version)
            assertFalse(defaultJson.contains("GM 独有线索"))
            assertFalse(defaultJson.contains("无人可见的线索"))
            val exported = SillyTavernCardCodec.decode(defaultJson).card.characterBook
            assertEquals(listOf("p"), exported?.entries?.map { it.id })
            val full = SillyTavernCardCodec.decode(SillyTavernCardCodec.encode(card, version, includeSecrets = true))
            assertEquals(book, full.card.characterBook)
        }
    }

    @Test fun `旧卡仅在外壳携带世界书时导入并按受众授权重建`() {
        val mirror = """"character_book":{"entries":[{"id":"mirror","content":"私密镜像","visibleRoles":["GM"]}]}"""
        for (data in listOf("""{"name":"旅人"}""", """{"name":"旅人","character_book":{"entries":[]}}""")) {
            val input = """{"spec":"chara_card_v2","spec_version":"2.0",$mirror,"data":$data}"""
            val card = SillyTavernCardCodec.decode(input).card
            val publicJson = SillyTavernCardCodec.encode(card, CardSpecVersion.V2)
            assertFalse(publicJson.contains("私密镜像"))
            assertEquals(emptyList<LorebookEntry>(), SillyTavernCardCodec.decode(publicJson).card.characterBook?.entries)
            val includesMirror = SillyTavernCardCodec.encode(card, CardSpecVersion.V2, includeSecrets = true).contains("私密镜像")
            assertEquals("character_book" !in data, includesMirror)
        }
    }

    @Test fun `保留外壳第三方扩展并剥离应用镜像私密数据`() {
        val source = """{"spec":"chara_card_v2","spec_version":"2.0","extensions":{"vendor":[1,2],
          "infinity_deck":{"secret_notes":"外壳密文","tts_override":{"voice":"私用"},"future":true}},"data":{"name":"旅人"}}"""
        val imported = SillyTavernCardCodec.decode(source)
        val exported = SillyTavernCardCodec.encode(imported.card, CardSpecVersion.V2)
        val extensions = Json.parseToJsonElement(exported).jsonObject.getValue("extensions").jsonObject
        assertEquals(JsonArray(listOf(JsonPrimitive(1), JsonPrimitive(2))), extensions["vendor"])
        assertEquals(JsonObject(mapOf("future" to JsonPrimitive(true))), extensions["infinity_deck"])
        assertFalse(exported.contains("外壳密文"))
        assertFalse(exported.contains("私用"))
        assertThrows(IllegalArgumentException::class.java) {
            SillyTavernCardCodec.decode("""{"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"旅人","group_only_greetings":"坏类型"}}""")
        }
    }

    @Test fun `JSON 限制字节和嵌套并拒绝错误信封`() {
        val prefix = """{"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"{[\"字","future":"""
        fun nested(depth: Int) = prefix + "[".repeat(depth) + "0" + "]".repeat(depth) + "}}"
        assertTrue(SillyTavernCardCodec.decode(nested(46)).card.rawSpecJson.containsKey("future"))
        assertThrows(IllegalArgumentException::class.java) { SillyTavernCardCodec.decode(nested(47)) }
        assertThrows(IllegalArgumentException::class.java) { SillyTavernCardCodec.decode(nested(1) + " ".repeat(1 shl 20)) }
        assertThrows(IllegalArgumentException::class.java) {
            SillyTavernCardCodec.encode(ExportableCharacterCard("旅人", description = "雾".repeat(400_000)))
        }
        assertThrows(IllegalArgumentException::class.java) { SillyTavernCardCodec.decode("""{"spec":"chara_card_v3","spec_version":"2.0","data":{"name":"错误版本"}}""") }
        assertThrows(IllegalArgumentException::class.java) { SillyTavernCardCodec.decode("""{"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"a","name":"b"}}""") }
    }

    @Test fun `宏大小写不敏感且替换文本只写入一次`() {
        assertEquals("{{user}}/{{char}}/{{user}}/{{OTHER}}/{尾巴",
            StoryMacroExpander.expand("{{CHAR}}/{{uSeR}}/{{char}}/{{OTHER}}/{尾巴", "{{user}}", "{{char}}"))
        assertEquals("a你{{ user }}b", StoryMacroExpander.expand("a{{user}}{{ user }}b", "我", "你"))
    }
}
