package com.promenar.infinity.utils

/**
 * 日志后端。宿主应用在启动早期通过 [InfinityLogger.install] 注入自己的实现
 * （例如 Infinity Deck 接入结构化诊断记录器与调试开关，Infinity Voice 接入独立诊断）。
 *
 * 实现方必须自行完成脱敏：调用方只承诺 [diagnostic] 字段为经过审定的结构化元数据，
 * [log] 与 [logError] 的消息、异常信息仍可能包含敏感内容。
 */
interface InfinityLogBackend {
    fun diagnostic(event: String, fields: Map<String, Any?>)
    fun log(message: String)
    fun logError(tag: String, throwable: Throwable)
}

/**
 * 进程级日志门面，保持 `com.promenar.infinity.utils.InfinityLogger` 原有调用方式不变。
 *
 * 未安装宿主后端时使用 [PlatformDefaultLogBackend]：丢弃诊断与调试日志，错误只输出标签与异常类型，
 * 不输出异常消息或堆栈，保证底座模块在任何构建类型下都不泄露正文与凭据。
 */
object InfinityLogger {
    @Volatile
    private var backend: InfinityLogBackend = PlatformDefaultLogBackend

    /** 安装宿主日志后端；重复安装以最后一次为准。 */
    fun install(backend: InfinityLogBackend) {
        this.backend = backend
    }

    /** 当前生效的后端，供宿主扩展函数读取自身后端状态。 */
    val currentBackend: InfinityLogBackend get() = backend

    /** 仅供测试恢复默认后端。 */
    fun resetForTesting() {
        backend = PlatformDefaultLogBackend
    }

    /** 发行版可用。调用方只提供经过审定的结构化元数据。 */
    fun diagnostic(event: String, fields: Map<String, Any?> = emptyMap()) = backend.diagnostic(event, fields)

    fun log(message: String) = backend.log(message)

    fun logError(tag: String, throwable: Throwable) = backend.logError(tag, throwable)
}

/** 平台默认后端：不依赖任何宿主构建信息，只输出最小错误摘要。 */
expect object PlatformDefaultLogBackend : InfinityLogBackend {
    override fun diagnostic(event: String, fields: Map<String, Any?>)
    override fun log(message: String)
    override fun logError(tag: String, throwable: Throwable)
}

/**
 * 错误摘要只保留截断后的标签与异常类名，不包含消息与堆栈。
 * 放在对象内而非顶层函数，避免与宿主同包文件生成同名 `InfinityLoggerKt` 门面类。
 */
internal object MinimalLogSummary {
    fun of(tag: String, throwable: Throwable): String {
        val safeTag = tag.filterNot(Char::isISOControl).take(80)
        return "$safeTag: ${throwable.javaClass.simpleName.ifEmpty { "Throwable" }}"
    }
}
