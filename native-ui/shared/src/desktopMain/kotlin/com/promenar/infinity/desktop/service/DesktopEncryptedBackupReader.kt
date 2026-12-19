package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.backup.*
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import kotlinx.coroutines.*
import kotlinx.serialization.decodeFromString
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.ZipInputStream

/** 使用共享 v3 密码算法；密钥条目只驻留内存，避免通用解包器把密钥 JSON 写入暂存盘。 */
internal object DesktopEncryptedBackupReader {
    suspend fun read(source: Path, password: CharArray, parent: Path): ValidatedBackup = withContext(Dispatchers.IO) {
        val directory = Files.createTempDirectory(parent, "desktop-restore-", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
        val blobs = linkedMapOf<String, BackupBlob>()
        val observed = linkedMapOf<String, Pair<Long, String>>()
        val secretValues = linkedMapOf<SecretId, ByteArray>()
        val sensitive = mutableListOf<ByteArray>()
        try {
            var manifest: BackupManifest? = null
            var manifestDigest: String? = null
            val input = PipedInputStream(64 * 1024)
            val output = PipedOutputStream(input)
            val kdf = coroutineScope {
                val decrypt = async(Dispatchers.IO) {
                    output.use { target -> Files.newInputStream(source).use { BackupCrypto().decryptStream(it, target, password) } }
                }
                try {
                    ZipInputStream(input).use { zip ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val entry = zip.nextEntry ?: break
                            val name = entry.name
                            require(!entry.isDirectory && name !in observed && manifest == null && observed.size < 100_000) { "归档路径重复或清单位置无效" }
                            require(name == "manifest.json" || name == "preferences.json" || name == "secrets.json" || name == "voiceprints.json" ||
                                Regex("database/[a-z_]+/[0-9]{6}\\.jsonl").matches(name) ||
                                Regex("files/[A-Za-z0-9._-]{1,128}").matches(name) ||
                                name.startsWith("portraits/") && !name.split('/').any { it in setOf("..", ".", "") } ||
                                Regex("avatars/[A-Za-z0-9._-]{1,128}").matches(name)) { "归档包含不支持或不安全的路径" }
                            val memory = if (name in setOf("manifest.json", "secrets.json")) ByteArrayOutputStream() else null
                            val file = if (memory == null) directory.resolve("entry-${observed.size}") else null
                            val sink = memory ?: Files.newOutputStream(checkNotNull(file))
                            val digest = MessageDigest.getInstance("SHA-256")
                            var size = 0L
                            sink.use { target ->
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    size += count; total += count
                                    require(size <= (if (memory != null) 16L * 1024 * 1024 else 2_000_000_000L) && total <= 16L * 1024 * 1024 * 1024) { "归档超过容量上限" }
                                    digest.update(buffer, 0, count); target.write(buffer, 0, count)
                                }
                            }
                            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                            if (name == "manifest.json") {
                                val bytes = checkNotNull(memory).toByteArray().also(sensitive::add)
                                manifest = desktopJson.decodeFromString<BackupManifest>(bytes.decodeToString())
                                manifestDigest = hash
                            } else {
                                observed[name] = size to hash
                                if (name == "secrets.json") {
                                    val bytes = checkNotNull(memory).toByteArray().also(sensitive::add)
                                    desktopJson.decodeFromString<List<SecretBackupEntry>>(bytes.decodeToString()).forEach { row ->
                                        val id = SecretId(row.id)
                                        require(id !in secretValues && id != SecretCatalog.automaticBackupPassword && id != SecretCatalog.builtInProxyBackupSnapshot && !id.value.startsWith("built_in_proxy_local_")) { "归档密钥目录无效" }
                                        secretValues[id] = Base64.getDecoder().decode(row.valueBase64)
                                    }
                                } else blobs[name] = BackupBlob.File(checkNotNull(file))
                            }
                            memory?.reset()
                            zip.closeEntry()
                        }
                        buffer.fill(0)
                    }
                    decrypt.await()
                } finally { input.close(); output.close(); decrypt.cancel() }
            }
            val metadata = requireNotNull(manifest) { "归档缺少清单" }
            require(metadata.formatVersion == 3 && metadata.databaseSchemaVersion == DATABASE_BACKUP_SCHEMA_VERSION && metadata.encrypted && metadata.kdf == kdf) { "归档版本或加密参数不兼容" }
            val layers = requireNotNull(metadata.layers)
            require(BackupLayer.CORE in layers && metadata.includesBuiltInProxy != true && metadata.containsSecrets == ("secrets.json" in observed) && metadata.containsSecrets == (BackupLayer.SECRETS in layers)) { "归档层清单不一致" }
            require(metadata.entries.map { it.path }.toSet() == observed.keys && metadata.entries.size == observed.size && "preferences.json" in blobs) { "归档条目与清单不一致" }
            metadata.entries.forEach { entry ->
                require(observed[entry.path] == (entry.sizeBytes to entry.sha256) && entry.layer in layers) { "归档完整性校验失败" }
                val expected = when {
                    entry.path == "secrets.json" -> BackupLayer.SECRETS
                    entry.path.startsWith(RecordingBackupFiles.PREFIX) -> BackupLayer.RECORDINGS
                    entry.path.startsWith("database/") -> BackupLayerPolicy.tableLayer(entry.path.split('/')[1], entry.layer)
                    entry.path.startsWith("files/") -> entry.layer?.takeIf { it in setOf(BackupLayer.KNOWLEDGE, BackupLayer.WORKSPACE_FILES) }
                    else -> BackupLayer.CORE
                }
                require(expected != null && expected == entry.layer) { "归档条目层归属无效" }
            }
            layers.forEach { (layer, stats) -> val entries = metadata.entries.filter { it.layer == layer }; require(stats == BackupLayerStats(entries.size, entries.sumOf { it.sizeBytes })) { "归档层统计无效" } }
            ValidatedBackup(metadata, secrets = secretValues, blobs = blobs, ownedDirectory = directory, manifestDigest = manifestDigest)
        } catch (failure: Throwable) {
            secretValues.values.forEach { it.fill(0) }
            BackupStreams.deleteTree(directory)
            throw failure
        } finally { sensitive.forEach { it.fill(0) } }
    }
}
