package com.promenar.infinity.voice.app

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.runtime.EXTRA_AUTO_START_RECORDING
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * 从 Android [Intent] 抽取后的纯值快照，支持无框架桩依赖的纯 JVM 确定性解析与单测。
 */
public data class RawVoiceIntentData(
    val action: String? = null,
    val dataUri: String? = null,
    val mimeType: String? = null,
    val viewSessionExtra: String? = null,
    val autoStartExtra: Boolean = false,
    val openImportPickerExtra: Boolean = false,
    val sendStreamUri: String? = null,
    val clipUris: List<String> = emptyList(),
)

/**
 * 归一化后的宿主启动/唤醒意图目标。
 */
public data class ParsedVoiceIntent(
    val viewSessionId: String? = null,
    val autoStartRecording: Boolean = false,
    val openImportPicker: Boolean = false,
    val sharedMediaUri: String? = null,
    val sharedMimeType: String? = null,
    val matchedDeepLink: Boolean = false,
) {
    public val hasActionableTarget: Boolean
        get() = viewSessionId != null ||
            autoStartRecording ||
            openImportPicker ||
            sharedMediaUri != null ||
            matchedDeepLink
}

/**
 * Infinity Voice Android 意图与深链纯逻辑解析器：
 * 统一处理 `viewSession`、`autoStart`、`${scheme}://recording*` 深链与 `ACTION_SEND` 音视频分享过滤。
 */
public object VoiceAndroidIntentParser {
    public const val ACTION_START_RECORDING: String = "recording.start"
    public const val ACTION_OPEN_IMPORT_PICKER: String = "com.promenar.infinity.voice.action.IMPORT_MEDIA"

    public const val EXTRA_VIEW_SESSION: String = "viewSession"
    public const val EXTRA_SESSION_ID_ALT: String = "sessionId"
    public const val EXTRA_AUTO_START_ALT: String = "autoStart"
    public const val EXTRA_OPEN_IMPORT_PICKER: String = "openImportPicker"

    private const val ACTION_VIEW_VALUE: String = "android.intent.action.VIEW"
    private const val ACTION_SEND_VALUE: String = "android.intent.action.SEND"
    private const val RECORDING_DEEP_LINK_HOST: String = "recording"

    private val ALLOWED_SHARE_URI_SCHEMES: Set<String> = setOf("content", "file")
    private val GENERIC_MIME_TYPES: Set<String> = setOf("", "*/*", "application/octet-stream")
    private val RESERVED_PATH_ACTIONS: Set<String> = setOf("open", "start", "import", "session")

    /**
     * 从编译期注入的 [BuildConfig] 构造宿主唯一品牌配置。
     */
    public fun defaultBrandConfig(): VoiceBrandConfig =
        VoiceBrandConfig.Default.withOverrides(
            mapOf(
                VoiceBrandConfig.PROP_DISPLAY_NAME to BuildConfig.VOICE_DISPLAY_NAME,
                VoiceBrandConfig.PROP_APPLICATION_ID to BuildConfig.VOICE_BRAND_APPLICATION_ID,
                VoiceBrandConfig.PROP_BUNDLE_ID to BuildConfig.VOICE_BUNDLE_ID,
                VoiceBrandConfig.PROP_DEEP_LINK_SCHEME to BuildConfig.VOICE_DEEP_LINK_SCHEME,
                VoiceBrandConfig.PROP_OPEN_ACTION to BuildConfig.VOICE_OPEN_ACTION,
                VoiceBrandConfig.PROP_SYNC_SERVICE_TYPE to BuildConfig.VOICE_SYNC_SERVICE_TYPE,
                VoiceBrandConfig.PROP_VERSION_NAME to BuildConfig.VOICE_VERSION_NAME,
                VoiceBrandConfig.PROP_VERSION_CODE to BuildConfig.VOICE_VERSION_CODE.toString(),
                VoiceBrandConfig.PROP_DESKTOP_PACKAGE_VERSION to BuildConfig.VOICE_DESKTOP_PACKAGE_VERSION,
            ),
        )

