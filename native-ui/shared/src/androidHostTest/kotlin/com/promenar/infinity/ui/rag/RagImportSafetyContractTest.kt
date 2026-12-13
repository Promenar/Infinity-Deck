package com.promenar.infinity.ui.rag

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.jupiter.api.Test

class RagImportSafetyContractTest {
    @Test
    fun `RagViewModel不得自行无界读取或把二进制伪装成文本`() {
        val nativeUiRoot = findNativeUiRoot()
        val viewModelSource = resolveSharedSource(nativeUiRoot, "ui/rag/RagViewModel.kt").readText()
        val androidViewModelSource = resolveSharedSource(nativeUiRoot, "ui/rag/RagViewModelAndroid.kt").readText()
        val androidImportSource = resolveSharedSource(nativeUiRoot, "ui/rag/RagDocumentImportAndroid.kt").readText()
        val combined = listOf(viewModelSource, androidViewModelSource, androidImportSource).joinToString("\n")

        assertThat(combined).doesNotContain(".readBytes()")
        assertThat(combined).doesNotContain("Binary file:")
        assertThat(androidImportSource).contains("SharedFileImporter")
        assertThat(androidImportSource).contains("AndroidSafContentSource")
    }
}
