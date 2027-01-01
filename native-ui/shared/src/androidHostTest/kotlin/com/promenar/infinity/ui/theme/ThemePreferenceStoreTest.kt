package com.promenar.infinity.ui.theme

import android.content.Context
import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.KeyValueStore
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ThemePreferenceStoreTest {

    private fun createStore(): ThemePreferenceStore {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { getString("theme_mode", any()) } returns null
            every { getString("theme_color_source", any()) } returns null
            every { edit() } returns editor
        }
        return ThemePreferenceStore(contextFor(prefs))
    }

    private fun contextFor(prefs: SharedPreferences): Context = mockk(relaxed = true) {
        every { getSharedPreferences("infinity_settings", Context.MODE_PRIVATE) } returns prefs
    }

    @Test
    fun `对话滚动缺键时默认顶锚开启并按会话模式分流`() {
        val preferences = mockk<KeyValueStore>(relaxed = true)
        val state = ThemePreferenceStore(preferences).state.value

        assertThat(state.turnTopAnchorEnabled).isTrue()
        assertThat(state.agentStreamScrollMode).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)
        assertThat(state.chatStreamScrollMode).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)
        assertThat(state.resolveStreamScrollMode(toolsEnabled = true)).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)
        assertThat(state.resolveStreamScrollMode(toolsEnabled = false)).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)
    }

    @Test
    fun `对话滚动策略兼容大小写并对无效值按模式回退`() {
        val backing = mutableMapOf<String, Any?>(
            "chat_agent_stream_scroll_mode" to "StAy_At_TuRn_StArT",
            "chat_pure_stream_scroll_mode" to "FOLLOW_TAIL",
        )
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { backing.toMap() }
        }
        val configured = ThemePreferenceStore(contextFor(prefs)).state.value
        assertThat(configured.resolveStreamScrollMode(toolsEnabled = true)).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)
        assertThat(configured.resolveStreamScrollMode(toolsEnabled = false)).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)

        listOf("", " ", "removed_mode").forEach { invalid ->
            backing["chat_agent_stream_scroll_mode"] = invalid
            backing["chat_pure_stream_scroll_mode"] = invalid
            val fallback = ThemePreferenceStore(contextFor(prefs)).state.value
            assertThat(fallback.agentStreamScrollMode).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)
            assertThat(fallback.chatStreamScrollMode).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `正在观察的 Store 对三个对话滚动键分别热更新且清空后回默认`() = runTest {
        val changes = MutableSharedFlow<String?>()
        val backing = mutableMapOf<String, Any?>()
        val preferences = mockk<KeyValueStore>(relaxed = true) {
            every { observeKeys() } returns changes
            every { all() } answers { backing.toMap() }
        }
        val store = ThemePreferenceStore(preferences, observeScope = backgroundScope)
        runCurrent()

        backing["chat_turn_top_anchor"] = false
        changes.emit("chat_turn_top_anchor")
        runCurrent()
        assertThat(store.state.value.turnTopAnchorEnabled).isFalse()

        backing["chat_agent_stream_scroll_mode"] = "stay_at_turn_start"
        changes.emit("chat_agent_stream_scroll_mode")
        runCurrent()
        assertThat(store.state.value.agentStreamScrollMode).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)

        backing["chat_pure_stream_scroll_mode"] = "follow_tail"
        changes.emit("chat_pure_stream_scroll_mode")
        runCurrent()
        assertThat(store.state.value.chatStreamScrollMode).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)

        backing.clear()
        changes.emit(null)
        runCurrent()
        assertThat(store.state.value.turnTopAnchorEnabled).isTrue()
        assertThat(store.state.value.agentStreamScrollMode).isEqualTo(ChatStreamScrollMode.FOLLOW_TAIL)
        assertThat(store.state.value.chatStreamScrollMode).isEqualTo(ChatStreamScrollMode.STAY_AT_TURN_START)
    }

    @Test
    fun `缺失偏好默认 dark 与 Infinity Deck 颜色源`() = runTest {
        val store = createStore()
        val state = store.state.value

        assertThat(state).isEqualTo(
            InfinityThemePreferences(
                mode = InfinityThemeMode.DARK,
                colorSource = InfinityColorSource.INFINITY,
            ),
        )
    }

    @Test
    fun `mode 和 colorSource 持久化恢复`() = runTest {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { edit() } returns editor
            every { getString("theme_mode", any()) } returns "SYSTEM"
            every { getString("theme_color_source", any()) } returns "DYNAMIC"
        }

        val store = ThemePreferenceStore(contextFor(prefs))
        store.setMode(InfinityThemeMode.SYSTEM)
        store.setColorSource(InfinityColorSource.DYNAMIC)

        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.SYSTEM)
        assertThat(store.state.value.colorSource).isEqualTo(InfinityColorSource.DYNAMIC)

        verify { editor.putString("theme_mode", "system") }
        verify { editor.putString("theme_color_source", "dynamic") }
        verify(exactly = 2) { editor.apply() }
    }

    @Test
    fun `Bettbox 外观偏好立即更新并写入持久化存储`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        every { editor.putLong(any(), any()) } returns editor
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.putFloat(any(), any()) } returns editor
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { contains(any()) } returns false
            every { getString("theme_mode", any()) } returns null
            every { getString("theme_color_source", any()) } returns null
            every { edit() } returns editor
        }
        val store = ThemePreferenceStore(contextFor(prefs))

        store.setPrimaryColor(0xFF6366F1L)
        store.setPureBlack(true)
        store.setTextScale(enabled = true, scale = 1.2f)

        assertThat(store.state.value.primaryColor).isEqualTo(0xFF6366F1L)
        assertThat(store.state.value.pureBlack).isTrue()
        assertThat(store.state.value.textScaleEnabled).isTrue()
        assertThat(store.state.value.textScale).isWithin(0.001f).of(1.2f)
        verify { editor.putLong("theme_primary_color", 0xFF6366F1L) }
        verify { editor.putBoolean("theme_pure_black", true) }
        verify { editor.putBoolean("theme_text_scale_enabled", true) }
        verify { editor.putFloat("theme_text_scale", 1.2f) }
    }

    @Test
    fun `未知持久值回退到默认策略`() = runTest {
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { getString("theme_mode", any()) } returns "unknown"
            every { getString("theme_color_source", any()) } returns "mystery"
        }

        val store = ThemePreferenceStore(contextFor(prefs))

        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.DARK)
        assertThat(store.state.value.colorSource).isEqualTo(InfinityColorSource.INFINITY)
    }

    @Test
    fun `外部 restore 变更无需重启直接更新状态`() {
        val changeListenerSlot = slot<SharedPreferences.OnSharedPreferenceChangeListener>()
        val backing = mutableMapOf<String, Any?>(
            "theme_mode" to "DARK",
            "theme_color_source" to "INFINITY",
        )
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { backing.toMap() }
        }

        every { prefs.registerOnSharedPreferenceChangeListener(capture(changeListenerSlot)) } returns Unit

        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.DARK)
        assertThat(store.state.value.colorSource).isEqualTo(InfinityColorSource.INFINITY)

        backing["theme_mode"] = "LIGHT"
        backing["theme_color_source"] = "DYNAMIC"
        changeListenerSlot.captured.onSharedPreferenceChanged(prefs, "theme_mode")

        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.LIGHT)
        assertThat(store.state.value.colorSource).isEqualTo(InfinityColorSource.DYNAMIC)

        backing["motion_theater_composer_glow"] = "mesh"
        changeListenerSlot.captured.onSharedPreferenceChanged(prefs, "motion_theater_composer_glow")
        assertThat(store.state.value.motion.theaterComposer).isEqualTo(ComposerGlowStyle.MESH)

        backing["motion_theater_generation_indicator"] = "ports"
        changeListenerSlot.captured.onSharedPreferenceChanged(prefs, "motion_theater_generation_indicator")
        assertThat(store.state.value.motion.theaterIndicator).isEqualTo(GenerationIndicatorStyle.PORTS)
    }

    @Test
    fun `完成后折叠过程缺省开启并持久化关闭`() {
        val booleans = mutableMapOf<String, Boolean>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } answers {
            booleans[firstArg()] = secondArg()
            editor
        }
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { booleans.toMap() }
            every { edit() } returns editor
        }

        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.collapseFinishedTurns).isTrue()

        store.setCollapseFinishedTurns(false)
        assertThat(store.state.value.collapseFinishedTurns).isFalse()
        verify { editor.putBoolean("theme_collapse_finished_turns", false) }
        // 进程重建后从同一偏好文件读回关闭状态。
        assertThat(ThemePreferenceStore(contextFor(prefs)).state.value.collapseFinishedTurns).isFalse()
    }

    @Test
    fun `触感反馈与状态提醒缺省开启并分别持久化`() {
        val booleans = mutableMapOf<String, Boolean>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } answers {
            booleans[firstArg()] = secondArg()
            editor
        }
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { booleans.toMap() }
            every { edit() } returns editor
        }

        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.hapticsEnabled).isTrue()
        assertThat(store.state.value.statusHapticsEnabled).isTrue()
        assertThat(store.state.value.richHapticsEnabled).isTrue()
        assertThat(store.state.value.streamingHapticsEnabled).isTrue()

        store.setStatusHapticsEnabled(false)
        store.setRichHapticsEnabled(false)
        store.setStreamingHapticsEnabled(false)
        assertThat(store.state.value.hapticsEnabled).isTrue()
        assertThat(store.state.value.statusHapticsEnabled).isFalse()
        assertThat(store.state.value.richHapticsEnabled).isFalse()
        assertThat(store.state.value.streamingHapticsEnabled).isFalse()
        store.setHapticsEnabled(false)
        // 沿用旧设置项 haptic_enabled，备份恢复的值直接生效。
        verify { editor.putBoolean("haptic_enabled", false) }
        verify { editor.putBoolean("haptic_status_enabled", false) }
        verify { editor.putBoolean("haptic_rich_enabled", false) }
        verify { editor.putBoolean("haptic_streaming_enabled", false) }
        val reloaded = ThemePreferenceStore(contextFor(prefs)).state.value
        assertThat(reloaded.hapticsEnabled).isFalse()
        assertThat(reloaded.statusHapticsEnabled).isFalse()
        assertThat(reloaded.richHapticsEnabled).isFalse()
        assertThat(reloaded.streamingHapticsEnabled).isFalse()
    }

    @Test
    fun `动效样式与配色风格读取已存值，未知值回落默认`() = runTest {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { edit() } returns editor
            every { all } returns mapOf(
                "motion_composer_glow" to "bottom_strip",
                "motion_generation_indicator" to "infinity_led",
                "motion_empty_chat" to "removed_style",
                "theme_scheme_style" to "fidelity",
                "theme_recent_custom_colors" to "FFFF5A1F,zz,FF10B981",
            )
        }

        val state = ThemePreferenceStore(contextFor(prefs)).state.value

        assertThat(state.motion).isEqualTo(
            InfinityMotionStyles(
                composer = ComposerGlowStyle.BOTTOM_STRIP,
                indicator = GenerationIndicatorStyle.INFINITY_LED,
                emptyChat = EmptyChatStyle.LED_MORPH,
            ),
        )
        assertThat(state.schemeStyle).isEqualTo(InfinitySchemeStyle.FIDELITY)
        assertThat(state.recentCustomColors).containsExactly(0xFFFF5A1F.toInt(), 0xFF10B981.toInt()).inOrder()
    }

    @Test
    fun `剧场动效独立读写并可分别恢复为跟随会话`() {
        val values = mutableMapOf(
            "motion_composer_glow" to "aurora",
            "motion_generation_indicator" to "wave",
            "motion_theater_composer_glow" to "scope_screen",
            "motion_theater_generation_indicator" to "ports",
        )
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } answers {
            values[firstArg()] = secondArg()
            editor
        }
        every { editor.remove(any()) } answers {
            values.remove(firstArg())
            editor
        }
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { values.toMap() }
            every { edit() } returns editor
        }
        val store = ThemePreferenceStore(contextFor(prefs))

        assertThat(store.state.value.motion.forTheater().composer).isEqualTo(ComposerGlowStyle.MATERIAL_ONLY)
        assertThat(store.state.value.motion.forTheater().indicator).isEqualTo(GenerationIndicatorStyle.PORTS)
        assertThat(store.state.value.motion.composer).isEqualTo(ComposerGlowStyle.AURORA)
        assertThat(store.state.value.motion.indicator).isEqualTo(GenerationIndicatorStyle.WAVE)

        store.setTheaterComposerGlowStyle(ComposerGlowStyle.MESH)
        store.setTheaterGenerationIndicatorStyle(GenerationIndicatorStyle.STACKED)
        assertThat(values["motion_theater_composer_glow"]).isEqualTo("mesh")
        assertThat(values["motion_theater_generation_indicator"]).isEqualTo("stacked")
        assertThat(ThemePreferenceStore(contextFor(prefs)).state.value.motion).isEqualTo(store.state.value.motion)

        store.setTheaterComposerGlowStyle(null)
        assertThat(store.state.value.motion.forTheater().composer).isEqualTo(ComposerGlowStyle.AURORA)
        assertThat(store.state.value.motion.forTheater().indicator).isEqualTo(GenerationIndicatorStyle.STACKED)
        store.setTheaterGenerationIndicatorStyle(null)
        assertThat(store.state.value.motion.forTheater().indicator).isEqualTo(GenerationIndicatorStyle.WAVE)
        assertThat(values).doesNotContainKey("motion_theater_composer_glow")
        assertThat(values).doesNotContainKey("motion_theater_generation_indicator")
        assertThat(ThemePreferenceStore(contextFor(prefs)).state.value.motion).isEqualTo(store.state.value.motion)
    }

    @Test
    fun `剧场动效未知值和空白回退且兼容大小写`() {
        listOf(null, "", "  ", "removed_style").forEach { invalid ->
            assertThat(ComposerGlowStyle.fromOptionalPreferenceValue(invalid)).isNull()
            assertThat(GenerationIndicatorStyle.fromOptionalPreferenceValue(invalid)).isNull()
        }
        assertThat(ComposerGlowStyle.fromOptionalPreferenceValue("SCOPE_SCREEN")).isEqualTo(ComposerGlowStyle.MATERIAL_ONLY)
        assertThat(GenerationIndicatorStyle.fromOptionalPreferenceValue("InFiNiTy_LeD")).isEqualTo(GenerationIndicatorStyle.INFINITY_LED)
    }

    @Test
    fun `切换动效样式写入小写名并立即更新状态`() = runTest {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) { every { edit() } returns editor }
        val store = ThemePreferenceStore(contextFor(prefs))

        store.setComposerGlowStyle(ComposerGlowStyle.SWEEP_GRID)
        store.setGenerationIndicatorStyle(GenerationIndicatorStyle.PORTS)
        store.setEmptyChatStyle(EmptyChatStyle.MOBIUS_LED)
        store.setSchemeStyle(InfinitySchemeStyle.FIDELITY)

        assertThat(store.state.value.motion.composer).isEqualTo(ComposerGlowStyle.SWEEP_GRID)
        assertThat(store.state.value.motion.indicator).isEqualTo(GenerationIndicatorStyle.PORTS)
        assertThat(store.state.value.motion.emptyChat).isEqualTo(EmptyChatStyle.MOBIUS_LED)
        assertThat(store.state.value.schemeStyle).isEqualTo(InfinitySchemeStyle.FIDELITY)
        verify { editor.putString("motion_composer_glow", "sweep_grid") }
        verify { editor.putString("motion_generation_indicator", "ports") }
        verify { editor.putString("motion_empty_chat", "mobius_led") }
        verify { editor.putString("theme_scheme_style", "fidelity") }

        store.setSchemeStyle(InfinitySchemeStyle.BRIGHT)
        assertThat(store.state.value.schemeStyle).isEqualTo(InfinitySchemeStyle.BRIGHT)
        verify { editor.putString("theme_scheme_style", "bright") }
        assertThat(InfinitySchemeStyle.fromPreferenceValue("bright")).isEqualTo(InfinitySchemeStyle.BRIGHT)
        assertThat(InfinitySchemeStyle.fromPreferenceValue("vibrant")).isEqualTo(InfinitySchemeStyle.FIDELITY)
        assertThat(InfinitySchemeStyle.fromPreferenceValue("expressive")).isEqualTo(InfinitySchemeStyle.BRIGHT)
    }

    @Test
    fun `从未选择过动效时走新默认值：仅材质光加运行坞点阵屏、运算矩阵、灯珠变形与环境光`() {
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { getString(any(), any()) } returns null
            every { contains(any()) } returns false
        }

        val motion = ThemePreferenceStore(contextFor(prefs)).state.value.motion

        assertThat(motion.composer).isEqualTo(ComposerGlowStyle.MATERIAL_ONLY)
        assertThat(motion.runDockScope).isTrue()
        assertThat(motion.scopeDigits).isTrue()
        assertThat(motion.indicator).isEqualTo(GenerationIndicatorStyle.MATRIX)
        assertThat(motion.emptyChat).isEqualTo(EmptyChatStyle.LED_MORPH)
        assertThat(motion.surface).isEqualTo(ComposerSurfaceStyle.FROSTED)
        assertThat(motion.glassLightInfiltration).isTrue()
        assertThat(motion).isEqualTo(InfinityMotionStyles())
    }

    @Test
    fun `手动选过的旧默认值原样保留，不被新默认覆盖`() {
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } returns mapOf(
                "motion_composer_glow" to "aurora",
                "motion_generation_indicator" to "wave",
                "motion_empty_chat" to "flow",
                "motion_composer_surface" to "ambient",
            )
        }

        val motion = ThemePreferenceStore(contextFor(prefs)).state.value.motion

        assertThat(motion.composer).isEqualTo(ComposerGlowStyle.AURORA)
        assertThat(motion.indicator).isEqualTo(GenerationIndicatorStyle.WAVE)
        assertThat(motion.emptyChat).isEqualTo(EmptyChatStyle.FLOW)
        assertThat(motion.surface).isEqualTo(ComposerSurfaceStyle.AMBIENT)
    }

    @Test
    fun `选过旧点阵波形屏流光的用户迁成仅材质光，点阵屏留在运行坞`() {
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } returns mapOf(
                "motion_composer_glow" to "scope_screen",
                "motion_scope_placement" to "top_edge",
            )
        }

        val motion = ThemePreferenceStore(contextFor(prefs)).state.value.motion

        assertThat(motion.composer).isEqualTo(ComposerGlowStyle.MATERIAL_ONLY)
        assertThat(motion.runDockScope).isTrue()
        assertThat(motion.scopeDigits).isTrue()
    }

    @Test
    fun `运行坞点阵屏开关写入后读回`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { edit() } returns editor
            every { all } returns mapOf("motion_run_dock_scope" to false)
        }
        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.motion.runDockScope).isFalse()
        store.setRunDockScope(true)
        assertThat(store.state.value.motion.runDockScope).isTrue()
        verify { editor.putBoolean("motion_run_dock_scope", true) }
    }

    @Test
    fun `浮岛材质回退与写入`() {
        assertThat(ComposerSurfaceStyle.fromPreferenceValue(null)).isEqualTo(ComposerSurfaceStyle.FROSTED)
        assertThat(ComposerSurfaceStyle.fromPreferenceValue("glassy")).isEqualTo(ComposerSurfaceStyle.FROSTED)
        assertThat(ComposerSurfaceStyle.fromPreferenceValue("AMBIENT")).isEqualTo(ComposerSurfaceStyle.AMBIENT)
        assertThat(ComposerGlowStyle.fromPreferenceValue("removed")).isEqualTo(ComposerGlowStyle.MATERIAL_ONLY)
        assertThat(GenerationIndicatorStyle.fromPreferenceValue(null)).isEqualTo(GenerationIndicatorStyle.MATRIX)
        assertThat(EmptyChatStyle.fromPreferenceValue("led_morph")).isEqualTo(EmptyChatStyle.LED_MORPH)

        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) { every { edit() } returns editor }
        val store = ThemePreferenceStore(contextFor(prefs))
        store.setComposerSurfaceStyle(ComposerSurfaceStyle.AMBIENT)
        assertThat(store.state.value.motion.surface).isEqualTo(ComposerSurfaceStyle.AMBIENT)
        verify { editor.putString("motion_composer_surface", "ambient") }
    }

    @Test
    fun `全局光效浸润开关默认开启，写入关闭后读回`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { edit() } returns editor
            every { all } returns mapOf("motion_glass_light_infiltration" to false)
        }
        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.motion.glassLightInfiltration).isFalse()
        store.setGlassLightInfiltration(true)
        assertThat(store.state.value.motion.glassLightInfiltration).isTrue()
        verify { editor.putBoolean("motion_glass_light_infiltration", true) }
    }

    @Test
    fun `最近自定义色去重置顶并限制数量`() {
        val recent = (1..8).map { it }
        assertThat(pushRecentColor(recent, 5, 8)).containsExactly(5, 1, 2, 3, 4, 6, 7, 8).inOrder()
        assertThat(pushRecentColor(recent, 9, 8)).containsExactly(9, 1, 2, 3, 4, 5, 6, 7).inOrder()
        assertThat(decodeRecentColors(encodeRecentColors(listOf(0xFF000000.toInt(), 0xFFABCDEF.toInt()))))
            .containsExactly(0xFF000000.toInt(), 0xFFABCDEF.toInt()).inOrder()
    }

    @Test
    fun `从未设置过外观时走新默认：冰蓝主色与纯黑背景`() {
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } returns emptyMap()
        }

        val state = ThemePreferenceStore(contextFor(prefs)).state.value

        assertThat(state.primaryColor).isEqualTo(InfinityIceBlueSeed.value.toLong())
        assertThat(state.primaryColor).isEqualTo(InfinityDefaultPrimaryColor)
        assertThat(state.pureBlack).isTrue()
        assertThat(state.mode).isEqualTo(InfinityThemeMode.DARK)
        assertThat(InfinityPresetColors.first()).isEqualTo(InfinityIceBlueSeed)
    }

    @Test
    fun `已有的主色与纯黑设置原样保留，不被新默认覆盖`() {
        val custom = InfinityPresetColors[3].value.toLong()
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } returns mapOf(
                "theme_primary_color" to custom,
                "theme_pure_black" to false,
            )
        }

        val state = ThemePreferenceStore(contextFor(prefs)).state.value

        assertThat(state.primaryColor).isEqualTo(custom)
        assertThat(state.pureBlack).isFalse()
    }

    @Test
    fun `选过内置淡紫的写入显式标记，读回仍是内置配色而不是冰蓝`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putLong(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { edit() } returns editor
            every { all } returns mapOf("theme_primary_color" to ThemePreferenceStore.BUILT_IN_PRIMARY_COLOR)
        }

        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.primaryColor).isNull()

        store.setPrimaryColor(InfinityDefaultPrimaryColor)
        store.setPrimaryColor(null)

        assertThat(store.state.value.primaryColor).isNull()
        verify { editor.putLong("theme_primary_color", ThemePreferenceStore.BUILT_IN_PRIMARY_COLOR) }
        verify(exactly = 0) { editor.remove("theme_primary_color") }
    }

    @Test
    fun `桌面待机屏保保护范围默认全部屏幕并持久化往返`() {
        val strings = mutableMapOf<String, String>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putString(any(), any()) } answers {
            strings[firstArg()] = secondArg()
            editor
        }
        every { editor.apply() } returns Unit
        val prefs = mockk<SharedPreferences>(relaxed = true) {
            every { all } answers { strings.toMap() }
            every { edit() } returns editor
        }

        val store = ThemePreferenceStore(contextFor(prefs))
        assertThat(store.state.value.oledScreensaver.displayScope)
            .isEqualTo(DesktopScreensaverDisplayScope.ALL_DISPLAYS)

        store.setScreensaverDisplayScope(DesktopScreensaverDisplayScope.EXTERNAL_ONLY)
        assertThat(store.state.value.oledScreensaver.displayScope)
            .isEqualTo(DesktopScreensaverDisplayScope.EXTERNAL_ONLY)
        verify { editor.putString("screensaver_display_scope", "external_only") }

        val reloaded = ThemePreferenceStore(contextFor(prefs)).state.value.oledScreensaver
        assertThat(reloaded.displayScope).isEqualTo(DesktopScreensaverDisplayScope.EXTERNAL_ONLY)
    }

    @Test
    fun `跟随系统时独立写入纯黑开关，切换模式不重置偏好`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.putString(any(), any()) } returns editor
        val prefs = mockk<SharedPreferences>(relaxed = true) { every { edit() } returns editor }
        val store = ThemePreferenceStore(contextFor(prefs))
        store.setMode(InfinityThemeMode.SYSTEM)
        store.setPureBlack(false)
        assertThat(store.state.value.mode).isEqualTo(InfinityThemeMode.SYSTEM)
        store.setMode(InfinityThemeMode.DARK)
        assertThat(store.state.value.pureBlack).isFalse()
        store.setMode(InfinityThemeMode.LIGHT)
        store.setPureBlack(true)
        store.setMode(InfinityThemeMode.SYSTEM)
        assertThat(store.state.value.pureBlack).isTrue()
        verify { editor.putBoolean("theme_pure_black", false) }
        verify { editor.putBoolean("theme_pure_black", true) }
    }
}
