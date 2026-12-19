package com.promenar.infinity.data.model.catalog

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

const val MAX_CATALOG_BYTES = 16 * 1024 * 1024
const val MAX_MANIFEST_BYTES = 64 * 1024

@Serializable
data class CatalogEnvelope(val keyId: String, val payload: String, val signature: String)

@Serializable
data class CatalogManifest(
    val schemaVersion: Int,
    val catalogVersion: Long,
    val generatedAt: String,
    val catalogFile: String,
    val catalogBytes: Int,
    val catalogSha256: String,
    val recordCount: Int,
)

data class VerifiedCatalog(
    val manifest: CatalogManifest,
    val envelopeBytes: ByteArray,
    val catalogBytes: ByteArray,
    val localRecommendations: List<LocalModelRecommendation> = emptyList(),
    val parsedPayload: Any? = null,
)

/**
 * 签名模型目录信封（ECDSA P-256 + SHA-256）与内容摘要校验器。
 *
 * 本模块内原生完成信封验签、摘要长度核对、schema v3 顶层与记录计数校验以及 [LocalModelRecommendation] 提取，
 * 不依赖主应用云端模型元数据类；主应用可通过 [registerDefaultPayloadParser] 或构造参数注入完整云端目录解析器。
 */
class CatalogEnvelopeVerifier(
    publicKeys: Map<String, ByteArray>,
    private val payloadParser: ((String) -> Any)? = null,
) {
    private val keys = publicKeys.mapValues { (_, der) ->
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der.copyOf()))
    }
    private val strictEnvelopeJson = Json { ignoreUnknownKeys = false }
    private val catalogJson = Json { ignoreUnknownKeys = true }

    fun readManifest(bytes: ByteArray): CatalogManifest {
        require(bytes.size in 1..MAX_MANIFEST_BYTES) { "目录信封大小异常" }
        val envelope = strictEnvelopeJson.decodeFromString<CatalogEnvelope>(
            bytes.decodeToString(throwOnInvalidSequence = true),
        )
        val key = requireNotNull(keys[envelope.keyId]) { "目录签名公钥未知" }
        val payload = Base64.getDecoder().decode(envelope.payload)
        val signature = Base64.getDecoder().decode(envelope.signature)
        require(payload.size in 1..MAX_MANIFEST_BYTES && signature.size in 8..80) { "目录签名格式异常" }
        require(
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(key)
                update(payload)
                verify(signature)
            },
        ) { "目录签名无效" }
        return strictEnvelopeJson.decodeFromString<CatalogManifest>(
            payload.decodeToString(throwOnInvalidSequence = true),
        ).also {
            require(it.schemaVersion == 1 && it.catalogVersion > 0) { "目录协议版本无效" }
            require(it.catalogBytes in 1..MAX_CATALOG_BYTES && it.recordCount in 1..MAX_PUBLISHED_RECORDS) { "目录规模异常" }
            require(it.catalogSha256.matches(HEX_SHA256_PATTERN)) { "目录摘要无效" }
            require(it.catalogFile == "catalog-${it.catalogSha256}.json") { "目录文件名无效" }
            Instant.parse(it.generatedAt)
        }
    }

    fun verify(envelopeBytes: ByteArray, catalogBytes: ByteArray): VerifiedCatalog {
        val manifest = readManifest(envelopeBytes)
        require(catalogBytes.size == manifest.catalogBytes) { "目录长度不符" }
        require(catalogSha256(catalogBytes) == manifest.catalogSha256) { "目录摘要不符" }
        val source = catalogBytes.decodeToString(throwOnInvalidSequence = true)
        val localRecommendations = validateAndExtractLocalRecommendations(source, manifest.recordCount)
        val parsed = (payloadParser ?: defaultPayloadParser)?.invoke(source)
        return VerifiedCatalog(
            manifest = manifest,
            envelopeBytes = envelopeBytes.copyOf(),
            catalogBytes = catalogBytes.copyOf(),
            localRecommendations = localRecommendations,
            parsedPayload = parsed,
        )
    }

    private fun validateAndExtractLocalRecommendations(
        source: String,
        expectedRecordCount: Int,
    ): List<LocalModelRecommendation> {
        require(source.encodeToByteArray().size <= MAX_CATALOG_BYTES) { "模型目录超过大小上限" }
        val root = catalogJson.parseToJsonElement(source) as? JsonObject
            ?: throw IllegalArgumentException("模型目录顶层必须是对象")
        require(root.requiredInt("schemaVersion") == PUBLISHED_SCHEMA_VERSION) { "模型目录 schemaVersion 不受支持" }
        root.requiredString("generatedAt")
        validateSources(root.requiredArray("sources"))
        val recordsJson = root.requiredArray("records")
        require(recordsJson.isNotEmpty()) { "模型目录不得为空" }
        require(recordsJson.size <= MAX_PUBLISHED_RECORDS) { "模型目录记录数超过上限" }
        recordsJson.forEachIndexed { index, element ->
            val record = element as? JsonObject
                ?: throw IllegalArgumentException("records[$index] 必须是对象")
            record.requiredNonBlankString("canonicalModelId")
            record.requiredNonBlankString("displayName")
        }
        require(recordsJson.size == expectedRecordCount) { "目录记录数量不符" }
        return LocalModelRecommendation.fromPublished(root)
    }

    private fun validateSources(sources: JsonArray) {
        val ids = mutableSetOf<String>()
        sources.forEachIndexed { index, element ->
            val source = element as? JsonObject
                ?: throw IllegalArgumentException("sources[$index] 必须是对象")
            val id = source.requiredNonBlankString("id")
            require(ids.add(id)) { "sources 存在重复 id: $id" }
            source.requiredNonBlankString("url")
            source.requiredNonBlankString("fetchedAt")
            require(HEX_SHA256_PATTERN.matches(source.requiredString("sha256"))) { "sources[$index].sha256 非法" }
            source.requiredNonBlankString("license")
        }
    }

    private fun JsonObject.requiredArray(name: String): JsonArray = this[name] as? JsonArray
        ?: throw IllegalArgumentException("$name 必须是数组")

    private fun JsonObject.requiredInt(name: String): Int =
        (this[name] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            ?: throw IllegalArgumentException("$name 必须是整数")

    private fun JsonObject.requiredString(name: String): String =
        (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            ?: throw IllegalArgumentException("$name 必须是字符串")

    private fun JsonObject.requiredNonBlankString(name: String): String =
        requiredString(name).also { require(it.isNotBlank()) { "$name 不得为空" } }

    companion object {
        private const val PUBLISHED_SCHEMA_VERSION = 3
        private const val MAX_PUBLISHED_RECORDS = 30_000
        private val HEX_SHA256_PATTERN = Regex("[a-f0-9]{64}")

        @Volatile
        private var defaultPayloadParser: ((String) -> Any)? = null

        /** 供主应用在启动时注册完整云端目录负载解析器。 */
        fun registerDefaultPayloadParser(parser: ((String) -> Any)?) {
            defaultPayloadParser = parser
        }

        fun resetDefaultPayloadParser() {
            defaultPayloadParser = null
        }
    }
}

fun catalogSha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

fun catalogPublicKeys(): Map<String, ByteArray> {
    val publicKey = Base64.getDecoder().decode(
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEzD29At+nig0aL8gom0jbIrgwWlwqm7cbrkkA47AJ8xqtFeq0ccrmYsJxI7Vu12ysijxzM5jFWRnt1LO05662Bg==",
    )
    return mapOf(
        "infinity-catalog-p256-20260922" to publicKey,
        // 旧 keyId 是项目改名前已发布目录的兼容别名。
        "nexara-catalog-p256-20260922" to publicKey,
    )
}

fun readCatalogLimited(input: InputStream, limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(result.size() + count <= limit) { "目录缓存过大" }
        result.write(buffer, 0, count)
    }
    return result.toByteArray()
}
