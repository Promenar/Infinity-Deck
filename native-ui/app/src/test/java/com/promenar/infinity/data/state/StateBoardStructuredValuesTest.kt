package com.promenar.infinity.data.state

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class StateBoardStructuredValuesTest {
    @Test fun `库存与时钟具有可序列化的缺省值`() {
        val board = StateBoardEngine.define(null, "状态", listOf(
            StateField("bag", "库存", "inventory"),
            StateField("timer", "时钟", "clock"),
        ), 1)

        assertEquals(json("[]"), board.fields[0].value)
        assertEquals(json("""{"current":0,"max":4,"status":"ACTIVE"}"""), board.fields[1].value)
        assertEquals(board, Json.decodeFromString<StateBoard>(Json.encodeToString(board)))
    }

    @Test fun `支持类型 操作 状态与容量契约`() {
        val engine = StateBoardEngine
        assertEquals(listOf("text", "number", "meter", "list", "inventory", "clock"), engine.SUPPORTED_TYPES.toList())
        assertEquals(listOf("set", "increment", "append", "remove", "clear"), engine.SUPPORTED_OPS.toList())
        assertEquals(listOf("ACTIVE", "TRIGGERED", "CANCELLED"), engine.CLOCK_STATUSES.toList())
        assertEquals(listOf(20, 2000, 50, 200, 80, 40, 50, 16, 50, 40, 80, 60, 120), listOf(
            engine.MAX_FIELDS, engine.MAX_TEXT, engine.MAX_ITEMS, engine.MAX_ITEM_TEXT, engine.MAX_TITLE,
            engine.MAX_LABEL, engine.MAX_OPERATIONS, engine.MAX_UNIT, engine.MAX_INVENTORY_ITEMS,
            engine.MAX_INVENTORY_NAME, engine.MAX_INVENTORY_NOTE, engine.MAX_CLOCK_DEADLINE, engine.MAX_CLOCK_ON_TRIGGER,
        ))
        assertThrows(IllegalArgumentException::class.java) {
            engine.define(null, "状态", listOf(StateField("bag", "库存", "inventory", unit = "件")), 0)
        }
    }

    @Test fun `库存替换 逐条合并和扣减保留十进制精度与顺序`() {
        var bag = board("inventory")
        bag = edit(bag, "set", """[{"name":" 钥匙 ","qty":0.1,"note":"旧"},{"name":"地图","qty":1,"note":" "}]""")
        assertEquals(json("""[{"name":"钥匙","qty":0.1,"note":"旧"},{"name":"地图","qty":1}]"""), bag.value())
        bag = edit(bag, "append", """{"name":"钥匙","qty":0.2}""")
        assertEquals(JsonPrimitive(0.3), bag.value().jsonArray.first().jsonObject["qty"])
        bag = edit(bag, "append", """[{"name":" 钥匙 ","qty":0.2,"note":"新"},{"name":"钥匙","qty":0.1,"note":null},{"name":"灯","qty":1}]""")
        assertEquals(json("""[{"name":"钥匙","qty":0.6,"note":"新"},{"name":"地图","qty":1},{"name":"灯","qty":1}]"""), bag.value())
        bag = edit(bag, "remove", """{"name":" 钥匙 ","qty":0.4}""")
        assertEquals(JsonPrimitive(0.2), bag.value().jsonArray.first().jsonObject["qty"])
        bag = edit(bag, "remove", """[{"name":"不存在","qty":1},{"name":"钥匙","qty":0.2},{"name":"地图","qty":2},"不存在"]""")
        assertEquals(json("""[{"name":"灯","qty":1}]"""), bag.value())
        assertEquals(bag, edit(bag, "remove", """"不存在""""))
        assertEquals(json("[]"), edit(bag, "remove", """"灯"""").value())
        assertEquals(json("[]"), edit(bag, "remove", """["灯"]""").value())
        assertEquals(json("[]"), edit(bag, "remove", """{"name":"灯"}""").value())
        assertEquals(json("[]"), edit(bag, "remove", """{"name":"灯","qty":null}""").value())
        assertEquals(json("[]"), edit(bag, "clear").value())
        assertThrows(IllegalArgumentException::class.java) { edit(bag, "increment", "1") }
        assertEquals(bag, Json.decodeFromString<StateBoard>(Json.encodeToString(bag)))
    }

    @Test fun `库存拒绝超额 越界 重复和多余字段且更新原子失败`() {
        val bag = board("inventory", """[{"name":"满","qty":1000000000000}]""")
        val invalidItems = listOf(
            """{"name":"a","qty":0}""", """{"name":"a","qty":-1}""", """{"name":"a","qty":"12"}""",
            """{"name":"a","qty":1e1000}""", """{"name":"a","qty":true}""",
            """{"name":"a","qty":1,"owner":"角色"}""", """{"name":"a","qty":1,"note":false}""",
            """{"name":" ","qty":1}""", """{"name":"${"字".repeat(41)}","qty":1}""",
            """{"name":"物","qty":1,"note":"${"字".repeat(81)}"}""",
        )
        for (item in invalidItems) {
            assertThrows(item, StateInputException::class.java) { edit(bag, "set", "[$item]") }
            assertThrows(item, StateInputException::class.java) { edit(bag, "append", item) }
        }
        assertThrows(StateInputException::class.java) {
            edit(bag, "set", """[{"name":"a","qty":1},{"name":" a","qty":2}]""")
        }
        val full = (1..50).joinToString(",", "[", "]") { """{"name":"$it","qty":1}""" }
        assertEquals(50, edit(bag, "set", full).value().jsonArray.size)
        assertThrows(StateInputException::class.java) {
            edit(bag, "append", full)
        }
        assertThrows(StateInputException::class.java) {
            edit(bag, "set", full.dropLast(1) + """,{"name":"额外","qty":1}]""")
        }
        for (input in listOf(
            """{"name":"满","qty":0}""", """{"name":"满","qty":-1}""", """{"name":"满","qty":"1"}""",
            """{"name":"满","qty":1000000000001}""", """{"name":"满","note":"额外"}""", """[{"name":"无","qty":0}]""",
        )) {
            assertThrows(input, StateInputException::class.java) { edit(bag, "remove", input) }
        }
        val failure = assertThrows(StateInputException::class.java) {
            StateBoardEngine.update(bag, listOf(
                StateOperation("field", "append", json("""{"name":"新","qty":1}""")),
                StateOperation("field", "append", json("""[{"name":"新","qty":2},{"name":"满","qty":0.01}]""")),
            ), 2)
        }
        assertEquals("/operations/1/value/1/qty", failure.path)
        assertEquals(json("""[{"name":"满","qty":1000000000000}]"""), bag.value())
        assertEquals(1L, bag.fields.single().updatedAt)
    }

    @Test fun `字符串数量仅在入口归一化且保留原入参指针`() {
        val bag = StateField("field", "库存", "inventory", json("""[{"name":"物","qty":"0.120"}]"""))
        assertEquals(json("""[{"name":"物","qty":0.120}]"""), StateValueNormalizer.definition(bag).value)
        val samples = listOf(
            Triple("set", """[{"name":"物","qty":"1"}]""", """[{"name":"物","qty":1}]"""),
            Triple("append", """{"name":"物","qty":"1.25"}""", """{"name":"物","qty":1.25}"""),
            Triple("append", """[{"name":"物","qty":"1"}]""", """[{"name":"物","qty":1}]"""),
            Triple("remove", """["旧",{"name":"物","qty":"1"},{"name":"灯"},{"name":"盐","qty":null}]""",
                """["旧",{"name":"物","qty":1},{"name":"灯"},{"name":"盐","qty":null}]"""),
        )
        for ((op, input, expected) in samples) {
            assertEquals(json(expected), StateValueNormalizer.operation("inventory", StateOperation("field", op, json(input))).value)
        }
        val invalid = assertThrows(StateInputException::class.java) {
            StateValueNormalizer.operation("inventory", StateOperation("field", "remove", json("""["旧",{"name":"物","qty":"0"}]""")))
        }
        assertEquals("/1/qty", invalid.path)
        assertEquals("string", invalid.receivedType)
        val unknown = assertThrows(StateInputException::class.java) {
            StateValueNormalizer.operation("inventory", StateOperation("field", "append", json("""{"name":"物","qty":1,"a/b~c":0}""")))
        }
        assertEquals("/a~1b~0c", unknown.path)
    }

    @Test fun `时钟归一化后保留元数据并按推进和复位维护状态`() {
        val clock = board("clock", """{"current":0.1,"max":0.3,"status":null,"deadline":"明日","on_trigger":"响铃"}""")
        assertEquals("ACTIVE", clock.status())
        val triggered = edit(clock, "increment", "0.2")
        assertEquals(json("""{"current":0.3,"max":0.3,"status":"TRIGGERED","deadline":"明日","on_trigger":"响铃"}"""), triggered.value())
        assertEquals(triggered, edit(triggered, "increment", "1000000000000"))
        val reversed = edit(triggered, "increment", "-0.1")
        assertEquals("ACTIVE", reversed.status())
        assertEquals(JsonPrimitive(0.2), reversed.value().jsonObject["current"])
        val reset = json("""{"current":0,"max":0.3,"status":"ACTIVE","deadline":"明日","on_trigger":"响铃"}""")
        assertEquals(reset, edit(reversed, "increment", "-1000000000000").value())
        assertEquals(reset, edit(triggered, "clear").value())
        val cancelled = edit(triggered, "set", """{"current":0,"max":0.3,"status":"CANCELLED"}""")
        val cancelledAtMax = edit(cancelled, "increment", "1")
        assertEquals("CANCELLED", cancelledAtMax.status())
        assertEquals(JsonPrimitive(0.3), cancelledAtMax.value().jsonObject["current"])
        assertEquals("ACTIVE", edit(cancelled, "clear").status())
        for (op in listOf("append", "remove")) {
            assertThrows(IllegalArgumentException::class.java) { edit(clock, op, "[]") }
        }
        assertEquals(triggered, Json.decodeFromString<StateBoard>(Json.encodeToString(triggered)))
    }

    @Test fun `时钟按严格边界校验并报告原始字符串路径`() {
        val clock = board("clock")
        val ready = json("""{"current":4,"max":4,"status":"TRIGGERED"}""")
        assertEquals(ready, edit(clock, "set", """{"current":4,"max":4}""").value())
        assertEquals(ready, edit(clock, "set", """{"current":4,"max":4,"status":"ACTIVE","deadline":"  ","on_trigger":null}""").value())
        val invalid = listOf(
            """{"current":-1,"max":4}""", """{"current":5,"max":4}""", """{"current":0,"max":0}""",
            """{"current":0,"max":1000000000001}""", """{"current":"2","max":4}""", """{"max":4}""",
            """{"current":0,"max":4,"status":"active"}""", """{"current":0,"max":4,"status":false}""",
            """{"current":0,"max":4,"extra":true}""", """{"current":0,"max":4,"deadline":true}""",
            """{"current":0,"max":4,"deadline":"${"字".repeat(61)}"}""",
            """{"current":0,"max":4,"on_trigger":"${"字".repeat(121)}"}""",
        )
        for (input in invalid) {
            assertThrows(input, StateInputException::class.java) { edit(clock, "set", input) }
        }
        val input = StateField("field", "时钟", "clock", json("""{"current":"4","max":"4"}"""))
        assertEquals(ready, StateValueNormalizer.definition(input).value)
        assertEquals(ready, StateValueNormalizer.operation("clock", StateOperation("field", "set", input.value)).value)
        assertEquals(json("-0.125"), StateValueNormalizer.operation("clock", StateOperation("field", "increment", JsonPrimitive("-0.125"))).value)
        assertThrows(StateInputException::class.java) { edit(clock, "increment", """"1"""") }
        val failure = assertThrows(StateInputException::class.java) {
            StateValueNormalizer.definition(input.copy(value = json("""{"current":"0","max":"0"}""")))
        }
        assertEquals("/max", failure.path)
        assertEquals("string", failure.receivedType)
    }

    private fun board(type: String, input: String = "null") =
        StateBoardEngine.define(null, "状态", listOf(StateField("field", "字段", type, json(input))), 1)

    private fun edit(board: StateBoard, op: String, input: String = "null") =
        StateBoardEngine.update(board, listOf(StateOperation("field", op, json(input))), 2).board

    private fun StateBoard.value() = fields.single().value
    private fun StateBoard.status() = value().jsonObject.getValue("status").jsonPrimitive.content
    private fun json(value: String) = Json.parseToJsonElement(value)
}
