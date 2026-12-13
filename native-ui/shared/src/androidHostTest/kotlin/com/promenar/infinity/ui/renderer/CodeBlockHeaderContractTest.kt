package com.promenar.infinity.ui.renderer

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.jupiter.api.Test

class CodeBlockHeaderContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private val source: String by lazy {
        resolveSharedSource(nativeUiRoot, "ui/renderer/CodeBlockHeader.kt").readText()
    }

    private val english: String by lazy {
        nativeUiRoot.resolve("shared/src/commonMain/composeResources/values/strings.xml").readText()
    }

    private val chinese: String by lazy {
        nativeUiRoot.resolve("shared/src/commonMain/composeResources/values-zh-rCN/strings.xml").readText()
    }

    @Test
    fun `代码块工具栏的每个动作都使用48dp触控目标`() {
        assertThat(source).contains("private val CodeBlockActionTouchTarget = 48.dp")
        assertThat(
            Regex("Modifier\\.size\\(CodeBlockActionTouchTarget\\)").findAll(source).count(),
        ).isEqualTo(4)
        assertThat(source).doesNotContain("modifier = Modifier.size(28.dp)")
    }

    @Test
    fun `代码块及工具栏动作只从本地化资源取得无障碍描述`() {
        listOf(
            "code_block_description",
            "code_block_plain_text",
            "code_block_full_screen",
            "code_block_export_png",
            "code_block_edit",
            "code_block_save",
            "code_block_copy",
            "code_block_copied",
        ).forEach { name ->
            assertThat(english).contains("name=\"$name\"")
            assertThat(chinese).contains("name=\"$name\"")
            assertThat(source).contains("Res.${if (name == "code_block_description") "plurals" else "string"}.$name")
        }

        listOf(
            "\"Full screen\"",
            "\"Export PNG\"",
            "\"Edit code\"",
            "\"Save\"",
            "\"Copy\"",
            "\"Copied\"",
            "\"Code block in",
        ).forEach { hardCodedDescription ->
            assertThat(source).doesNotContain(hardCodedDescription)
        }
    }

    @Test
    fun `代码块表面使用Material3主题角色且行号沟槽不进入无障碍焦点`() {
        assertThat(source).contains("MaterialTheme.colorScheme")
        assertThat(source).contains("MaterialTheme.typography")
        assertThat(source).contains("MaterialTheme.shapes")
        assertThat(source).doesNotContain("InfinityColors")
        assertThat(source).doesNotContain("InfinityTypography")
        assertThat(source).doesNotContain("InfinityShapes")
        assertThat(Regex("""\.clearAndSetSemantics \{ \}""").findAll(source).count())
            .isAtLeast(2)
    }
}
