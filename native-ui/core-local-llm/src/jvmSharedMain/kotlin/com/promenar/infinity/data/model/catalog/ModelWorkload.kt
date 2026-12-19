package com.promenar.infinity.data.model.catalog

/**
 * 统一的模型负载形态分类（纯枚举，零业务类型依赖，供本地推荐目录与主应用云端目录共享）。
 */
enum class ModelWorkload {
    GENERATIVE_TEXT,
    EMBEDDING,
    RERANK,
    IMAGE_GENERATION,
    SPEECH,
    MUSIC,
    REALTIME,
    VIDEO,
    UNKNOWN,
}
