package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.jupiter.api.Test

class SshEditorSheetContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, relativePath).readText()

    @Test
    fun `主机编辑表单的内容滚动不接力拖动面板，避免交接抖动，面板仍可从拖动条下滑关闭`() {
        val sheetSource = source("ui/common/InfinityBottomSheet.kt")
        val editorSource = source("ui/settings/SshSettingsScreen.kt")

        assertThat(sheetSource).contains("sheetGesturesEnabled = dismissEnabled,")
        assertThat(sheetSource).contains("contentDragsSheet = dragGesturesEnabled")
        assertThat(sheetSource).contains("Modifier.nestedScroll(NoSheetHandoff)")
        assertThat(editorSource).contains("dragGesturesEnabled = false")
    }
}