    /**
     * 解析 Android [Intent] 为归一化 [ParsedVoiceIntent]。
     */
    public fun parse(
        intent: Intent?,
        brand: VoiceBrandConfig = defaultBrandConfig(),
    ): ParsedVoiceIntent {
        if (intent == null) return ParsedVoiceIntent()
        val streamUri = runCatching {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString()
        }.getOrNull()
        val clipUris = buildList {
            val clip = intent.clipData
            if (clip != null) {
                for (index in 0 until clip.itemCount) {
                    clip.getItemAt(index)?.uri?.toString()?.takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }
        val viewSessionExtra = intent.getStringExtra(EXTRA_VIEW_SESSION)
            ?.takeIf(String::isNotBlank)
            ?: intent.getStringExtra(EXTRA_SESSION_ID_ALT)?.takeIf(String::isNotBlank)
        val autoStartExtra = intent.getBooleanExtra(EXTRA_AUTO_START_RECORDING, false) ||
            intent.getBooleanExtra(EXTRA_AUTO_START_ALT, false)
        val openImportExtra = intent.getBooleanExtra(EXTRA_OPEN_IMPORT_PICKER, false)

        return parseRaw(
            raw = RawVoiceIntentData(
                action = intent.action,
                dataUri = intent.dataString,
                mimeType = intent.type,
                viewSessionExtra = viewSessionExtra,
                autoStartExtra = autoStartExtra,
                openImportPickerExtra = openImportExtra,
                sendStreamUri = streamUri,
                clipUris = clipUris,
            ),
            brand = brand,
        )
    }

    /**
     * 纯 JVM 解析入口：不依赖任何 Android 框架运行时实例。
     */
    public fun parseRaw(
        raw: RawVoiceIntentData,
        brand: VoiceBrandConfig = defaultBrandConfig(),
    ): ParsedVoiceIntent {
        val action = raw.action?.trim()
        val deepLink = if (action == null || action == ACTION_VIEW_VALUE || action == brand.openAction) {
            parseDeepLink(raw.dataUri, brand)
        } else {
            null
        }

        val explicitSessionId = sanitizeSessionId(raw.viewSessionExtra) ?: deepLink?.viewSessionId
        val autoStart = raw.autoStartExtra ||
            action == ACTION_START_RECORDING ||
            deepLink?.autoStartRecording == true
        val openImport = raw.openImportPickerExtra ||
            action == ACTION_OPEN_IMPORT_PICKER ||
            deepLink?.openImportPicker == true
        val matchedDeepLink = deepLink?.matchedDeepLink == true || action == brand.openAction

        var sharedUri: String? = null
        var sharedMime: String? = null
        if (action == ACTION_SEND_VALUE) {
            val candidateUri = raw.sendStreamUri?.trim()?.takeIf(String::isNotEmpty)
                ?: raw.clipUris.firstOrNull { it.isNotBlank() }?.trim()
            if (candidateUri != null && isAllowedShareUriScheme(candidateUri)) {
                val leafName = extractUriLeafName(candidateUri)
                if (isSupportedShareMimeType(mimeType = raw.mimeType, fileNameOrUri = leafName)) {
                    sharedUri = candidateUri
                    sharedMime = ExternalAudioImportFormats.normalizeMimeType(raw.mimeType).takeIf(String::isNotEmpty)
                }
            }
        }

        return ParsedVoiceIntent(
            viewSessionId = explicitSessionId,
            autoStartRecording = autoStart,
            openImportPicker = openImport,
            sharedMediaUri = sharedUri,
            sharedMimeType = sharedMime,
            matchedDeepLink = matchedDeepLink,
        )
    }

    /**
     * 解析 `${brand.deepLinkScheme}://recording*` 深链。
     *
     * 支持路径与查询参数：
     * - `infinityvoice://recording` / `infinityvoice://recording/open`
     * - `infinityvoice://recording/start` 或 `?autoStart=true`
     * - `infinityvoice://recording/import` 或 `?import=true`
     * - `infinityvoice://recording/session/<id>`、`infinityvoice://recording/<id>` 或 `?sessionId=<id>` / `?session=<id>`
     */
    public fun parseDeepLink(
        uriString: String?,
        brand: VoiceBrandConfig = defaultBrandConfig(),
    ): ParsedVoiceIntent? {
        val trimmed = uriString?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals(brand.deepLinkScheme, ignoreCase = true)) return null
        if (!parsed.host.equals(RECORDING_DEEP_LINK_HOST, ignoreCase = true)) return null

        val segments = parsed.rawPath
            .orEmpty()
            .split('/')
            .filter(String::isNotBlank)
            .map(::urlDecode)

        var sessionId: String? = null
        var autoStart = false
        var openImport = false

        when {
            segments.isEmpty() -> Unit
            segments.size == 1 -> {
                when (val first = segments[0].lowercase(Locale.ROOT)) {
                    "open" -> Unit
                    "start" -> autoStart = true
                    "import" -> openImport = true
                    else -> if (first !in RESERVED_PATH_ACTIONS) {
                        sessionId = sanitizeSessionId(segments[0])
                    }
                }
            }
            segments.size >= 2 && segments[0].equals("session", ignoreCase = true) -> {
                sessionId = sanitizeSessionId(segments[1])
            }
        }

        val queryParams = parseQueryParameters(parsed.rawQuery)
        val querySession = queryParams["viewSession"]
            ?: queryParams["sessionId"]
            ?: queryParams["session"]
        sanitizeSessionId(querySession)?.let { sessionId = it }

        if (isTruthyFlag(queryParams["autoStart"])) {
            autoStart = true
        }
        if (isTruthyFlag(queryParams["import"]) || isTruthyFlag(queryParams["openImport"])) {
            openImport = true
        }

        return ParsedVoiceIntent(
            viewSessionId = sessionId,
            autoStartRecording = autoStart,
            openImportPicker = openImport,
            matchedDeepLink = true,
        )
    }

    /**
     * 校验外部 `ACTION_SEND` 的 MIME 与可选文件名是否为允许导入的音视频类型。
     */
    public fun isSupportedShareMimeType(
        mimeType: String?,
        fileNameOrUri: String? = null,
    ): Boolean {
        val normalized = ExternalAudioImportFormats.normalizeMimeType(mimeType)
        if (normalized.startsWith("audio/") || normalized.startsWith("video/") || normalized == "application/mp4") {
            return true
        }
        if (normalized in GENERIC_MIME_TYPES && !fileNameOrUri.isNullOrBlank()) {
            val leaf = extractUriLeafName(fileNameOrUri)
            return ExternalAudioImportFormats.isSupportedFileName(leaf)
        }
        return false
    }

    /**
     * 为系统选择器或外部分享的 `Uri` 生成带受支持扩展名的安全缓存文件名与可读展示名。
     */
    public fun resolveImportStagingFileName(
        displayName: String?,
        mimeType: String?,
        fallbackUri: String? = null,
    ): Pair<String, String> {
        val rawCandidate = displayName?.trim()?.takeIf(String::isNotEmpty)
            ?: fallbackUri?.let(::extractUriLeafName)?.takeIf(String::isNotEmpty)
            ?: "shared_media"
        val cleanDisplay = sanitizeDisplayFileName(rawCandidate)
        val existingExt = ExternalAudioImportFormats.extractExtension(cleanDisplay)
        if (ExternalAudioImportFormats.isSupportedExtension(existingExt)) {
            return cleanDisplay to cleanDisplay
        }
        val mappedExt = ExternalAudioImportFormats.primaryExtensionForMimeType(mimeType)
        return if (mappedExt != null) {
            val stem = cleanDisplay.substringBeforeLast('.', cleanDisplay).ifBlank { "shared_media" }
            "$stem.$mappedExt" to cleanDisplay
        } else {
            cleanDisplay to cleanDisplay
        }
    }

    /**
     * 聚合单文件或多文件导出的系统分享 MIME 类型。
     */
    public fun resolveShareMimeType(mimeTypes: List<String>): String {
        val cleaned = mimeTypes.map { it.trim().ifEmpty { "*/*" } }.distinct()
        if (cleaned.isEmpty()) return "*/*"
        if (cleaned.size == 1) return cleaned.single()
        val primaryTypes = cleaned.map { it.substringBefore('/', "*") }.distinct()
        return if (primaryTypes.size == 1 && primaryTypes.single() != "*") {
            "${primaryTypes.single()}/*"
        } else {
            "*/*"
        }
    }

    internal fun isAllowedShareUriScheme(uriString: String): Boolean {
        val scheme = uriString.substringBefore("://", "").trim().lowercase(Locale.ROOT)
        return scheme in ALLOWED_SHARE_URI_SCHEMES
    }

    internal fun sanitizeSessionId(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (trimmed == "." || trimmed == ".." || "/" in trimmed || "\\" in trimmed || ".." in trimmed) {
            return null
        }
        if (trimmed.any { it.isISOControl() }) return null
        return trimmed
    }

    private fun extractUriLeafName(uriOrName: String): String {
        val withoutQuery = uriOrName.substringBefore('?').substringBefore('#')
        val leaf = withoutQuery.substringAfterLast('/').substringAfterLast('\\')
        return urlDecode(leaf).trim()
    }

    private fun sanitizeDisplayFileName(raw: String): String {
        val sanitized = raw
            .replace('/', '_')
            .replace('\\', '_')
            .filterNot { it.isISOControl() }
            .trim()
            .trimStart('.')
        return sanitized.ifBlank { "shared_media" }
    }

    private fun parseQueryParameters(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return buildMap {
            for (pair in rawQuery.split('&')) {
                if (pair.isBlank()) continue
                val eqIndex = pair.indexOf('=')
                val rawKey = if (eqIndex >= 0) pair.substring(0, eqIndex) else pair
                val rawValue = if (eqIndex >= 0) pair.substring(eqIndex + 1) else ""
                val key = urlDecode(rawKey).trim()
                if (key.isNotEmpty()) {
                    put(key, urlDecode(rawValue).trim())
                }
            }
        }
    }

    private fun isTruthyFlag(value: String?): Boolean =
        when (value?.trim()?.lowercase(Locale.ROOT)) {
            "true", "1", "yes" -> true
            else -> false
        }

    private fun urlDecode(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
}
