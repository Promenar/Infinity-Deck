package com.promenar.infinity.data.backup.voice

import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.BackupCrypto
import com.promenar.infinity.data.backup.BackupFailureDetail
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.BackupKdfMetadata
import com.promenar.infinity.data.backup.BackupPathGuards
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.backup.RecordingBackupFiles
import com.promenar.infinity.data.backup.WipeableByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermissions
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * 独立录音备份编解码器。
 *
 * - 导出 `.ivb`：未加密为普通 ZIP；设置口令时以 `NXBS` 分块信封（PBKDF2 60 万轮 + AES-256-GCM）包裹 ZIP。
 *   归档内容为 `recordings/<uuid>/…`、`hotwords.json`、`recording_defaults.json`、仅加密时写入的 `voiceprints.json`，
 *   以及最后写入的 `manifest.json`；
 * - 解码 `.ivb` 与单向导入 Infinity Deck `.iwb`：先在私有暂存目录完成解密、中央目录核验与逐项 SHA-256 校验，
 *   全部通过后才返回 [VoiceBackupContents]；口令错误、篡改、符号链接与路径穿越一律失败关闭；
 * - 恢复：先校验全部部件内容与目标路径，再以同目录临时文件原子替换。
 *
 * 所有方法均为阻塞 I/O，调用方负责切换到 IO 线程；线程中断会在复制循环中转为取消。
 */
