package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 验证桌面端 [MotionComposerPreview] 视口可见性门控，滚出视口立即暂停动画时钟。 */
class MotionStyleSettingsDesktopTest {

    @Test
    fun `shouldRunMotionComposerPreview 在滚出视口时立即返回 false`() {
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = false,
                viewportVisible = true,
            ),
        ).isTrue()

        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = false,
                viewportVisible = false,
            ),
        ).isFalse()
    }
}
