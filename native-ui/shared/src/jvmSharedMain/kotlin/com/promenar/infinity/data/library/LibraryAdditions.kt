package com.promenar.infinity.data.library

import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.repository.WorkspaceTextContentPolicy
import com.promenar.infinity.data.repository.WorkspaceTextPolicyException
import com.promenar.infinity.domain.library.LibraryDay
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.utils.SensitiveDataRedactor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

data class LibraryDayCount(val dayIndex: Int, val total: Int)

data class LibraryPreviewRow(
    val path: String,
    val name: String,
    val mimeType: String?,
    val hash: String,
    val metadata: String?,
    val excerpt: String?,
)

/** 订阅期间在下一次本地零点切换日期，跨时区或设备校时后最多一小时重查日历。 */
internal fun libraryCalendar(
    now: () -> Long,
    zone: () -> ZoneId = ZoneId::systemDefault,
): Flow<Pair<LocalDate, ZoneId>> = flow {
    while (true) {
        val current = now()
        val local = zone()
        val today = Instant.ofEpochMilli(current).atZone(local).toLocalDate()
        emit(today to local)
        val next = today.plusDays(1).atStartOfDay(local).toInstant().toEpochMilli()
        delay((next - current).coerceIn(1L, 3_600_000L))
    }
}.distinctUntilChanged()

internal fun FileEntryDao.libraryWeek(root: String, today: LocalDate, zone: ZoneId): Flow<List<LibraryDay>> {
    val first = today.minusDays(6)
    fun boundary(day: Long) = first.plusDays(day).atStartOfDay(zone).toInstant().toEpochMilli()
    return observeLibraryDayCounts(
        root, boundary(0), boundary(1), boundary(2), boundary(3),
        boundary(4), boundary(5), boundary(6), boundary(7),
    ).map { rows ->
        val counts = rows.associate { it.dayIndex to it.total }
        List(7) { i -> LibraryDay(first.plusDays(i.toLong()), counts[i] ?: 0) }
    }
}

private val whitespace = Regex("\\s+")

/** 首页可直接看到的内容须同时满足文件可读、索引归属和版本匹配。旧索引缺少依据时只显示属性。 */
internal fun LibraryPreviewRow.safeExcerpt(documentId: String): String? {
    val cleanPath = normalizedLibraryPath(path) ?: return null
    if (cleanPath == "/" || WorkspaceInternalPaths.containsReservedPath(cleanPath) ||
        SensitiveDataRedactor.isSensitivePath(cleanPath) || SensitiveDataRedactor.isSensitivePath(name)
    ) return null
    val extension = name.substringAfterLast('.', "").lowercase()
    val mime = mimeType?.substringBefore(';')?.trim()?.lowercase()
    val extractedMime = when (extension) {
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        else -> null
    }
    if (extractedMime != null) {
        if (!mime.isNullOrEmpty() && mime != extractedMime) return null
    } else {
        try {
            WorkspaceTextContentPolicy().requireSupportedType(name, mimeType)
        } catch (_: WorkspaceTextPolicyException) {
            return null
        }
    }
    val fields = metadata?.let { raw -> runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() } ?: return null
    fun field(key: String) = (fields[key] as? JsonPrimitive)?.content
    if (field("type") != "document" || field("fileUuid") != documentId || field("chunkIndex") != "0" ||
        hash.isBlank() || field("contentHash") != hash
    ) return null
    val text = excerpt?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (SensitiveDataRedactor.redactSecretsOnly(text) != text) return null
    return text.replace(whitespace, " ")
}
