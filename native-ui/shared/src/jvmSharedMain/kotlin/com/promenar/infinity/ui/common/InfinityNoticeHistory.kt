package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** 来源由发布业务指定，不从当前页面、自由文本或堆栈猜测。 */
enum class InfinityNoticeSource(val label: String) {
    APP("应用"), CHAT("会话"), AGENT("智能体"), THEATER("剧场"), STUDIO("画室"),
    MEDIA("媒体"), RECORDING("录音"), LIBRARY("资料"), MEMORY("记忆"), FILES("文件"),
    MODEL("模型"), NETWORK("网络"), SYNC("同步"), SETTINGS("设置"), SKILLS("技能"),
    SSH("SSH"), LINUX("Linux"), COMMAND("命令"), KEYCHAIN("钥匙串"), SECRET("保密操作"), DOCUMENT("文档"),
    TRANSFER("传输"), SHARE("分享"), BACKUP("备份"), DEVELOPER("开发者选项"),
}

@Immutable
data class InfinityNoticeRecord(
    val id: Long,
    val text: String,
    val source: String,
    val severity: InfinityNoticeSeverity,
    val important: Boolean,
    val at: Long,
    val read: Boolean = false,
    val recovered: Boolean = false,
    val count: Int = 1,
)

private const val KEEP_MILLIS = 7L * 86_400_000L
private const val MAX_ROWS = 500
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

/** 只保留本进程内的摘要。弹层有自己的当前消息和避让栈，历史由根窗口共享。 */
internal val appNoticeHistory = InfinityNoticeHistory()

@Composable
internal fun rememberChildNoticeController(): InfinityNoticeController {
    val history = LocalInfinityNoticeController.current?.history
    return remember(history) { InfinityNoticeController(history ?: appNoticeHistory) }
}

@Stable
class InfinityNoticeHistory(private val clock: () -> Long = System::currentTimeMillis) {
    private data class Entry(
        val row: InfinityNoticeRecord,
        val event: List<Byte>?,
        val content: List<Byte>,
    )

    private var serial = 0L
    private var entries by mutableStateOf<List<Entry>>(emptyList())
    val rows by derivedStateOf { entries.map { it.row } }
    val unread by derivedStateOf { rows.count { it.important && !it.read && !it.recovered } }

    @Synchronized
    fun read(id: Long) = update { if (it.id == id) it.copy(read = true) else it }

    @Synchronized
    fun readAll() = update { it.copy(read = true) }

    @Synchronized
    fun delete(id: Long) { entries = entries.filterNot { it.row.id == id } }

    @Synchronized
    fun clear() { entries = emptyList() }

    @Synchronized
    fun prune() {
        val now = clock()
        entries = entries.filter { now - it.row.at < KEEP_MILLIS }
    }

    /** 只解除同一业务对象的提醒，不触发重试、审批或撤销。 */
    @Synchronized
    fun recover(source: InfinityNoticeSource, eventId: String) {
        if (eventId.isBlank()) return
        val key = fingerprint(eventId)
        entries = entries.map {
            val row = it.row
            if (row.source == source.label && row.important && it.event == key) {
                it.copy(row = row.copy(read = true, recovered = true))
            } else it
        }
    }

    private fun update(transform: (InfinityNoticeRecord) -> InfinityNoticeRecord) {
        entries = entries.map { it.copy(row = transform(it.row)) }
    }

    @Synchronized
    internal fun publish(
        source: InfinityNoticeSource,
        severity: InfinityNoticeSeverity,
        message: String,
        eventId: String?,
        important: Boolean,
    ) {
        val now = clock()
        val text = safeNoticeText(source, message, severity)
        val event = eventId?.takeIf { it.isNotBlank() }?.let(::fingerprint)
        val content = fingerprint(if (source.restricted || text.startsWith("保密操作")) text else message)
        val live = entries.filter { now - it.row.at < KEEP_MILLIS }
        val same = live.firstOrNull {
            val row = it.row
            !row.recovered && now - row.at in 0L..60_000L && row.source == source.label &&
                row.severity == severity && row.important == important && it.event == event && it.content == content
        }?.row
        val row = same?.copy(at = now, count = same.count + 1, read = false)
            ?: InfinityNoticeRecord(++serial, text, source.label, severity, important, now)
        entries = buildList {
            add(Entry(row, event, content))
            for (item in live) {
                if (size == MAX_ROWS) break
                if (item.row.id != row.id) add(item)
            }
        }
    }

    fun time(row: InfinityNoticeRecord): String {
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(row.at).atZone(zone)
        val today = Instant.ofEpochMilli(clock()).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(at.toLocalDate(), today)
        val prefix = when {
            days <= 0 -> ""
            days == 1L -> "昨天 "
            else -> "${days}天前 "
        }
        return prefix + at.format(clockFormat)
    }
}

