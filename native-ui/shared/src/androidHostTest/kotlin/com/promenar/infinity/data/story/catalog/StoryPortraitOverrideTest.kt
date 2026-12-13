package com.promenar.infinity.data.story.catalog

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import org.junit.Test

class StoryPortraitOverrideTest {
    private val original = StoryPortraitAsset("library.png")
    private val outfit = StoryPortraitAsset("outfit.png")
    private val happy = StoryPortraitAsset("outfit-happy.png")

    private fun seat(overrideJson: String) = SessionParticipantEntity(
        "actor", "room", "CHARACTER", null, null, "演员", null,
        """{"portraitManifest":{"default":{"path":"library.png"},"expressions":{"happy":{"path":"library-happy.png"}}},$overrideJson}""",
        sortIndex = 0, createdAt = 1, updatedAt = 1,
    )

    @Test fun `旧版单图换装不得回退角色库情绪图`() {
        val seat = seat(""""roomPortraitOverride":{"path":"outfit.png"}""")
        assertThat(seat.resolvePortrait("happy")).isEqualTo(outfit)
    }

    @Test fun `仅有覆盖情绪槽时未知情绪仍在覆盖包内回退`() {
        val seat = seat(""""roomPortraitOverrideManifest":{"expressions":{"happy":{"path":"outfit-happy.png"}}}""")
        assertThat(seat.resolvePortrait("angry")).isEqualTo(happy)
        assertThat(seat.resolvePortrait()).isEqualTo(happy)
    }

    @Test fun `覆盖包的中性槽优先于默认且新包优先于旧单图`() {
        val seat = seat(""""roomPortraitOverride":{"path":"outfit.png"},"roomPortraitOverrideManifest":{"default":{"path":"new.png"},"expressions":{"neutral":{"path":"neutral.png"}}}""")
        assertThat(seat.resolvePortrait("angry")?.path).isEqualTo("neutral.png")
        assertThat(seat.portraitPaths()).containsAtLeast("outfit.png", "new.png", "neutral.png", original.path)
    }
    @Test fun `空覆盖回退库清单旧单图补齐新包默认槽`() {
        val empty = seat(""""roomPortraitOverrideManifest":{}""")
        assertThat(empty.effectivePortraitOverrideManifest()).isNull()
        assertThat(empty.effectiveExpressionMoods()).containsExactly("happy")
        val partial = seat(""""roomPortraitOverride":{"path":"outfit.png"},"roomPortraitOverrideManifest":{"expressions":{"happy":{"path":"outfit-happy.png"}}}""")
        assertThat(partial.resolvePortrait(" HAPPY ")).isEqualTo(happy)
        assertThat(partial.resolvePortrait("angry")).isEqualTo(outfit)
        assertThat(partial.roomPortraitOverride()).isEqualTo(outfit)
        assertThat(partial.effectiveExpressionMoods()).containsExactly("happy")
    }

}
