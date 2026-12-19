package com.promenar.infinity.data.model.catalog

/**
 * 为 `:core-local-llm` 的 [VerifiedCatalog] 暴露主应用完整云端模型目录（[PublishedModelCatalog]）视图，
 * 使 `:shared` 与 `:app` 的既有 `.catalog` 调用点保持零改动。
 */
val VerifiedCatalog.catalog: PublishedModelCatalog
    get() = (parsedPayload as? PublishedModelCatalog)
        ?: PublishedModelCatalog.fromJson(catalogBytes.decodeToString(throwOnInvalidSequence = true))