// 合并及恢复匹配只用摘要，避免保留路径、远端异常、对象名和业务标识。
private fun fingerprint(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toList()

// 只回看可核对的固定文案。动态参数、未知消息和外部异常都不能原样进入历史。
private val InfinityNoticeSource.restricted: Boolean
    get() = this == InfinityNoticeSource.KEYCHAIN || this == InfinityNoticeSource.SECRET

private val countPhrases = Regex(
    """(?:已删除 [0-9]{1,6} 条(?:录音|消息(?:及其记忆)?)?|已读 [0-9]{1,6} 条|已(?:启用|停用) [0-9]{1,6}|[0-9]{1,6} 个技能未能切换)""",
)
private val safePhrases = setOf(
    "已重置“不限轮次 + 免批准”的确认", "无法读取这张照片，已保留当前照片", "指纹一致", "公钥已复制。", "无权查看该内容",
    "无法加载图片", "需要存储权限", "所选录音已不可删除。", "没有可以接收导出文件的应用", "在系统快捷设置的编辑页面添加",
    "已关闭开发者模式", "已复制 ADB 采集命令", "所选会话暂无可导出的轨迹数据", "已提交回答 · 本步后送达", "已提交方案决定 · 本步后送达",
    "此分享内容无法安全导入", "待处理分享内容过多，请稍后重试", "该文件已在待导入队列中", "上下文已压缩",
    "记忆已变化，请重新打开", "已达 200 条上限", "此范围已有同名记忆", "操作未完成，请稍后重试", "暂无其他可用范围",
    "已复制", "代码已复制", "命令已复制", "已复制到剪贴板", "已复制路径", "已复制版本信息", "已复制 SHA-256",
    "已保存", "已保存修改", "已保存你的修改", "保存失败", "保存失败，原配置未变", "已删除", "删除失败",
    "已保存图片", "已保存到相册", "图片已保存", "已设为聊天壁纸", "已删除壁纸图片", "已按壁纸主色更新强调色",
    "图片加载失败", "图片保存失败", "分享失败", "导出失败", "导出成功", "导入失败", "下载失败", "传输失败",
    "操作已完成", "操作失败", "操作失败，请重试", "操作失败，请重试。", "已撤销", "已删除记忆", "已删除消息并回退分支",
    "会话删除失败，请重试", "会话提示词已更新", "上下文压缩失败", "回答已保存，重新打开会话继续",
    "笔记已保存", "已导入到知识文档", "已开始重建索引", "已开始抽取知识图谱", "已更新图谱设置", "已重新开始解析",
    "图表尚未就绪", "抓取 3D 画面失败", "已添加目录", "已移出位置列表", "已重命名", "已解压", "已生成 ZIP",
    "已加入传输管理队列", "已加入预览缓存队列", "下载任务已加入传输队列", "已清理远程预览缓存", "远程目录已保存",
    "连接成功", "连接失败", "连接超时", "模型请求超时", "已移除提供商", "已恢复自动定价", "已保存自定义单价",
    "备份已上传", "备份已导出", "数据已从备份恢复完成", "同步未能完成", "同步异常", "WebDAV 配置已保存",
    "技能已恢复", "安装失败", "已登录 GitHub", "已退出登录", "已添加到系统快捷设置", "快捷设置面板中已存在该磁贴",
    "已创建章节存档点", "已删除章节存档点", "已保存为房间场景", "剧本大纲已更新", "已派发给画室后台生成",
    "已新增状态字段", "已删除状态字段", "已保存状态字段", "已更新字段可见范围", "已更新本房玩家人设",
    "Copied", "Copied to clipboard", "Saved", "Saved changes", "Deleted", "Memory deleted", "Image saved",
    "Saved to Photos", "Export failed", "Save failed", "Share failed", "Download failed", "Connection failed",
)

private val safePrefixes = listOf(
    "会话文件已归档至知识库", "会话文件已转为项目空间", "已复制到剪贴板", "已保存到相册",
    "已保存到", "已保存 ", "已复制 ", "已删除", "已导入", "已导出", "已归档", "已恢复", "已添加", "已更新",
    "分享失败", "导出失败", "导入失败", "保存失败", "打开失败", "执行失败", "技能安装失败", "分支工作区未能移除",
    "Saved to ", "Copied ", "Deleted ", "Export failed:", "Import failed:",
)

private fun safeNoticeText(source: InfinityNoticeSource, message: String, severity: InfinityNoticeSeverity): String {
    if (source.restricted || "保密" in message || message.contains("secret", ignoreCase = true)) {
        return when (severity) {
            InfinityNoticeSeverity.SUCCESS -> "保密操作已完成"
            else -> "保密操作通知"
        }
    }
    if (source != InfinityNoticeSource.APP) {
        if (message.length <= 100 && (message in safePhrases || countPhrases.matches(message))) return message
        if (source == InfinityNoticeSource.RECORDING && message.startsWith("已删除") && "未能删除" in message) {
            return "部分录音未能删除"
        }
        safePrefixes.firstOrNull { message.startsWith(it) }?.let {
            return when (it) {
                "已保存到" -> "已保存"
                "Saved to " -> "Saved"
                else -> it.trimEnd(' ', ':')
            }
        }
    }
    return source.label + when (severity) {
        InfinityNoticeSeverity.SUCCESS -> "操作已完成"
        InfinityNoticeSeverity.INFO -> "操作提示"
        InfinityNoticeSeverity.WARNING -> "操作提醒"
        InfinityNoticeSeverity.ERROR -> "操作失败"
    }
}
