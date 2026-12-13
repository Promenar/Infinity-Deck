package com.promenar.infinity.data.production

/** 所有路径为会话工作区虚拟路径；缺失文件返回 null，其余读取错误应抛出。 */
interface ProductionWorkspaceFiles {
    suspend fun normalizeRelativePath(sessionId: String, rawPath: String, projectRoot: String? = null): String =
        productionRelativePathSyntax(rawPath)

    suspend fun read(sessionId: String, path: String): ByteArray?
    /** 查询工作区文件最近修改时间（毫秒时间戳）；缺失或后端不支持时返回 null。 */
    suspend fun lastModified(sessionId: String, path: String): Long? = null
    /** 实现须使用条件写入，避免覆盖读取之后被外部修改的内容。expectedSha256 为 null 时仅新建。 */
    suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?)
    suspend fun isImageOrVideo(sessionId: String, path: String): Boolean
    /** 浅层安全扫描当前会话工作区中已存在的 `production.json` 相对路径列表。 */
    suspend fun findManifestPaths(sessionId: String): List<String> = emptyList()
}

/** 制作运行时还需要按项目根查询可审计的媒体。 */
interface ProductionRuntimeFiles : ProductionWorkspaceFiles {
    suspend fun listProductionMedia(sessionId: String, production: Production): List<String>
}