public class VoiceBackupCodec(
    private val limits: VoiceBackupLimits = VoiceBackupLimits(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val crypto = BackupCrypto()
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    // ---------------------------------------------------------------- 导出

    /** 将 `.ivb` 写入 [output]；不关闭 [output]。 */
    public fun exportTo(
        source: VoiceBackupSource,
        output: OutputStream,
        options: VoiceBackupExportOptions = VoiceBackupExportOptions(),
    ): VoiceBackupExportResult = guarded(Stage.EXPORT) {
        val password = options.password
        if (password != null && password.isEmpty()) {
            throw VoiceBackupException(VoiceBackupError.PASSWORD_REQUIRED, "加密备份需要设置非空口令")
        }
        val recordings = RecordingBackupFiles.scanForExport(source.recordingsDir)
        val includeVoiceprints = password != null && source.voiceprints != null
        planExport(recordings, source, includeVoiceprints)
        var result: VoiceBackupExportResult? = null
        if (password != null) {
            crypto.encryptStreamBounded(output, password, limits.wireBytes) { sink, kdf ->
                result = writeArchive(sink, kdf, recordings, source, options, includeVoiceprints)
            }
        } else {
            result = writeArchive(output, null, recordings, source, options, includeVoiceprints)
        }
        result ?: throw VoiceBackupException(VoiceBackupError.IO_FAILURE, "备份写入未完成")
    }

    /** 先写入同目录临时文件并落盘，成功后原子替换 [target]；失败时保留原有文件。 */
    public fun exportToFile(
        source: VoiceBackupSource,
        target: Path,
        options: VoiceBackupExportOptions = VoiceBackupExportOptions(),
    ): VoiceBackupExportResult {
        val path = target.toAbsolutePath().normalize()
        return guarded(Stage.EXPORT_TARGET) {
            BackupPathGuards.rejectSymlinkAncestors(path)
            requireRegularOrAbsent(path)
            val directory = path.parent ?: throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "导出目标缺少父目录")
            val parent = BackupPathGuards.requireTrustedDirectory(directory)
            val temporary = parent.resolve(".${path.fileName}.${UUID.randomUUID()}.part")
            try {
                val result = Files.newOutputStream(temporary, CREATE_NEW, WRITE, NOFOLLOW_LINKS)
                    .buffered(BackupStreams.BUFFER_BYTES)
                    .use { output -> exportTo(source, output, options).also { output.flush() } }
                FileChannel.open(temporary, WRITE, NOFOLLOW_LINKS).use { it.force(true) }
                requireRegularOrAbsent(path)
                Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
                result
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    private fun requireRegularOrAbsent(path: Path) {
        if (Files.exists(path, NOFOLLOW_LINKS) && !Files.isRegularFile(path, NOFOLLOW_LINKS)) {
            throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, "导出目标不是普通文件")
        }
    }

    private fun planExport(
        recordings: List<RecordingBackupFiles.ExportEntry>,
        source: VoiceBackupSource,
        includeVoiceprints: Boolean,
    ) {
        val parts = listOfNotNull(source.hotwords, source.recordingDefaults, source.voiceprints.takeIf { includeVoiceprints })
        if (recordings.size + parts.size > limits.maxEntries) throw limit("录音文件数量超过备份上限")
        var total = 0L
        recordings.forEach { entry ->
            if (entry.sizeBytes > limits.maxEntryBytes) throw limit("单个录音文件超过备份上限")
            total += entry.sizeBytes
        }
        parts.forEach { blob ->
            val size = blob.size
            if (size < 0 || size > limits.maxSmallPartBytes) throw limit("热词、默认设置或声纹数据超过备份上限")
            total += size
        }
        if (total > limits.maxTotalBytes) throw limit("备份内容超过容量上限")
    }

    private fun writeArchive(
        target: OutputStream,
        kdf: BackupKdfMetadata?,
        recordings: List<RecordingBackupFiles.ExportEntry>,
        source: VoiceBackupSource,
        options: VoiceBackupExportOptions,
        includeVoiceprints: Boolean,
    ): VoiceBackupExportResult {
        val entries = ArrayList<VoiceBackupEntry>()
        val skipped = ArrayList<String>()
        val buffer = ByteArray(BackupStreams.BUFFER_BYTES)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            return ZipOutputStream(NonClosingOutputStream(target)).use { zip ->
                zip.setLevel(Deflater.BEST_SPEED)

                fun writeEntry(path: String, input: InputStream, size: Long, cap: Long) {
                    if (size < 0 || size > cap || size > limits.maxTotalBytes - total) throw limit("备份内容超过容量上限")
                    digest.reset()
                    zip.putNextEntry(ZipEntry(path).apply { time = FIXED_ZIP_TIME })
                    val copied = try {
                        BackupStreams.copy(input, zip, size, digest, buffer)
                    } catch (error: BackupValidationException) {
                        throw VoiceBackupException(VoiceBackupError.SOURCE_CHANGED, "备份期间源文件发生变化：$path", error)
                    }
                    if (copied != size) throw VoiceBackupException(VoiceBackupError.SOURCE_CHANGED, "备份期间源文件发生变化：$path")
                    zip.closeEntry()
                    total += size
                    entries += VoiceBackupEntry(path, size, BackupStreams.hex(digest.digest()))
                }

                recordings.forEach { recording ->
                    val path = recording.file.toPath()
                    // 扫描后被删除的录音文件记为跳过，其余文件照常导出。
                    val input = try {
                        BackupBlob.File(path).open()
                    } catch (_: BackupValidationException) {
                        skipped += recording.relativePath
                        return@forEach
                    } catch (_: NoSuchFileException) {
                        skipped += recording.relativePath
                        return@forEach
                    }
                    input.use {
                        writeEntry(VoiceBackupFormat.RECORDINGS_PREFIX + recording.relativePath, it, recording.sizeBytes, limits.maxEntryBytes)
                    }
                    val after = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                    if (!after.isRegularFile || after.size() != recording.sizeBytes) {
                        throw VoiceBackupException(VoiceBackupError.SOURCE_CHANGED, "备份期间录音文件发生变化：${recording.relativePath}")
                    }
                }
                source.hotwords?.let { blob ->
                    blob.open().use { writeEntry(VoiceBackupFormat.HOTWORDS, it, blob.size, limits.maxSmallPartBytes) }
                }
                source.recordingDefaults?.let { blob ->
                    blob.open().use { writeEntry(VoiceBackupFormat.RECORDING_DEFAULTS, it, blob.size, limits.maxSmallPartBytes) }
                }
                if (includeVoiceprints) {
                    source.voiceprints?.let { blob ->
                        blob.open().use { writeEntry(VoiceBackupFormat.VOICEPRINTS, it, blob.size, limits.maxSmallPartBytes) }
                    }
                }

                val manifest = VoiceBackupManifest(
                    formatVersion = VoiceBackupFormat.FORMAT_VERSION,
                    createdAt = clock(),
                    appVersion = options.appVersion,
                    recordingCount = sessionCount(entries.map { it.path }),
                    encrypted = kdf != null,
                    containsVoiceprints = entries.any { it.path == VoiceBackupFormat.VOICEPRINTS },
                    kdf = kdf,
                    entries = entries.toList(),
                )
                val bytes = json.encodeToString(VoiceBackupManifest.serializer(), manifest).encodeToByteArray()
                try {
                    if (bytes.size > limits.maxManifestBytes) throw limit("备份清单超过大小上限")
                    zip.putNextEntry(ZipEntry(VoiceBackupFormat.MANIFEST).apply { time = FIXED_ZIP_TIME })
                    zip.write(bytes)
                    zip.closeEntry()
                } finally {
                    bytes.fill(0)
                }
                VoiceBackupExportResult(
                    manifest = manifest,
                    totalBytes = total,
                    skippedRecordingFiles = skipped.toList(),
                    voiceprintsOmitted = source.voiceprints != null && !includeVoiceprints,
                )
            }
        } finally {
            buffer.fill(0)
        }
    }

    // ---------------------------------------------------------------- 解码与导入

    /** 解码 `.ivb` 文件；返回的内容须在使用后关闭。 */
    public fun decodeFile(archive: Path, password: CharArray?, workDirectory: Path): VoiceBackupContents =
        open(ArchiveKind.VOICE, password, workDirectory) { requireArchiveFile(archive) }

    /** 解码 `.ivb` 字节流（例如 Android SAF 输入）；先在私有暂存目录落盘再校验。 */
    public fun decodeStream(input: InputStream, password: CharArray?, workDirectory: Path): VoiceBackupContents =
        open(ArchiveKind.VOICE, password, workDirectory) { root -> copyToWire(input, root, ArchiveKind.VOICE) }

    /** 单向导入 Infinity Deck `.iwb` 中的录音与（仅加密包中的）声纹。 */
    public fun importDeckBackupFile(archive: Path, password: CharArray?, workDirectory: Path): VoiceBackupContents =
        open(ArchiveKind.DECK, password, workDirectory) { requireArchiveFile(archive) }

    public fun importDeckBackupStream(input: InputStream, password: CharArray?, workDirectory: Path): VoiceBackupContents =
        open(ArchiveKind.DECK, password, workDirectory) { root -> copyToWire(input, root, ArchiveKind.DECK) }

    private fun open(
        kind: ArchiveKind,
        password: CharArray?,
        workDirectory: Path,
        wireProvider: (Path) -> Path,
    ): VoiceBackupContents = guarded(Stage.DECODE) {
        val parent = BackupPathGuards.requireTrustedDirectory(workDirectory)
        val root = createPrivateDirectory(parent)
        try {
            val wire = wireProvider(root)
            val wireSize = Files.size(wire)
            if (wireSize > wireLimit(kind)) throw limit("备份文件超过容量上限")
            if (wireSize < 4) throw VoiceBackupException(VoiceBackupError.NOT_A_BACKUP, NOT_A_BACKUP_MESSAGE)
            val prefix = readPrefix(wire)
            val (zipPath, kdf) = when {
                crypto.isStreamEncrypted(prefix) -> decryptToFile(wire, root, password, wireLimit(kind))
                crypto.isEncrypted(prefix) -> throw when (kind) {
                    ArchiveKind.VOICE -> VoiceBackupException(VoiceBackupError.NOT_A_BACKUP, NOT_A_BACKUP_MESSAGE)
                    ArchiveKind.DECK -> VoiceBackupException(
                        VoiceBackupError.LEGACY_PACKAGE_UNSUPPORTED,
                        "该备份为旧版格式，不包含可导入的录音",
                    )
                }
                prefix.contentEquals(ZIP_MAGIC) -> wire to null
                else -> throw VoiceBackupException(VoiceBackupError.NOT_A_BACKUP, NOT_A_BACKUP_MESSAGE)
            }
            val names = VoiceZipGuard.inspect(zipPath, maxCentralEntries(kind))
            val contents = ZipFile(zipPath.toFile()).use { zip ->
                when (kind) {
                    ArchiveKind.VOICE -> readVoiceArchive(zip, names, kdf, root)
                    ArchiveKind.DECK -> readDeckArchive(zip, names, kdf, root)
                }
            }
            // 暂存目录只保留通过校验的条目，解密后的整包明文立即删除。
            if (zipPath != wire) Files.deleteIfExists(zipPath)
            if (wire.parent == root) Files.deleteIfExists(wire)
            contents
        } catch (error: Throwable) {
            runCatching { BackupStreams.deleteTree(root) }
            throw error
        }
    }

    private fun readVoiceArchive(zip: ZipFile, names: Set<String>, kdf: BackupKdfMetadata?, root: Path): VoiceBackupContents {
        val encrypted = kdf != null
        // 先按名称核验全部条目，未声明的危险路径也不会被忽略。
        names.forEach { name -> if (name != VoiceBackupFormat.MANIFEST) requireVoicePath(name) }
        if (VoiceBackupFormat.VOICEPRINTS in names && !encrypted) throw unencryptedVoiceprints()
        if (VoiceBackupFormat.MANIFEST !in names) throw invalid("备份缺少清单")
        val manifest = readManifest(zip, VoiceBackupManifest.serializer())
        if (manifest.format != VoiceBackupFormat.FORMAT_ID) throw VoiceBackupException(VoiceBackupError.NOT_A_BACKUP, NOT_A_BACKUP_MESSAGE)
        if (manifest.formatVersion != VoiceBackupFormat.FORMAT_VERSION) {
            throw VoiceBackupException(VoiceBackupError.UNSUPPORTED_VERSION, "备份由更新版本的应用创建，请升级后再恢复")
        }
        if ((manifest.containsVoiceprints || manifest.entries.any { it.path == VoiceBackupFormat.VOICEPRINTS }) && !encrypted) {
            throw unencryptedVoiceprints()
        }
        if (manifest.encrypted != encrypted || manifest.kdf != kdf) throw invalid("备份加密元数据与信封不一致")
        if (manifest.entries.size > limits.maxEntries) throw limit("备份条目数量超过上限")
        val seen = HashSet<String>()
        var total = 0L
        manifest.entries.forEach { entry ->
            requireVoicePath(entry.path)
            if (!seen.add(entry.path)) throw invalid("备份清单包含重复路径")
            val cap = if (entry.path.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX)) limits.maxEntryBytes else limits.maxSmallPartBytes
            if (entry.sizeBytes < 0 || entry.sizeBytes > cap || entry.sizeBytes > limits.maxTotalBytes - total) {
                throw limit("备份条目超过容量上限")
            }
            if (!SHA256_PATTERN.matches(entry.sha256)) throw invalid("备份清单摘要无效")
            total += entry.sizeBytes
        }
        if (seen + VoiceBackupFormat.MANIFEST != names) throw invalid("备份清单与归档条目不一致")
        if (manifest.containsVoiceprints != (VoiceBackupFormat.VOICEPRINTS in seen)) throw invalid("备份声纹标记与内容不一致")
        if (manifest.recordingCount != sessionCount(seen)) throw invalid("备份录音数量与内容不一致")
        BackupStreams.requireSpace(root, total + SPACE_MARGIN_BYTES)
        val blobs = extract(zip, manifest.entries, root)
        return VoiceBackupContents(
            origin = VoiceBackupOrigin.VOICE_IVB,
            encrypted = encrypted,
            createdAt = manifest.createdAt,
            appVersion = manifest.appVersion,
            recordings = recordingBlobs(blobs),
            hotwords = blobs[VoiceBackupFormat.HOTWORDS],
            recordingDefaults = blobs[VoiceBackupFormat.RECORDING_DEFAULTS],
            voiceprints = blobs[VoiceBackupFormat.VOICEPRINTS],
            ownedDirectory = root,
        )
    }

    private fun readDeckArchive(zip: ZipFile, names: Set<String>, kdf: BackupKdfMetadata?, root: Path): VoiceBackupContents {
        val encrypted = kdf != null
        if (VoiceBackupFormat.VOICEPRINTS in names && !encrypted) throw unencryptedVoiceprints()
        if (VoiceBackupFormat.MANIFEST !in names) throw invalid("备份缺少清单")
        val manifest = readManifest(zip, DeckManifestView.serializer())
        if (manifest.formatVersion != DECK_FORMAT_VERSION || manifest.layers == null) {
            throw VoiceBackupException(VoiceBackupError.LEGACY_PACKAGE_UNSUPPORTED, "该备份为旧版格式，不包含可导入的录音")
        }
        if (manifest.encrypted != encrypted || manifest.kdf != kdf) throw invalid("备份加密元数据与信封不一致")
        val seen = HashSet<String>()
        manifest.entries.forEach { entry ->
            if (entry.path == VoiceBackupFormat.MANIFEST || !seen.add(entry.path)) throw invalid("备份清单包含重复或保留路径")
        }
        if (seen + VoiceBackupFormat.MANIFEST != names) throw invalid("备份清单与归档条目不一致")
        val selected = ArrayList<VoiceBackupEntry>()
        var total = 0L
        manifest.entries.forEach { entry ->
            val cap = when {
                entry.path.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX) -> {
                    requireRecordingPath(entry.path)
                    if (entry.layer != DECK_RECORDINGS_LAYER) throw invalid("录音条目层归属无效")
                    limits.maxEntryBytes
                }
                entry.path == VoiceBackupFormat.VOICEPRINTS -> {
                    if (!encrypted) throw unencryptedVoiceprints()
                    limits.maxSmallPartBytes
                }
                else -> return@forEach
            }
            if (entry.sizeBytes < 0 || entry.sizeBytes > cap || entry.sizeBytes > limits.maxTotalBytes - total) {
                throw limit("备份条目超过容量上限")
            }
            if (!SHA256_PATTERN.matches(entry.sha256)) throw invalid("备份清单摘要无效")
            total += entry.sizeBytes
            selected += VoiceBackupEntry(entry.path, entry.sizeBytes, entry.sha256)
        }
        if (selected.size > limits.maxEntries) throw limit("备份条目数量超过上限")
        BackupStreams.requireSpace(root, total + SPACE_MARGIN_BYTES)
        val blobs = extract(zip, selected, root)
        return VoiceBackupContents(
            origin = VoiceBackupOrigin.DECK_IWB,
            encrypted = encrypted,
            createdAt = manifest.createdAt,
            appVersion = manifest.appVersion,
            recordings = recordingBlobs(blobs),
            hotwords = null,
            recordingDefaults = null,
            voiceprints = blobs[VoiceBackupFormat.VOICEPRINTS],
            ownedDirectory = root,
        )
    }

    private fun extract(zip: ZipFile, entries: List<VoiceBackupEntry>, root: Path): Map<String, BackupBlob> {
        val buffer = ByteArray(BackupStreams.BUFFER_BYTES)
        val digest = MessageDigest.getInstance("SHA-256")
        val result = LinkedHashMap<String, BackupBlob>()
        try {
            entries.forEachIndexed { index, entry ->
                val zipEntry = zip.getEntry(entry.path) ?: throw invalid("清单声明的条目缺失")
                if (zipEntry.isDirectory || zipEntry.name != entry.path || zipEntry.size != entry.sizeBytes) {
                    throw invalid("条目大小与清单不一致")
                }
                val target = root.resolve("entry-$index")
                digest.reset()
                val copied = Files.newOutputStream(target, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { output ->
                    zip.getInputStream(zipEntry).use { input -> BackupStreams.copy(input, output, entry.sizeBytes, digest, buffer) }
                }
                if (copied != entry.sizeBytes || BackupStreams.hex(digest.digest()) != entry.sha256) {
                    throw invalid("备份条目完整性校验失败")
                }
                result[entry.path] = BackupBlob.File(target)
            }
        } finally {
            buffer.fill(0)
        }
        return result
    }

    private fun <T> readManifest(zip: ZipFile, serializer: KSerializer<T>): T {
        val entry = zip.getEntry(VoiceBackupFormat.MANIFEST) ?: throw invalid("备份缺少清单")
        if (entry.isDirectory || entry.size !in 1..limits.maxManifestBytes) throw invalid("备份清单大小无效")
        val output = WipeableByteArrayOutputStream()
        try {
            zip.getInputStream(entry).use { BackupStreams.copy(it, output, limits.maxManifestBytes) }
            val bytes = output.toByteArray()
            val text = try {
                bytes.decodeToString(throwOnInvalidSequence = true)
            } finally {
                bytes.fill(0)
            }
            return json.decodeFromString(serializer, text)
        } finally {
            output.wipe()
        }
    }

    private fun decryptToFile(wire: Path, root: Path, password: CharArray?, limit: Long): Pair<Path, BackupKdfMetadata> {
        if (password == null || password.isEmpty()) {
            throw VoiceBackupException(VoiceBackupError.PASSWORD_REQUIRED, "该备份已加密，请输入备份口令")
        }
        BackupStreams.requireSpace(root, Files.size(wire))
        val plain = root.resolve("content.zip")
        val kdf = try {
            Files.newInputStream(wire, NOFOLLOW_LINKS).buffered(BackupStreams.BUFFER_BYTES).use { input ->
                Files.newOutputStream(plain, CREATE_NEW, WRITE, NOFOLLOW_LINKS).buffered(BackupStreams.BUFFER_BYTES).use { output ->
                    crypto.decryptStreamBounded(input, output, password, limit)
                }
            }
        } catch (error: GeneralSecurityException) {
            Files.deleteIfExists(plain)
            throw VoiceBackupException(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED, "备份口令错误或备份内容已被篡改", error)
        }
        return plain to kdf
    }

    // ---------------------------------------------------------------- 恢复

    /**
     * 恢复已校验的备份内容。先读取并校验全部小部件、核对全部目标路径，再写入录音与小部件；
     * 任一校验失败时不写入任何文件。
     */
    public fun restore(
        contents: VoiceBackupContents,
        target: VoiceRestoreTarget,
        validators: VoiceBackupValidators = VoiceBackupValidators(),
    ): VoiceRestoreResult = guarded(Stage.RESTORE) {
        if (contents.isClosed) throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "备份内容已释放，请重新打开备份")
        if (contents.voiceprints != null && !contents.encrypted) throw unencryptedVoiceprints()
        val parts = listOf(
            RestorePart(VoiceBackupFormat.HOTWORDS, contents.hotwords, target.hotwordsFile?.toPath(), validators.hotwords),
            RestorePart(VoiceBackupFormat.RECORDING_DEFAULTS, contents.recordingDefaults, target.recordingDefaultsFile?.toPath(), validators.recordingDefaults),
            RestorePart(VoiceBackupFormat.VOICEPRINTS, contents.voiceprints, target.voiceprintsFile?.toPath(), validators.voiceprints),
        ).filter { it.blob != null }
        val skipped = ArrayList<String>()
        val loaded = ArrayList<Pair<RestorePart, ByteArray>>()
        try {
            parts.forEach { part ->
                if (part.target == null) {
                    skipped += part.name
                    return@forEach
                }
                val bytes = readSmallPart(part.name, requireNotNull(part.blob))
                loaded += part to bytes
                validatePart(part, bytes)
            }
            loaded.forEach { (part, _) -> VoiceAtomicFiles.requireSafeTarget(requireNotNull(part.target)) }
            if (contents.recordings.isNotEmpty()) {
                val directory = target.recordingsDir
                if (directory == null) {
                    skipped += VoiceBackupFormat.RECORDINGS_PREFIX
                } else {
                    try {
                        RecordingBackupFiles.restore(directory, contents.recordings)
                    } catch (error: BackupValidationException) {
                        throw VoiceBackupException(VoiceBackupError.UNSAFE_TARGET, error.message ?: "录音恢复目标无效", error)
                    }
                }
            }
            loaded.forEach { (part, bytes) -> VoiceAtomicFiles.replace(requireNotNull(part.target), bytes) }
        } finally {
            loaded.forEach { it.second.fill(0) }
        }
        val restored = loaded.map { it.first.name }.toSet()
        val recordingsRestored = contents.recordings.isNotEmpty() && target.recordingsDir != null
        VoiceRestoreResult(
            recordingFiles = if (recordingsRestored) contents.recordings.size else 0,
            recordingSessions = if (recordingsRestored) contents.recordingSessionIds.size else 0,
            hotwordsRestored = VoiceBackupFormat.HOTWORDS in restored,
            recordingDefaultsRestored = VoiceBackupFormat.RECORDING_DEFAULTS in restored,
            voiceprintsRestored = VoiceBackupFormat.VOICEPRINTS in restored,
            skippedParts = skipped.toList(),
        )
    }

    private class RestorePart(
        val name: String,
        val blob: BackupBlob?,
        val target: Path?,
        val validator: (ByteArray) -> Unit,
    )

    private fun readSmallPart(name: String, blob: BackupBlob): ByteArray {
        val size = blob.size
        if (size !in 0..limits.maxSmallPartBytes) throw limit("$name 超过大小上限")
        val bytes = ByteArray(size.toInt())
        try {
            DataInputStream(blob.open()).use { input ->
                input.readFully(bytes)
                if (input.read() != -1) throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "$name 大小与暂存内容不一致")
            }
            return bytes
        } catch (error: Throwable) {
            bytes.fill(0)
            throw error
        }
    }

    private fun validatePart(part: RestorePart, bytes: ByteArray) {
        try {
            json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true))
            part.validator(bytes)
        } catch (error: CancellationException) {
            throw error
        } catch (error: VoiceBackupException) {
            throw error
        } catch (error: Exception) {
            throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "${part.name} 内容无效", error)
        }
    }

    // ---------------------------------------------------------------- 工具

    private enum class ArchiveKind { VOICE, DECK }

    private enum class Stage(val validationError: VoiceBackupError, val ioError: VoiceBackupError) {
        EXPORT(VoiceBackupError.SOURCE_CHANGED, VoiceBackupError.IO_FAILURE),
        EXPORT_TARGET(VoiceBackupError.UNSAFE_TARGET, VoiceBackupError.IO_FAILURE),
        DECODE(VoiceBackupError.INVALID_ARCHIVE, VoiceBackupError.INVALID_ARCHIVE),
        RESTORE(VoiceBackupError.UNSAFE_TARGET, VoiceBackupError.IO_FAILURE),
    }

    private inline fun <T> guarded(stage: Stage, block: () -> T): T = try {
        block()
    } catch (error: Throwable) {
        throw translate(error, stage)
    }

    private fun translate(error: Throwable, stage: Stage): Throwable = when (error) {
        is VoiceBackupException, is CancellationException, is Error -> error
        is BackupValidationException -> when {
            error.detail == BackupFailureDetail.INSUFFICIENT_STORAGE ->
                VoiceBackupException(VoiceBackupError.INSUFFICIENT_STORAGE, "可用存储空间不足", error)
            error.reason == BackupFailureReason.CAPACITY_EXCEEDED ->
                VoiceBackupException(VoiceBackupError.LIMIT_EXCEEDED, "备份内容超过容量上限", error)
            else -> VoiceBackupException(stage.validationError, error.message ?: "备份校验失败", error)
        }
        is ZipException -> VoiceBackupException(VoiceBackupError.INVALID_ARCHIVE, "备份归档已损坏", error)
        is SerializationException -> VoiceBackupException(VoiceBackupError.INVALID_ARCHIVE, "备份清单格式无效", error)
        is IOException -> VoiceBackupException(stage.ioError, error.message ?: "备份读写失败", error)
        is IllegalArgumentException -> VoiceBackupException(stage.validationError, error.message ?: "备份校验失败", error)
        else -> error
    }

    private fun wireLimit(kind: ArchiveKind): Long = when (kind) {
        ArchiveKind.VOICE -> limits.wireBytes
        ArchiveKind.DECK -> BackupStreams.MAX_WIRE_BYTES
    }

    private fun maxCentralEntries(kind: ArchiveKind): Int = when (kind) {
        ArchiveKind.VOICE -> limits.maxEntries
        ArchiveKind.DECK -> DECK_MAX_ENTRIES
    }

    private fun requireArchiveFile(archive: Path): Path {
        val path = archive.toAbsolutePath().normalize()
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw invalid("备份文件不存在或不是普通文件")
        return path
    }

    private fun copyToWire(input: InputStream, root: Path, kind: ArchiveKind): Path {
        val wire = root.resolve("input.bin")
        Files.newOutputStream(wire, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { output ->
            BackupStreams.copy(input, output, wireLimit(kind))
        }
        return wire
    }

    private fun readPrefix(path: Path): ByteArray = Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
        ByteArray(4).also { DataInputStream(input).readFully(it) }
    }

    private fun createPrivateDirectory(parent: Path): Path {
        val directory = Files.createTempDirectory(parent, "voice-backup-")
        runCatching { Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------")) }
        return directory
    }

    private fun requireVoicePath(path: String) {
        when {
            path == VoiceBackupFormat.HOTWORDS || path == VoiceBackupFormat.RECORDING_DEFAULTS ||
                path == VoiceBackupFormat.VOICEPRINTS -> Unit
            path.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX) -> requireRecordingPath(path)
            else -> throw VoiceBackupException(VoiceBackupError.UNSAFE_ENTRY, "备份包含不受支持或不安全的路径")
        }
    }

    private fun requireRecordingPath(path: String) {
        try {
            RecordingBackupFiles.requireRelativePath(path.removePrefix(VoiceBackupFormat.RECORDINGS_PREFIX))
        } catch (error: BackupValidationException) {
            throw VoiceBackupException(VoiceBackupError.UNSAFE_ENTRY, "备份包含不安全的录音路径", error)
        }
    }

    private fun recordingBlobs(blobs: Map<String, BackupBlob>): Map<String, BackupBlob> =
        blobs.filterKeys { it.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX) }
            .mapKeys { it.key.removePrefix(VoiceBackupFormat.RECORDINGS_PREFIX) }

    private fun sessionCount(paths: Collection<String>): Int =
        paths.filter { it.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX) }
            .mapTo(HashSet()) { it.removePrefix(VoiceBackupFormat.RECORDINGS_PREFIX).substringBefore('/') }
            .size

    private class NonClosingOutputStream(private val target: OutputStream) : OutputStream() {
        override fun write(b: Int) = target.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = target.write(b, off, len)
        override fun flush() = target.flush()
        override fun close() = target.flush()
    }

    private companion object {
        const val FIXED_ZIP_TIME = 0L
        const val DECK_FORMAT_VERSION = 3
        const val DECK_RECORDINGS_LAYER = "RECORDINGS"
        const val DECK_MAX_ENTRIES = 10_000
        const val SPACE_MARGIN_BYTES = 1024L * 1024
        const val NOT_A_BACKUP_MESSAGE = "该文件不是有效的录音备份"
        val ZIP_MAGIC = byteArrayOf(0x50, 0x4b, 0x03, 0x04)
        val SHA256_PATTERN = Regex("[0-9a-f]{64}")

        fun invalid(message: String) = VoiceBackupException(VoiceBackupError.INVALID_ARCHIVE, message)

        fun limit(message: String) = VoiceBackupException(VoiceBackupError.LIMIT_EXCEEDED, message)

        fun unencryptedVoiceprints() = VoiceBackupException(
            VoiceBackupError.UNENCRYPTED_VOICEPRINTS,
            "未加密的备份不得包含声纹数据，已拒绝该备份",
        )
    }
}
