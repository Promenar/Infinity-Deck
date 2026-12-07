package com.promenar.infinity.domain.files

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.util.Collections

enum class ResourceScheme(val authority: String) {
    KNOWLEDGE("knowledge"),
    SESSION("session"),
    PROJECT("project"),
    PHONE("phone"),
    LINUX("linux"),
    SKILLS("skills"),
    SFTP("sftp"),
}

enum class ResourceUriErrorCode { INVALID_ID, INVALID_PATH, INVALID_URI }

class ResourceUriException(val code: ResourceUriErrorCode, message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

@JvmInline
value class ResourceId(val value: String) {
    init {
        if (!FORMAT.matches(value)) throw ResourceUriException(ResourceUriErrorCode.INVALID_ID, "资源标识格式无效")
    }

    private companion object {
        val FORMAT = Regex("[a-z0-9][a-z0-9_-]{0,127}")
    }
}

data class ResourceIdentity(val scheme: ResourceScheme, val id: ResourceId)

class ResourceRelativePath private constructor(segments: List<String>) {
    val encodedSegments: List<String> = Collections.unmodifiableList(segments.map(::encodeResourceSegment))
    val displayPath: String = "/" + segments.joinToString("/")

    override fun equals(other: Any?): Boolean = other is ResourceRelativePath && displayPath == other.displayPath
    override fun hashCode(): Int = displayPath.hashCode()
    override fun toString(): String = displayPath

    companion object {
        val ROOT = ResourceRelativePath(emptyList())

        fun fromSegments(segments: List<String>): ResourceRelativePath =
            if (segments.isEmpty()) ROOT else ResourceRelativePath(segments.toList())

        fun fromDisplayPath(path: String): ResourceRelativePath =
            if (path.isEmpty() || path == "/") ROOT else fromSegments(path.removePrefix("/").split('/'))
    }
}

data class ResourceUri(val identity: ResourceIdentity, val path: ResourceRelativePath = ResourceRelativePath.ROOT)

interface ResourceUriCodec {
    fun format(uri: ResourceUri): String
    fun parse(wire: String): ResourceUri
}

object DefaultResourceUriCodec : ResourceUriCodec {
    private const val PREFIX = "infinity://"

    override fun format(uri: ResourceUri): String =
        "$PREFIX${uri.identity.scheme.authority}/${uri.identity.id.value}/" + uri.path.encodedSegments.joinToString("/")

    override fun parse(wire: String): ResourceUri {
        if (!wire.startsWith(PREFIX) || '?' in wire || '#' in wire) invalidUri()
        val parts = wire.removePrefix(PREFIX).split('/', limit = 3)
        if (parts.size != 3) invalidUri()
        val scheme = ResourceScheme.entries.firstOrNull { it.authority == parts[0] } ?: invalidUri()
        val uri = try {
            val id = ResourceId(parts[1])
            val path = if (parts[2].isEmpty()) ResourceRelativePath.ROOT
                else ResourceRelativePath.fromSegments(parts[2].split('/').map(::decodeResourceSegment))
            ResourceUri(ResourceIdentity(scheme, id), path)
        } catch (failure: ResourceUriException) {
            invalidUri(failure)
        } catch (failure: CharacterCodingException) {
            invalidUri(failure)
        }
        if (format(uri) != wire) invalidUri()
        return uri
    }

    private fun invalidUri(cause: Throwable? = null): Nothing =
        throw ResourceUriException(ResourceUriErrorCode.INVALID_URI, "资源 URI 格式无效或不是规范形式", cause)
}

enum class ResourceBackupDomain { CORE, KNOWLEDGE, SESSIONS, WORKSPACE_FILES, SECRETS }
enum class AiIndexPolicy { KNOWLEDGE_MANAGED, SESSION_SCOPED, NONE }
enum class ResourceLifetime { INDEPENDENT, SESSION_OWNED, ENVIRONMENT_OWNED }
enum class PosixMapping { HOST_AND_LINUX_BIND, LINUX_ENVIRONMENT, LEGACY_LOGICAL_ROUTE, LOGICAL_ONLY }

data class ResourceTraits(
    /** 此资源内容所属的备份层。外部管理的内容为空。 */
    val backupDomain: ResourceBackupDomain?,
    val aiIndexPolicy: AiIndexPolicy,
    val lifetime: ResourceLifetime,
    val posixMapping: PosixMapping,
)

private const val HEX = "0123456789ABCDEF"

private fun encodeResourceSegment(segment: String): String {
    if (segment.isEmpty() || segment == "." || segment == ".." || '/' in segment || '\u0000' in segment) invalidSegment()
    val bytes = try {
        Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(segment))
    } catch (failure: CharacterCodingException) {
        invalidSegment(failure)
    }
    return buildString {
        while (bytes.hasRemaining()) {
            val byte = bytes.get().toInt() and 0xff
            val char = byte.toChar()
            if (char.isUnreserved()) append(char) else append('%').append(HEX[byte ushr 4]).append(HEX[byte and 15])
        }
    }
}

private fun decodeResourceSegment(segment: String): String {
    val bytes = ByteArrayOutputStream()
    var index = 0
    while (index < segment.length) {
        val char = segment[index++]
        if (char.isUnreserved()) {
            bytes.write(char.code)
        } else {
            if (char != '%' || index + 1 >= segment.length) invalidSegment()
            val high = HEX.indexOf(segment[index++])
            val low = HEX.indexOf(segment[index++])
            if (high < 0 || low < 0) invalidSegment()
            bytes.write((high shl 4) or low)
        }
    }
    return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
}

private fun Char.isUnreserved(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this in "-._~"

private fun invalidSegment(cause: Throwable? = null): Nothing =
    throw ResourceUriException(ResourceUriErrorCode.INVALID_PATH, "资源路径包含无效片段", cause)

/** 访问权限隶属于会话槽位，统一资源身份可由多个槽位共同引用。 */
data class SessionResourceBinding(
    val slot: String,
    val identity: ResourceIdentity,
    val role: String,
    val readOnly: Boolean,
    val alias: String,
    val grantEpoch: Long,
)
