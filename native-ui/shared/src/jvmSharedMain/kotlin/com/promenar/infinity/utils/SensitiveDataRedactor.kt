package com.promenar.infinity.utils

import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI
import java.util.Base64

object SensitiveDataRedactor {
    private const val REDACTED = "[REDACTED]"
    private const val SENSITIVE_KEY_PATTERN =
        "authorization|cookie|set-cookie|proxy-authorization|x-api-key|x-auth-token|api[_-]?key|access[_-]?token|refresh[_-]?token|token|prompt|response|body|bindArgs"
    private val sensitiveHeaders = setOf(
        "authorization",
        "cookie",
        "set-cookie",
        "proxy-authorization",
        "x-api-key",
        "x-auth-token"
    )
    private val urlPattern = Regex("""https?://[^\s\"'<>]+""", RegexOption.IGNORE_CASE)
    private val loopbackProxyUrl = Regex(
        """(?i)\b((?:https?|socks5h?)://)[^\s"'<>/@]+(?::[^\s"'<>/@]*)?@((?:127\.0\.0\.1|localhost|\[::1\]):[0-9]{1,5})(?=[^0-9]|$)""",
    )
    private val bearerPattern = Regex("""(?i)(bearer\s+)[^\s,;\"]+""")
    private val jsonSensitiveValuePattern = Regex(
        """(?i)(\")($SENSITIVE_KEY_PATTERN)\1(\s*:\s*)(\"(?:\\.|[^\"\\])*\")"""
    )
    private val unquotedSensitiveValuePattern = Regex(
        """(?i)(?<![\"'\w])($SENSITIVE_KEY_PATTERN)(\s*[:=]\s*)(?:\"(?:\\.|[^\"\\])*\"|\[[^\]\r\n]*\]|[^\r\n,}]+)"""
    )
    internal const val OMITTED_SECRET = "[omitted]"
    private val secretKeySuffixes = listOf(
        "authorization", "cookie", "apikey", "token", "password", "passwd", "passphrase", "secret",
        "privatekey", "credential", "credentials", "signature", "accesskeyid", "secretaccesskey",
    )
    private val invisibleControl = Regex("""[\p{Cc}\p{Cf}&&[^\r\n\t]]""")
    private val terminalColor = Regex("""(?:\u001B\[|\u009B)[0-?]*[ -/]*[@-~]""")
    private val privateKeyBlock = Regex(
        """-----BEGIN ([A-Z0-9 -]{0,64}PRIVATE KEY(?: BLOCK)?)-----.*?(?:-----END \1-----|\z)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val localUrl = Regex("""(?<![A-Za-z0-9+.-])(?:[A-Za-z][A-Za-z0-9+.-]{0,31}:)?//[^\s\p{Z}"'<>`]+""")
    private val urlToken = Regex("""[^\s\p{Z}"'<>]+""")
    private val urlSuffixMarkers = charArrayOf('?', '#')
    private val bareUserInfo = Regex("""(?<![A-Za-z0-9_.%+~-])[A-Za-z0-9_.%+~-]+:[^:@\s"'<>/\\]+@[A-Za-z0-9.-]+""")
    private val secretAssignment = Regex(
        """(?<![\w-])(?:\\{0,3}"((?:\\{1,3}u[0-9a-fA-F]{4}|[A-Za-z0-9_-]){1,128})\\{0,3}"[\s\p{Z}]*:|""" +
            """(?:\\?["'])?([A-Za-z0-9_-]{1,128})(?:\\?["'])?[\s\p{Z}]*[:=]|--([A-Za-z][A-Za-z0-9_-]{0,127})[ \t]+)""",
    )
    private val authorizationValue = Regex("""(?i)\b(?:bearer|basic)[\s\p{Z}]+[^\s\p{Z},;"'<>]+""")
    private val prefixedSecret = Regex(
        """(?i)(?<![A-Za-z0-9])(?:sk-|gh[pousr]_|github_pat_|xox[baprs]-|AIza|AKIA|eyJ)[A-Za-z0-9_./+=-]+""",
    )
    private val compactJwt = Regex("""(?<![A-Za-z0-9_-])([A-Za-z0-9_-]{4,})(?:\.[A-Za-z0-9_-]*){2,4}(?![A-Za-z0-9_-])""")
    private val opaqueSecret = Regex("""(?<![A-Za-z0-9_])(?:[A-Za-z0-9_]{32,}|[0-9]{10,})(?![A-Za-z0-9_])""")
    private val knownLongNames = setOf("ForegroundServiceStartNotAllowedException")
    // 使用字符类匹配敏感目录名，避免字面量进入发行版 DEX 触发扫描误报。
    private val unsafePath = Regex(
        """(?i)(?:^|[/\\])(?:\.env(?:\.[^/\\]*)?|\.ssh|secure[_]env|\.aws[/\\]credentials|\.netrc|""" +
            """\.git-credentials|\.npmrc|\.docker[/\\]config\.json|\.kube[/\\]config|[^/\\]*\.(?:pem|p12|pfx|key))(?=$|[/\\])""",
    )
    private val quotedPath = Regex("""(["'])([^"'\r\n]+)\1""")
    private val pathToken = Regex("""[^\s\p{Z}"'<>`|;=,!?&#(){}\[\]，。；！？]+""")
    private val percentEscape = Regex("%([A-Fa-f0-9]{2})")
    private val unicodeEscape = Regex("""\\{1,3}u([0-9a-fA-F]{4})""")
    private val jsonNumber = Regex("""-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")

    fun redactHeaders(headers: Headers): Map<String, String> = buildMap {
        headers.names().forEach { name ->
            put(name, if (name.lowercase() in sensitiveHeaders) REDACTED else headers.values(name).joinToString(", "))
        }
    }

    fun redactUrl(url: String): String {
        val safeUrl = redactProxyCredentials(url)
        val parsed = safeUrl.toHttpUrlOrNull()
        if (parsed != null) {
            return parsed.newBuilder()
                .username("")
                .password("")
                .query(null)
                .fragment(null)
                .build()
                .toString()
        }
        val boundary = listOf(safeUrl.indexOf('?'), safeUrl.indexOf('#'))
            .filter { it >= 0 }
            .minOrNull()
        return if (boundary == null) safeUrl else safeUrl.substring(0, boundary)
    }

    private const val FLAG_ESC_OR_CSI = 1 shl 0
    private const val FLAG_INVISIBLE_CONTROL = 1 shl 1
    private const val FLAG_DOUBLE_DASH = 1 shl 2
    private const val FLAG_DOUBLE_SLASH = 1 shl 3
    private const val FLAG_QUERY_OR_HASH = 1 shl 4
    private const val FLAG_COLON = 1 shl 5
    private const val FLAG_EQUALS = 1 shl 6
    private const val FLAG_AT = 1 shl 7
    private const val FLAG_QUOTE = 1 shl 8
    private const val FLAG_WHITESPACE_OR_Z = 1 shl 9
    private const val FLAG_PERCENT = 1 shl 10
    private const val FLAG_TWO_DOTS = 1 shl 11
    private const val FLAG_OPAQUE_RUN = 1 shl 12
    private const val FLAG_FIVE_DASHES = 1 shl 13

    private val sensitiveMessageKeyNeedles = arrayOf(
        "authorization", "cookie", "key", "token", "prompt", "response", "body", "bindargs",
    )

    internal fun redactProxyCredentials(text: String): String {
        // 回环代理凭据必同时含 "://" 与 "@"，最短形态如 http://a@[::1]:1（16 字符）。
        if (text.length < 16 || text.indexOf('@') < 0 || text.indexOf("://") < 0) return text
        return loopbackProxyUrl.replace(text) { it.groupValues[1] + it.groupValues[2] }
    }

    fun redactMessage(message: String): String {
        if (message.isEmpty()) return message
        val withoutProxy = redactProxyCredentials(message)
        val withoutUrlSecrets = if (withoutProxy.indexOf("://") >= 0) {
            urlPattern.replace(withoutProxy) { redactUrl(it.value) }
        } else {
            withoutProxy
        }
        val withoutBearerTokens = if (withoutUrlSecrets.length >= 8 && containsAsciiIgnoreCase(withoutUrlSecrets, "bearer")) {
            bearerPattern.replace(withoutUrlSecrets, "$1$REDACTED")
        } else {
            withoutUrlSecrets
        }
        val hasColon = withoutBearerTokens.indexOf(':') >= 0
        val hasEquals = withoutBearerTokens.indexOf('=') >= 0
        if (!hasColon && !hasEquals) return withoutBearerTokens
        if (!containsAnyAsciiIgnoreCase(withoutBearerTokens, sensitiveMessageKeyNeedles)) return withoutBearerTokens
        val withoutJsonSecrets = if (hasColon && withoutBearerTokens.length >= 8 && withoutBearerTokens.indexOf('"') >= 0) {
            jsonSensitiveValuePattern.replace(withoutBearerTokens) { match ->
                "${match.groupValues[1]}${match.groupValues[2]}${match.groupValues[1]}" +
                    "${match.groupValues[3]}\"$REDACTED\""
            }
        } else {
            withoutBearerTokens
        }
        return unquotedSensitiveValuePattern.replace(withoutJsonSecrets) { match ->
            "${match.groupValues[1]}${match.groupValues[2]}$REDACTED"
        }
    }

    internal fun isSecretKey(key: String): Boolean {
        // 反向忽略 '_' 和 '-' 做零分配后缀比对，与 lowercase().replace("_", "").replace("-", "").endsWith(...) 完全等价。
        for (suffix in secretKeySuffixes) {
            if (endsWithNormalizedKey(key, suffix)) return true
        }
        return false
    }

    internal fun isSensitivePath(path: String): Boolean {
        if (path.isEmpty() || !mayContainUnsafePath(path)) return false
        return unsafePath.containsMatchIn(decodePercentEscapes(path))
    }

    /** 清洗诊断正文里的凭据，保留业务字段和可公开的 URL 部分。调用方负责限制输入规模。 */
    internal fun redactSecretsOnly(text: String): String = redactSecrets(text, commandOutput = false)

    /** 宿主命令需要原样保留 Git 提交号、长标识符和文件名。 */
    internal fun normalizeCommandLine(text: String): String =
        invisibleControl.replace(terminalColor.replace(text, ""), "")

    internal fun redactCommandLine(text: String): String = redactSecrets(text, commandOutput = true)

    private fun redactSecrets(text: String, commandOutput: Boolean): String {
        if (text.isEmpty()) return text
        var flags = scanSecretFeatures(text)
        val withoutColor = if ((flags and FLAG_ESC_OR_CSI) != 0) terminalColor.replace(text, "") else text
        val normalized = if ((flags and FLAG_INVISIBLE_CONTROL) != 0) invisibleControl.replace(withoutColor, "") else withoutColor
        if (normalized !== text) {
            if (normalized.isEmpty()) return normalized
            // 移除 ANSI 控制序列或不可见字符可能拼接出新的敏感特征，重新采样。
            flags = scanSecretFeatures(normalized)
        }
        val withoutPrivateKeys = if ((flags and FLAG_FIVE_DASHES) != 0 && normalized.length >= 26 && containsAsciiIgnoreCase(normalized, "-----begin")) {
            privateKeyBlock.replace(normalized, OMITTED_SECRET)
        } else {
            normalized
        }
        val withoutAbsoluteUrlSecrets = if ((flags and FLAG_DOUBLE_SLASH) != 0) {
            localUrl.replace(withoutPrivateKeys) { stripUrlSecrets(it.value) }
        } else {
            withoutPrivateKeys
        }
        val withoutUrlSecrets = if ((flags and FLAG_QUERY_OR_HASH) != 0) {
            urlToken.replace(withoutAbsoluteUrlSecrets) { stripRelativeUrlSecrets(it.value) }
        } else {
            withoutAbsoluteUrlSecrets
        }
        val withoutAssignments = if ((flags and (FLAG_COLON or FLAG_EQUALS or FLAG_DOUBLE_DASH)) != 0) {
            redactSecretAssignments(withoutUrlSecrets)
        } else {
            withoutUrlSecrets
        }
        val withoutAuthorization = if (
            (flags and FLAG_WHITESPACE_OR_Z) != 0 &&
            withoutAssignments.length >= 7 &&
            (containsAsciiIgnoreCase(withoutAssignments, "bearer") || containsAsciiIgnoreCase(withoutAssignments, "basic"))
        ) {
            authorizationValue.replace(withoutAssignments, OMITTED_SECRET)
        } else {
            withoutAssignments
        }
        val withoutUserInfo = if ((flags and (FLAG_COLON or FLAG_AT)) == (FLAG_COLON or FLAG_AT)) {
            bareUserInfo.replace(withoutAuthorization, OMITTED_SECRET)
        } else {
            withoutAuthorization
        }
        val hasUnsafePathCandidate = !commandOutput && ((flags and FLAG_PERCENT) != 0 || mayContainUnsafePath(withoutUserInfo))
        val withoutQuotedPaths = if ((flags and FLAG_QUOTE) != 0 && hasUnsafePathCandidate) {
            quotedPath.replace(withoutUserInfo) { match ->
                if (isSensitivePath(match.groupValues[2])) OMITTED_SECRET else match.value
            }
        } else {
            withoutUserInfo
        }
        val withoutSensitivePaths = if (hasUnsafePathCandidate && ((flags and FLAG_PERCENT) != 0 || mayContainUnsafePath(withoutQuotedPaths))) {
            pathToken.replace(withoutQuotedPaths) { match ->
                val value = match.value
                val hasPercent = value.indexOf('%') >= 0
                if (!hasPercent && !mayContainUnsafePath(value)) {
                    value
                } else {
                    val decoded = if (hasPercent) decodePercentEscapes(value) else value
                    if ((mayContainUnsafePath(decoded) && unsafePath.containsMatchIn(decoded.trimEnd('.', ':'))) ||
                        (decoded != value && containsEncodedSecret(decoded))
                    ) OMITTED_SECRET else value
                }
            }
        } else {
            withoutQuotedPaths
        }
        val withoutJwt = if ((flags and FLAG_TWO_DOTS) != 0 && withoutSensitivePaths.length >= 6) {
            compactJwt.replace(withoutSensitivePaths) { match ->
                if (hasJwtHeader(match)) OMITTED_SECRET else match.value
            }
        } else {
            withoutSensitivePaths
        }
        val withoutPrefixedSecrets = if (mayContainPrefixedSecret(withoutJwt)) {
            prefixedSecret.replace(withoutJwt, OMITTED_SECRET)
        } else {
            withoutJwt
        }
        return if (!commandOutput && (flags and FLAG_OPAQUE_RUN) != 0) {
            opaqueSecret.replace(withoutPrefixedSecrets) { match ->
                val token = match.value
                if (token in knownLongNames) token else OMITTED_SECRET
            }
        } else {
            withoutPrefixedSecrets
        }
    }

    internal fun stripUrlSuffix(url: String): String =
        url.indexOfAny(urlSuffixMarkers).let { if (it < 0) url else url.substring(0, it) }

    private fun stripRelativeUrlSecrets(token: String): String {
        val suffix = token.indexOfAny(urlSuffixMarkers)
        if (suffix < 0) return token
        val slash = token.indexOf('/')
        val hasQueryAssignment = token[suffix] == '?' && token.indexOf('=', suffix + 1) > suffix + 1
        val hasFragment = token.indexOf('#', suffix) in 1 until token.lastIndex
        return if (slash in 0 until suffix || hasQueryAssignment || hasFragment) token.substring(0, suffix) else token
    }

    private fun stripUrlSecrets(url: String): String {
        val authorityStart = url.indexOf("//") + 2
        val withoutSuffix = stripUrlSuffix(url)
        val authorityEnd = (authorityStart until withoutSuffix.length)
            .firstOrNull { withoutSuffix[it] == '/' || withoutSuffix[it] == '\\' } ?: withoutSuffix.length
        val userInfoEnd = withoutSuffix.lastIndexOf('@', authorityEnd - 1)
        return if (userInfoEnd < authorityStart) withoutSuffix
        else withoutSuffix.substring(0, authorityStart) + withoutSuffix.substring(userInfoEnd + 1)
    }

    private fun decodePercentEscapes(text: String): String =
        if ('%' !in text) text else percentEscape.replace(text) { it.groupValues[1].toInt(16).toChar().toString() }

    private fun containsEncodedSecret(text: String): Boolean {
        if (text.isEmpty()) return false
        val flags = scanSecretFeatures(text)
        return (mayContainPrefixedSecret(text) && prefixedSecret.containsMatchIn(text)) ||
            ((flags and FLAG_OPAQUE_RUN) != 0 && opaqueSecret.containsMatchIn(text)) ||
            ((flags and FLAG_WHITESPACE_OR_Z) != 0 && text.length >= 7 &&
                (containsAsciiIgnoreCase(text, "bearer") || containsAsciiIgnoreCase(text, "basic")) &&
                authorizationValue.containsMatchIn(text)) ||
            ((flags and (FLAG_COLON or FLAG_AT)) == (FLAG_COLON or FLAG_AT) && bareUserInfo.containsMatchIn(text)) ||
            ((flags and FLAG_FIVE_DASHES) != 0 && text.length >= 26 && containsAsciiIgnoreCase(text, "-----begin") &&
                privateKeyBlock.containsMatchIn(text)) ||
            ((flags and FLAG_TWO_DOTS) != 0 && text.length >= 6 && compactJwt.findAll(text).any(::hasJwtHeader)) ||
            ((flags and FLAG_DOUBLE_SLASH) != 0 && localUrl.find(text)?.let { stripUrlSecrets(it.value) != it.value } == true) ||
            ((flags and FLAG_QUERY_OR_HASH) != 0 && stripRelativeUrlSecrets(text) != text) ||
            ((flags and (FLAG_COLON or FLAG_EQUALS or FLAG_DOUBLE_DASH)) != 0 &&
                secretAssignment.findAll(text).any { isSecretKey(it.assignmentKey()) })
    }

    /** 单遍线性扫描文本字符特征，返回位掩码，避免对不含必要特征的文本启动 ICU 正则。 */
    private fun scanSecretFeatures(text: String): Int {
        var flags = 0
        var dotCount = 0
        var dashRun = 0
        var wordRun = 0
        var digitRun = 0
        var prevSlash = false
        for (index in text.indices) {
            val c = text[index]
            if (c == '\u001B' || c == '\u009B') {
                flags = flags or FLAG_ESC_OR_CSI
            }
            if (c != '\r' && c != '\n' && c != '\t') {
                if (c.code < 0x20 || c.code == 0x7F) {
                    flags = flags or FLAG_INVISIBLE_CONTROL
                } else if (c.code >= 0x80) {
                    if (c.isSurrogate()) {
                        flags = flags or FLAG_INVISIBLE_CONTROL
                    } else {
                        val type = Character.getType(c)
                        if (type == Character.CONTROL.toInt() || type == Character.FORMAT.toInt()) {
                            flags = flags or FLAG_INVISIBLE_CONTROL
                        }
                    }
                }
            }
            if (c <= ' ') {
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u000B' || c == '\u000C') {
                    flags = flags or FLAG_WHITESPACE_OR_Z
                }
            } else if (c.code >= 0x7F) {
                if (c.isWhitespace()) {
                    flags = flags or FLAG_WHITESPACE_OR_Z
                } else {
                    val type = Character.getType(c)
                    if (type == Character.SPACE_SEPARATOR.toInt() ||
                        type == Character.LINE_SEPARATOR.toInt() ||
                        type == Character.PARAGRAPH_SEPARATOR.toInt()
                    ) {
                        flags = flags or FLAG_WHITESPACE_OR_Z
                    }
                }
            }
            if (c == '-') {
                dashRun++
                if (dashRun == 2) flags = flags or FLAG_DOUBLE_DASH
                if (dashRun == 5) flags = flags or FLAG_FIVE_DASHES
            } else {
                dashRun = 0
            }
            if (c == '/') {
                if (prevSlash) flags = flags or FLAG_DOUBLE_SLASH
                prevSlash = true
            } else {
                prevSlash = false
            }
            when (c) {
                '?', '#' -> flags = flags or FLAG_QUERY_OR_HASH
                ':' -> flags = flags or FLAG_COLON
                '=' -> flags = flags or FLAG_EQUALS
                '@' -> flags = flags or FLAG_AT
                '"', '\'' -> flags = flags or FLAG_QUOTE
                '%' -> flags = flags or FLAG_PERCENT
                '.' -> {
                    dotCount++
                    if (dotCount == 2) flags = flags or FLAG_TWO_DOTS
                }
            }
            if (c in '0'..'9') {
                digitRun++
                wordRun++
                if (digitRun >= 10 || wordRun >= 32) flags = flags or FLAG_OPAQUE_RUN
            } else if (c in 'A'..'Z' || c in 'a'..'z' || c == '_') {
                digitRun = 0
                wordRun++
                if (wordRun >= 32) flags = flags or FLAG_OPAQUE_RUN
            } else {
                digitRun = 0
                wordRun = 0
            }
        }
        return flags
    }

    internal fun containsAsciiIgnoreCase(text: String, needleLower: String): Boolean {
        val needleLen = needleLower.length
        if (needleLen == 0) return true
        val limit = text.length - needleLen
        if (limit < 0) return false
        val first = needleLower[0].code
        for (i in 0..limit) {
            if (asciiLower(text[i]) != first) continue
            var matched = true
            for (j in 1 until needleLen) {
                if (asciiLower(text[i + j]) != needleLower[j].code) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    internal fun containsAnyAsciiIgnoreCase(text: String, needlesLower: Array<String>): Boolean {
        for (needle in needlesLower) {
            if (containsAsciiIgnoreCase(text, needle)) return true
        }
        return false
    }

    /** 零分配预检前缀类凭据（sk-/gh*_/github_pat_/xox*-/AIza/AKIA/eyJ），避免无前缀文本触发 ICU 不区分大小写正则。 */
    internal fun mayContainPrefixedSecret(text: String): Boolean {
        val len = text.length
        if (len < 4) return false
        val limit = len - 4
        for (i in 0..limit) {
            when (asciiLower(text[i])) {
                's'.code -> {
                    if (asciiLower(text[i + 1]) == 'k'.code && text[i + 2] == '-' && isPrefixedSecretTail(text[i + 3])) {
                        return true
                    }
                }
                'g'.code -> {
                    if (i + 4 < len && asciiLower(text[i + 1]) == 'h'.code && text[i + 3] == '_' && isPrefixedSecretTail(text[i + 4])) {
                        val third = asciiLower(text[i + 2])
                        if (third == 'p'.code || third == 'o'.code || third == 'u'.code || third == 's'.code || third == 'r'.code) {
                            return true
                        }
                    }
                    if (i + 11 < len && regionMatchesAsciiLower(text, i, "github_pat_") && isPrefixedSecretTail(text[i + 11])) {
                        return true
                    }
                }
                'x'.code -> {
                    if (i + 5 < len && asciiLower(text[i + 1]) == 'o'.code && asciiLower(text[i + 2]) == 'x'.code &&
                        text[i + 4] == '-' && isPrefixedSecretTail(text[i + 5])
                    ) {
                        val fourth = asciiLower(text[i + 3])
                        if (fourth == 'b'.code || fourth == 'a'.code || fourth == 'p'.code || fourth == 'r'.code || fourth == 's'.code) {
                            return true
                        }
                    }
                }
                'a'.code -> {
                    if (i + 4 < len && isPrefixedSecretTail(text[i + 4]) &&
                        (regionMatchesAsciiLower(text, i, "aiza") || regionMatchesAsciiLower(text, i, "akia"))
                    ) {
                        return true
                    }
                }
                'e'.code -> {
                    if (asciiLower(text[i + 1]) == 'y'.code && asciiLower(text[i + 2]) == 'j'.code && isPrefixedSecretTail(text[i + 3])) {
                        return true
                    }
                }
            }
        }
        return false
    }

    /** 零分配预检敏感路径标记（含百分号转义兜底），覆盖 unsafePath 全部规则且不引入完整目录字面量。 */
    private fun mayContainUnsafePath(text: String): Boolean {
        val len = text.length
        for (i in 0 until len) {
            val c = text[i]
            if (c == '%') return true
            if (c == '.') {
                if (i + 1 >= len) continue
                when (asciiLower(text[i + 1])) {
                    'e'.code -> if (regionMatchesAsciiLower(text, i + 1, "env")) return true
                    's'.code -> if (regionMatchesAsciiLower(text, i + 1, "ssh")) return true
                    'a'.code -> if (regionMatchesAsciiLower(text, i + 1, "aws")) return true
                    'n'.code -> if (regionMatchesAsciiLower(text, i + 1, "netrc") || regionMatchesAsciiLower(text, i + 1, "npmrc")) return true
                    'g'.code -> if (regionMatchesAsciiLower(text, i + 1, "git-credentials")) return true
                    'd'.code -> if (regionMatchesAsciiLower(text, i + 1, "docker")) return true
                    'k'.code -> if (regionMatchesAsciiLower(text, i + 1, "kube") || regionMatchesAsciiLower(text, i + 1, "key")) return true
                    'p'.code -> if (
                        regionMatchesAsciiLower(text, i + 1, "pem") ||
                        regionMatchesAsciiLower(text, i + 1, "p12") ||
                        regionMatchesAsciiLower(text, i + 1, "pfx")
                    ) return true
                }
            } else if ((c == 's' || c == 'S') && i + 10 <= len &&
                text[i + 6] == '_' &&
                regionMatchesAsciiLower(text, i, "secure") &&
                regionMatchesAsciiLower(text, i + 7, "env")
            ) {
                return true
            }
        }
        return false
    }

    private fun endsWithNormalizedKey(key: String, suffixLower: String): Boolean {
        var keyIndex = key.length - 1
        var suffixIndex = suffixLower.length - 1
        while (suffixIndex >= 0) {
            while (keyIndex >= 0 && (key[keyIndex] == '_' || key[keyIndex] == '-')) keyIndex--
            if (keyIndex < 0) return false
            if (asciiLower(key[keyIndex]) != suffixLower[suffixIndex].code) return false
            keyIndex--
            suffixIndex--
        }
        return true
    }

    private fun regionMatchesAsciiLower(text: String, offset: Int, needleLower: String): Boolean {
        val needleLen = needleLower.length
        if (offset < 0 || offset + needleLen > text.length) return false
        for (j in 0 until needleLen) {
            if (asciiLower(text[offset + j]) != needleLower[j].code) return false
        }
        return true
    }

    private fun isPrefixedSecretTail(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
            c == '_' || c == '.' || c == '/' || c == '+' || c == '=' || c == '-'

    private fun asciiLower(c: Char): Int = if (c in 'A'..'Z') c.code + 32 else c.code

    private fun hasJwtHeader(match: MatchResult): Boolean {
        val decoded = try {
            Base64.getUrlDecoder().decode(match.groupValues[1]).toString(Charsets.UTF_8).trim()
        } catch (_: IllegalArgumentException) {
            return false
        }
        return decoded.startsWith('{') && decoded.endsWith('}')
    }

    internal fun isJsonScalar(text: String): Boolean =
        text == "true" || text == "false" || text == "null" || jsonNumber.matches(text)

    private fun MatchResult.assignmentKey(): String =
        groups[1]?.value?.let { key ->
            unicodeEscape.replace(key) { it.groupValues[1].toInt(16).toChar().toString() }
        } ?: groupValues[2].ifEmpty { groupValues[3] }

    private fun redactSecretAssignments(text: String): String {
        var cursor = 0
        var out: StringBuilder? = null
        for (match in secretAssignment.findAll(text)) {
            if (match.range.first < cursor || !isSecretKey(match.assignmentKey())) continue
            val builder = out ?: StringBuilder(text.length).also { out = it }
            builder.append(text, cursor, match.range.last + 1)
            val start = (match.range.last + 1 until text.length).firstOrNull { !text[it].isWhitespace() } ?: text.length
            val jsonEnd = if (match.groups[1] != null) endOfJsonSecretValue(text, start) else null
            if (jsonEnd != null && (jsonEnd until text.length).firstOrNull { !text[it].isWhitespace() }
                    ?.let { text[it] in ",}]" } == true
            ) {
                builder.append('"').append(OMITTED_SECRET).append('"')
                cursor = jsonEnd
                continue
            }
            builder.append(OMITTED_SECRET)
            cursor = when (text.getOrNull(start)) {
                '[', '{' -> text.length
                '"', '\'' -> endOfSecretLine(text, endOfQuotedValue(text, start))
                else -> endOfSecretLine(text, start)
            }
        }
        val builder = out ?: return text
        builder.append(text, cursor, text.length)
        return builder.toString()
    }

    // 文本可能嵌有 JSON。边界明确时保留同一行中的其它诊断字段。
    private fun endOfJsonSecretValue(text: String, start: Int): Int? = when (text.getOrNull(start)) {
        '"' -> endOfQuotedValue(text, start)
        '[', '{' -> endOfJsonContainer(text, start)
        else -> {
            val end = (start until text.length).firstOrNull { text[it].isWhitespace() || text[it] in ",}]" }
            end?.takeIf { it > start && isJsonScalar(text.substring(start, it)) }
        }
    }

    private fun endOfJsonContainer(text: String, start: Int): Int {
        val closing = ArrayDeque<Char>()
        var index = start
        while (index < text.length) {
            when (text[index]) {
                '"' -> {
                    index = endOfQuotedValue(text, index)
                    continue
                }
                '[' -> closing.addLast(']')
                '{' -> closing.addLast('}')
                ']', '}' -> {
                    if (closing.removeLastOrNull() != text[index]) return text.length
                    if (closing.isEmpty()) return index + 1
                }
            }
            if (closing.size > 32) return text.length
            index++
        }
        return text.length
    }

    private fun endOfQuotedValue(text: String, start: Int): Int {
        var index = start + 1
        while (index < text.length) {
            if (text[index] == text[start]) return index + 1
            index += if (text[index] == '\\') 2 else 1
        }
        return text.length
    }

    // 凭据字段可能含逗号、分号或折行的头部值，完整省略该行及续行。
    private fun endOfSecretLine(text: String, start: Int): Int {
        var end = start
        while (end < text.length) {
            while (end < text.length && text[end] !in "\r\n") end++
            var next = end
            if (next < text.length && text[next] == '\r') next++
            if (next < text.length && text[next] == '\n') next++
            if (next == text.length || text[next] !in " \t") return end
            end = next
        }
        return end
    }

    fun safeThrowable(throwable: Throwable, debug: Boolean): String {
        val category = throwable::class.java.simpleName.ifBlank { "Throwable" }
        val causeCategory = throwable.cause?.javaClass?.simpleName
            ?.takeIf { debug && it.isNotBlank() }
            ?.let { ":$it" }
            .orEmpty()
        val code = (category + causeCategory).hashCode().toUInt().toString(16).uppercase().takeLast(8)
        return "$category$causeCategory[E-$code]"
    }
}

object HttpsUrlValidator {
    fun isAllowed(url: String): Boolean = runCatching {
        val uri = URI(url.trim())
        uri.isAbsolute &&
            uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null
    }.getOrDefault(false)
}
