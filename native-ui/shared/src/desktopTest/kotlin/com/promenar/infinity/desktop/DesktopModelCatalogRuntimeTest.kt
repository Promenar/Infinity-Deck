package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.ui.common.isChatSelectionCandidate
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopModelCatalogRuntimeTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `桌面服务初始化后全局模型目录可供默认模型与全站选择器识别目录内对话模型`() {
        val paths = DesktopAppPaths.fromBaseDir(directory.toFile())
        paths.ensureCreated()
        val db = DesktopDatabaseFactory.open(paths.databaseFile)
        try {
            ModelCatalogRuntime.withUninitializedTestRuntime {
                DesktopPlatformServices(
                    appPaths = paths,
                    database = db.database,
                    secretStore = InMemoryEphemeralSecretStore(),
                    installGlobalTimeouts = true,
                ).use {
                    val record = ModelCatalogRuntime.resolver.resolveExactOrNull("gemini-3.5-flash-lite")
                    assertNotNull(record, "桌面端启动后 ModelCatalogRuntime.resolver 必须已加载内置模型目录")
                    assertEquals(ModelWorkload.GENERATIVE_TEXT, record?.workload)

                    val flashLite = ModelInfo(
                        id = "extra_gemini::gemini-3.5-flash-lite",
                        name = "Gemini 3.5 Flash Lite",
                        description = "",
                        providerName = "Gemini",
                        providerId = "extra_gemini",
                        remoteModelId = "gemini-3.5-flash-lite",
                        enabled = true,
                    ).toModelSelectionUiModel()
                    assertTrue(
                        flashLite.isChatSelectionCandidate(),
                        "依赖内置目录识别的 Gemini 3.5 Flash Lite 必须出现在快速模型与对话选择器中",
                    )

                    val flash38 = ModelInfo(
                        id = "extra_gemini::gemini-3.8-flash",
                        name = "Gemini 3.8 Flash",
                        description = "",
                        providerName = "Gemini",
                        providerId = "extra_gemini",
                        remoteModelId = "gemini-3.8-flash",
                        enabled = true,
                    ).toModelSelectionUiModel()
                    assertTrue(flash38.isChatSelectionCandidate())
                }
            }
        } finally {
            db.close()
        }
    }
}
