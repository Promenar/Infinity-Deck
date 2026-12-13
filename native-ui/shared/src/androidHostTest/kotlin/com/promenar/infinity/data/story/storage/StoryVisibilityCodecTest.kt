package com.promenar.infinity.data.story.storage

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class StoryVisibilityCodecTest {
    private val participantId = "5acfdb5c-23bc-4c9b-8a07-f4065a52c33f"
    private val otherParticipant = "f3414d54-182e-4243-a00b-000000000001"
    private val seats = setOf(participantId)

    @Test fun `公开用数据库空值且私密主体采用 ASCII 排序去重`() {
        assertThat(StoryVisibilityCodec.encode(null, seats)).isNull()
        assertThat(StoryVisibilityCodec.decode(null, seats)).isNull()
        val encoded = StoryVisibilityCodec.encode(listOf("PLAYER", "GM", participantId, "GM"), seats)
        assertThat(encoded).isEqualTo("""["$participantId","GM","PLAYER"]""")
        assertThat(StoryVisibilityCodec.decode(encoded, seats)).containsExactly(participantId, "GM", "PLAYER")
    }

    @Test fun `拒绝空数组非法主体异房间 UUID 与非规范 JSON`() {
        for (value in listOf("[]", """["NARRATOR"]""", """["$otherParticipant"]""", """["not-a-uuid"]""",
            """["PLAYER","GM"]""", """["GM","GM"]""", """[ "GM" ]""", """["\u0047M"]""",
            "[null]", "[1]", "null", "{", """["GM",]""")) {
            assertThrows(value, IllegalArgumentException::class.java) { StoryVisibilityCodec.decode(value, seats) }
        }
        for (subjects in listOf(emptyList(), listOf(otherParticipant), listOf("PLAYER", "ANNOUNCER"))) {
            assertThrows(IllegalArgumentException::class.java) { StoryVisibilityCodec.encode(subjects, seats) }
        }
    }
}
