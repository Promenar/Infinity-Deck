package com.promenar.infinity.voice.backup

import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.RecordingBackupFiles
import com.promenar.infinity.data.backup.voice.VoiceBackupCodec
import com.promenar.infinity.data.backup.voice.VoiceBackupContents
import com.promenar.infinity.data.backup.voice.VoiceBackupError
import com.promenar.infinity.data.backup.voice.VoiceBackupException
import com.promenar.infinity.data.backup.voice.VoiceBackupExportOptions
import com.promenar.infinity.data.backup.voice.VoiceBackupExportResult
import com.promenar.infinity.data.backup.voice.VoiceBackupLimits
import com.promenar.infinity.data.backup.voice.VoiceBackupOrigin
import com.promenar.infinity.data.backup.voice.VoiceBackupSource
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordPolicy
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingRefineMode
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.decodeRecordingSession
import com.promenar.infinity.recording.validSessionId
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.VoiceOnboardingState
import com.promenar.infinity.voice.brand.VoiceOnboardingStore
import com.promenar.infinity.voice.llm.VoiceByokConfig
import com.promenar.infinity.voice.llm.VoiceByokStore
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 序列化至 `.ivb` `recording_defaults.json` 的非敏感默认设置载荷。
 *
 * **安全红线**：本结构在类型层面绝不包含任何 API Key、令牌或同步私钥；
 * [byokConfig] 仅包含厂商预设、协议、端点 URL、模型标识与槽位名。
 */
@Serializable
public data class VoiceBackupDefaultsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val mode: String = RecordingMode.Auto.name,
    val fallback: Boolean = true,
    val distinguishSpeakers: Boolean = false,
    val summaryLanguage: String = RecordingLanguage.Chinese.name,
    val liveOrganization: Boolean = true,
    val refineMode: String = RecordingRefineMode.AUTO.name,
    val archivePolicy: String = RecordingArchivePolicy.KEEP_PCM.name,
    val recordingSyncMode: String = RecordingSyncMode.TEXT_AND_M4A.name,
    val preferredLocalModelFileName: String? = null,
    val localSummaryEnabled: Boolean = true,
    val byokConfig: VoiceByokConfig? = null,
    val onboardingState: VoiceOnboardingState? = null,
) {
    public companion object {
        public const val CURRENT_SCHEMA_VERSION: Int = 1
    }
}

/** 备份或迁移包的只读校验与合并预览摘要。 */
public data class VoiceBackupPreview(
    val origin: VoiceBackupOrigin,
    val encrypted: Boolean,
    val createdAt: Long,
    val appVersion: String,
    val totalRecordingSessionsInArchive: Int,
    val newSessionIds: Set<String>,
    val updatableSessionIds: Set<String>,
    val skippedNewerOrCapturingLocalSessionIds: Set<String>,
    val containsHotwords: Boolean,
    val containsDefaults: Boolean,
    val containsVoiceprints: Boolean,
    val hotwordCount: Int = 0,
    val voiceprintPersonCount: Int = 0,
)

/** `.ivb` 恢复或 `.iwb` 单向导入安全合并后的执行回执。 */
public data class VoiceBackupMergeReport(
    val origin: VoiceBackupOrigin,
    val encrypted: Boolean,
    val importedNewSessions: Int,
    val updatedExistingSessions: Int,
    val preservedNewerOrActiveLocalSessions: Int,
    val preservedUnrelatedLocalSessions: Int,
    val mergedHotwordCount: Int,
    val mergedVoiceprintPersonCount: Int,
    val defaultsApplied: Boolean,
)

/**
 * Infinity Voice 独立备份与跨应用迁移管理器：
 * - 封装 `:core-backup-crypto` 的 [VoiceBackupCodec]；
 * - 导出/预览/恢复 `.ivb`（`voiceprints.json` 严格仅随加密备份导出与恢复；绝不导出任何明文 API Key）；
 * - 恢复时按会话修订与完成时间戳与本机录音安全合并，绝不误删未冲突的新录音，也不覆盖版本更新的本机修订；
 * - 支持单向导入 Infinity Deck `.iwb` 备份（仅提取其中的录音会话、音频、热词与加密声纹合入本机，忽略聊天/知识库/剧场数据）。
 */
public class VoiceBackupManager(
    private val recordingsDir: File,
    private val recordingStore: RecordingStore,
    private val hotwordStore: RecordingHotwordStore,
    private val voiceStore: RecordingVoiceStore,
    private val byokStore: VoiceByokStore,
    private val onboardingStore: VoiceOnboardingStore,
    private val workParentDir: File,
    private val localModelSelector: VoiceLocalModelSelector? = null,
    private val brand: VoiceBrandConfig = VoiceBrandConfig.Default,
    limits: VoiceBackupLimits = VoiceBackupLimits(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val onAfterRestoreOrImport: (suspend (VoiceBackupMergeReport) -> Unit)? = null,
) {
    private val codec = VoiceBackupCodec(limits = limits, clock = clock)
    private val mutex = Mutex()

    /** 导出 `.ivb` 备份至目标文件（[password] 非空时启用 PBKDF2 + AES-256-GCM 分块加密并包含声纹库）。 */
    public suspend fun exportIvbToFile(
        targetFile: File,
        password: CharArray? = null,
        appVersion: String = brand.versionName,
    ): VoiceBackupExportResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            targetFile.parentFile?.mkdirs()
            withExportSource { source ->
                codec.exportToFile(
                    source = source,
                    target = targetFile.toPath(),
                    options = VoiceBackupExportOptions(password = password, appVersion = appVersion),
                )
            }
        }
    }

    /** 导出 `.ivb` 备份至输出流（调用方负责关闭 [output]）。 */
    public suspend fun exportIvbToStream(
        output: OutputStream,
        password: CharArray? = null,
        appVersion: String = brand.versionName,
    ): VoiceBackupExportResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            withExportSource { source ->
                codec.exportTo(
                    source = source,
                    output = output,
                    options = VoiceBackupExportOptions(password = password, appVersion = appVersion),
                )
            }
        }
    }

    /** 校验并预览 `.ivb` 备份文件，不修改本机任何业务状态。 */
    public suspend fun previewIvbFile(
        archiveFile: File,
        password: CharArray? = null,
    ): VoiceBackupPreview = mutex.withLock {
        withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.decodeFile(archiveFile.toPath(), password, workDir).use { contents ->
                inspectContentsForPreview(contents)
            }
        }
    }

    /** 校验并预览 `.ivb` 输入流，不修改本机任何业务状态。 */
    public suspend fun previewIvbStream(
        input: InputStream,
        password: CharArray? = null,
    ): VoiceBackupPreview = mutex.withLock {
        withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.decodeStream(input, password, workDir).use { contents ->
                inspectContentsForPreview(contents)
            }
        }
    }

    /** 校验并预览 Infinity Deck `.iwb` 备份文件中可单向导入的录音与声纹内容。 */
    public suspend fun previewDeckIwbFile(
        archiveFile: File,
        password: CharArray? = null,
    ): VoiceBackupPreview = mutex.withLock {
        withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.importDeckBackupFile(archiveFile.toPath(), password, workDir).use { contents ->
                inspectContentsForPreview(contents)
            }
        }
    }

    /** 校验并恢复 `.ivb` 备份文件（与本机最新录音按修订与完成时间戳安全合并，不误删未冲突本机录音）。 */
    public suspend fun restoreIvbFile(
        archiveFile: File,
        password: CharArray? = null,
    ): VoiceBackupMergeReport = mutex.withLock {
        val report = withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.decodeFile(archiveFile.toPath(), password, workDir).use { contents ->
                applyVerifiedContents(contents = contents, applyDefaults = true, harvestSessionHotwords = false)
            }
        }
        onAfterRestoreOrImport?.invoke(report)
        report
    }

    /** 校验并恢复 `.ivb` 备份输入流。 */
    public suspend fun restoreIvbStream(
        input: InputStream,
        password: CharArray? = null,
    ): VoiceBackupMergeReport = mutex.withLock {
        val report = withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.decodeStream(input, password, workDir).use { contents ->
                applyVerifiedContents(contents = contents, applyDefaults = true, harvestSessionHotwords = false)
            }
        }
        onAfterRestoreOrImport?.invoke(report)
        report
    }

    /**
     * 单向导入 Infinity Deck `.iwb` 备份文件：
     * 仅提取录音会话、音频文件、会话关联热词与加密声纹并安全合入本机，忽略 Deck 聊天、知识库与剧场数据，
     * 不覆盖 Infinity Voice 本机云端 BYOK 配置与引导状态。
     */
    public suspend fun importDeckIwbFile(
        archiveFile: File,
        password: CharArray? = null,
        harvestSessionHotwords: Boolean = true,
    ): VoiceBackupMergeReport = mutex.withLock {
        val report = withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.importDeckBackupFile(archiveFile.toPath(), password, workDir).use { contents ->
                applyVerifiedContents(
                    contents = contents,
                    applyDefaults = false,
                    harvestSessionHotwords = harvestSessionHotwords,
                )
            }
        }
        onAfterRestoreOrImport?.invoke(report)
        report
    }

    /** 单向导入 Infinity Deck `.iwb` 备份输入流。 */
    public suspend fun importDeckIwbStream(
        input: InputStream,
        password: CharArray? = null,
        harvestSessionHotwords: Boolean = true,
    ): VoiceBackupMergeReport = mutex.withLock {
        val report = withContext(Dispatchers.IO) {
            val workDir = ensureWorkDir()
            codec.importDeckBackupStream(input, password, workDir).use { contents ->
                applyVerifiedContents(
                    contents = contents,
                    applyDefaults = false,
                    harvestSessionHotwords = harvestSessionHotwords,
                )
            }
        }
        onAfterRestoreOrImport?.invoke(report)
        report
    }

    private inline fun <T> withExportSource(block: (VoiceBackupSource) -> T): T {
        recordingsDir.mkdirs()
        val hotwords = hotwordStore.read()
        val hotwordsBlob = BackupBlob.Bytes(RecordingHotwordPolicy.encode(hotwords).encodeToByteArray())

        // 严格只读取非敏感 VoiceByokConfig，绝不调用 byokStore.loadApiKey() 或访问任何 SecretStore！
        val nonSecretByokConfig = byokStore.loadConfig()
        val defaultsPayload = VoiceBackupDefaultsPayload(
            mode = recordingStore.mode.name,
            fallback = recordingStore.fallback,
            distinguishSpeakers = recordingStore.distinguishSpeakers,
            summaryLanguage = recordingStore.outputLanguage.name,
            liveOrganization = recordingStore.liveOrganization,
            refineMode = recordingStore.refineMode.name,
            archivePolicy = recordingStore.archivePolicy.name,
            recordingSyncMode = recordingStore.syncMode.name,
            preferredLocalModelFileName = localModelSelector?.preferredFileName(),
            localSummaryEnabled = localModelSelector?.isLocalEnabled() ?: true,
            byokConfig = nonSecretByokConfig,
            onboardingState = onboardingStore.current(),
        )
        val defaultsBlob = BackupBlob.Bytes(defaultsJson.encodeToString(defaultsPayload).encodeToByteArray())

        val people = voiceStore.read()
        val voiceprintBytes = if (people.isNotEmpty()) {
            RecordingVoiceStore.encode(people).encodeToByteArray()
        } else {
            null
        }
        val voiceprintsBlob = voiceprintBytes?.let(BackupBlob::Bytes)

        return try {
            block(
                VoiceBackupSource(
                    recordingsDir = recordingsDir,
                    hotwords = hotwordsBlob,
                    recordingDefaults = defaultsBlob,
                    voiceprints = voiceprintsBlob,
                ),
            )
        } finally {
            voiceprintBytes?.fill(0)
        }
    }

    private fun inspectContentsForPreview(contents: VoiceBackupContents): VoiceBackupPreview {
        val parsedSessions = parseAndValidateArchiveSessions(contents)
        val localSessionsById = recordingStore.listSessions().associateBy { it.id }

        val newIds = linkedSetOf<String>()
        val updatableIds = linkedSetOf<String>()
        val skippedIds = linkedSetOf<String>()

        for ((sessionId, incomingSession) in parsedSessions) {
            if (recordingStore.isCapturing(sessionId)) {
                skippedIds += sessionId
                continue
            }
            val local = localSessionsById[sessionId]
            if (local == null) {
                newIds += sessionId
            } else if (isIncomingSessionNewer(incoming = incomingSession, local = local)) {
                updatableIds += sessionId
            } else {
                skippedIds += sessionId
            }
        }

        // 预览阶段同样先完整校验小部件语义，保证坏包在预览期即暴露明确错误。
        val parsedHotwords = contents.hotwords?.let(::parseHotwordsBlob)
        contents.recordingDefaults?.let(::parseDefaultsBlob)
        val parsedVoiceprints = if (contents.voiceprints != null) {
            if (!contents.encrypted) {
                throw VoiceBackupException(
                    VoiceBackupError.UNENCRYPTED_VOICEPRINTS,
                    "未加密备份不得包含声纹数据",
                )
            }
            parseVoiceprintsBlob(contents.voiceprints!!)
        } else {
            null
        }
        val sessionHotwordCount = if (contents.origin == VoiceBackupOrigin.DECK_IWB) {
            parsedSessions.values.asSequence()
                .flatMap { it.hotwords.asSequence() }
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() && it.length <= RecordingHotwordPolicy.MAX_LENGTH }
                .distinct()
                .count()
        } else {
            0
        }

        return VoiceBackupPreview(
            origin = contents.origin,
            encrypted = contents.encrypted,
            createdAt = contents.createdAt,
            appVersion = contents.appVersion,
            totalRecordingSessionsInArchive = parsedSessions.size,
            newSessionIds = newIds,
            updatableSessionIds = updatableIds,
            skippedNewerOrCapturingLocalSessionIds = skippedIds,
            containsHotwords = contents.hotwords != null || sessionHotwordCount > 0,
            containsDefaults = contents.recordingDefaults != null,
            containsVoiceprints = contents.voiceprints != null,
            hotwordCount = parsedHotwords?.size ?: sessionHotwordCount,
            voiceprintPersonCount = parsedVoiceprints?.size ?: 0,
        )
    }

    private fun applyVerifiedContents(
        contents: VoiceBackupContents,
        applyDefaults: Boolean,
        harvestSessionHotwords: Boolean,
    ): VoiceBackupMergeReport {
        if (contents.voiceprints != null && !contents.encrypted) {
            throw VoiceBackupException(
                VoiceBackupError.UNENCRYPTED_VOICEPRINTS,
                "未加密备份不得包含声纹数据",
            )
        }

        // 1. 写入前预先完整校验所有会话与小部件 JSON，任何损坏一律零写入失败关闭。
        val incomingSessions = parseAndValidateArchiveSessions(contents)
        val incomingHotwords = contents.hotwords?.let(::parseHotwordsBlob)
        val incomingDefaults = if (applyDefaults) contents.recordingDefaults?.let(::parseDefaultsBlob) else null
        val incomingVoiceprints = contents.voiceprints?.let(::parseVoiceprintsBlob)

        recordingsDir.mkdirs()
        val localSessionsById = recordingStore.listSessions().associateBy { it.id }

        val selectedRecordingBlobs = LinkedHashMap<String, BackupBlob>()
        val overwrittenAudioCleanup = mutableListOf<Pair<String, Set<String>>>()
        var importedNew = 0
        var updatedExisting = 0
        var preservedLocalConflict = 0

        for ((sessionId, incomingSession) in incomingSessions) {
            if (recordingStore.isCapturing(sessionId)) {
                preservedLocalConflict += 1
                continue
            }
            val local = localSessionsById[sessionId]
            val shouldApply = local == null || isIncomingSessionNewer(incoming = incomingSession, local = local)
            if (!shouldApply) {
                preservedLocalConflict += 1
                continue
            }

            val sessionPrefix = "$sessionId/"
            val sessionBlobs = contents.recordings.filterKeys { it.startsWith(sessionPrefix) }
            val normalizedTranscript = reconcileRestoredTranscript(sessionId, incomingSession, sessionBlobs.keys)
            for ((relPath, blob) in sessionBlobs) {
                if (relPath == "$sessionId/transcript.json") {
                    selectedRecordingBlobs[relPath] = BackupBlob.Bytes(normalizedTranscript)
                } else {
                    selectedRecordingBlobs[relPath] = blob
                }
            }

            if (local == null) {
                importedNew += 1
            } else {
                updatedExisting += 1
                overwrittenAudioCleanup += sessionId to sessionBlobs.keys.map { it.substringAfter('/') }.toSet()
            }
        }

        val preservedUnrelatedLocal = localSessionsById.keys.count { it !in incomingSessions.keys }

        // 2. 原子写入通过合并筛选的录音文件，并清理被覆盖会话中已失效的旧音频表示或包络。
        if (selectedRecordingBlobs.isNotEmpty()) {
            RecordingBackupFiles.restore(recordingsDir, selectedRecordingBlobs)
            for ((sessionId, incomingFileNames) in overwrittenAudioCleanup) {
                val sessionDir = File(recordingsDir, sessionId)
                if ("audio.m4a" in incomingFileNames && "audio.wav" !in incomingFileNames) {
                    File(sessionDir, "audio.wav").delete()
                } else if ("audio.wav" in incomingFileNames && "audio.m4a" !in incomingFileNames) {
                    File(sessionDir, "audio.m4a").delete()
                }
                if ("envelope.json" !in incomingFileNames) {
                    File(sessionDir, "envelope.json").delete()
                }
            }
        }

        // 3. 非破坏合并热词库（保留既有本地热词并按小写词面去重并入新词）。
        val harvestedWords = if (harvestSessionHotwords) {
            incomingSessions.values.flatMap { it.hotwords }
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= RecordingHotwordPolicy.MAX_LENGTH }
                .map { word -> RecordingHotword(id = UUID.randomUUID().toString(), text = word) }
        } else {
            emptyList()
        }
        val mergedHotwords = mergeHotwords(
            existing = runCatching { hotwordStore.read() }.getOrDefault(emptyList()),
            incoming = incomingHotwords.orEmpty() + harvestedWords,
        )
        if (incomingHotwords != null || harvestedWords.isNotEmpty()) {
            hotwordStore.write(mergedHotwords)
        }

        // 4. 非破坏合并加密声纹库（按人物 ID 合并声纹样本，最多 100 人 / 每人 12 条样本）。
        val existingVoiceprints = runCatching { voiceStore.read() }.getOrDefault(emptyList())
        val finalVoiceprints = if (incomingVoiceprints != null) {
            mergeVoiceprints(existing = existingVoiceprints, incoming = incomingVoiceprints).also {
                voiceStore.write(it)
            }
        } else {
            existingVoiceprints
        }

        // 5. 应用非敏感默认设置（仅限自有 .ivb 恢复；绝不触碰任何 API Key 槽位）。
        val defaultsApplied = if (incomingDefaults != null) {
            applyParsedDefaults(incomingDefaults)
            true
        } else {
            false
        }

        return VoiceBackupMergeReport(
            origin = contents.origin,
            encrypted = contents.encrypted,
            importedNewSessions = importedNew,
            updatedExistingSessions = updatedExisting,
            preservedNewerOrActiveLocalSessions = preservedLocalConflict,
            preservedUnrelatedLocalSessions = preservedUnrelatedLocal,
            mergedHotwordCount = mergedHotwords.size,
            mergedVoiceprintPersonCount = finalVoiceprints.size,
            defaultsApplied = defaultsApplied,
        )
    }

    private fun parseAndValidateArchiveSessions(
        contents: VoiceBackupContents,
    ): Map<String, RecordingSession> {
        val grouped = contents.recordings.entries.groupBy { it.key.substringBefore('/') }
        val parsed = LinkedHashMap<String, RecordingSession>()
        for ((sessionId, entries) in grouped) {
            if (!validSessionId(sessionId)) {
                throw VoiceBackupException(
                    VoiceBackupError.INVALID_CONTENT,
                    "备份包含非法录音会话标识：$sessionId",
                )
            }
            val transcriptBlob = entries.firstOrNull { it.key == "$sessionId/transcript.json" }?.value
                ?: throw VoiceBackupException(
                    VoiceBackupError.INVALID_CONTENT,
                    "备份中的录音会话缺少 transcript.json：$sessionId",
                )
            val rawText = transcriptBlob.open().use { it.readBytes().decodeToString(throwOnInvalidSequence = true) }
            val session = decodeArchiveSession(sessionId, rawText)
            parsed[sessionId] = session
        }
        return parsed
    }

    private fun decodeArchiveSession(sessionId: String, rawJson: String): RecordingSession {
        val decoded = runCatching { decodeRecordingSession(rawJson) }.getOrNull()
        if (decoded != null && decoded.id == sessionId) {
            return if (decoded.phase == RecordingPhase.Recording) {
                decoded.copy(phase = RecordingPhase.Interrupted)
            } else {
                decoded
            }
        }
        // 兼容极简归档或旧迁移片段缺少顶层 id/createdAt/title 默认字段的情形。
        val obj = runCatching { defaultsJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: throw VoiceBackupException(
                VoiceBackupError.INVALID_CONTENT,
                "录音会话元数据不是有效的 JSON 对象：$sessionId",
            )
        val patched = JsonObject(
            buildMap {
                putAll(obj)
                if ("id" !in obj) put("id", kotlinx.serialization.json.JsonPrimitive(sessionId))
                if ("createdAt" !in obj) put("createdAt", kotlinx.serialization.json.JsonPrimitive(clock()))
                if ("title" !in obj) put("title", kotlinx.serialization.json.JsonPrimitive("导入录音"))
                if ("phase" !in obj) put("phase", kotlinx.serialization.json.JsonPrimitive(RecordingPhase.Finished.name))
            },
        )
        val session = runCatching { decodeRecordingSession(patched.toString()) }.getOrElse { cause ->
            throw VoiceBackupException(
                VoiceBackupError.INVALID_CONTENT,
                "录音会话元数据格式无效：$sessionId",
                cause,
            )
        }
        if (session.id != sessionId) {
            throw VoiceBackupException(
                VoiceBackupError.INVALID_CONTENT,
                "录音会话内部 ID 与归档目录不一致：$sessionId",
            )
        }
        return if (session.phase == RecordingPhase.Recording) {
            session.copy(phase = RecordingPhase.Interrupted)
        } else {
            session
        }
    }

    private fun reconcileRestoredTranscript(
        sessionId: String,
        session: RecordingSession,
        blobKeys: Set<String>,
    ): ByteArray {
        val hasWav = "$sessionId/audio.wav" in blobKeys
        val hasM4a = "$sessionId/audio.m4a" in blobKeys
        val availability = when {
            hasWav && hasM4a -> RecordingAudioAvailability.PCM_AND_ARCHIVE
            hasM4a -> RecordingAudioAvailability.ARCHIVE_ONLY
            else -> RecordingAudioAvailability.PCM_ONLY
        }
        val normalized = session.copy(
            phase = if (session.phase == RecordingPhase.Recording) RecordingPhase.Interrupted else session.phase,
            documentId = null,
            documentHash = null,
            pendingDocumentHash = null,
            libraryDocumentSnapshotHash = null,
            captureRollbackPending = false,
            summaryPending = false,
            summaryProgress = null,
            audio = session.audio.copy(availability = availability),
        )
        return defaultsJson.encodeToString(normalized).encodeToByteArray()
    }

    /**
     * 判断归档中的同 UUID 会话是否比本机现有副本更新：
     * 依次比较 `audioRevision` -> `organizedSource.completedAt` -> 分段数量 -> 整理稿长度 -> 音频字节数 -> `createdAt`。
     */
    private fun isIncomingSessionNewer(incoming: RecordingSession, local: RecordingSession): Boolean {
        if (incoming.audio.audioRevision != local.audio.audioRevision) {
            return incoming.audio.audioRevision > local.audio.audioRevision
        }
        val incomingCompleted = incoming.organizedSource?.completedAt ?: 0L
        val localCompleted = local.organizedSource?.completedAt ?: 0L
        if (incomingCompleted != localCompleted) {
            return incomingCompleted > localCompleted
        }
        if (incoming.segments.size != local.segments.size) {
            return incoming.segments.size > local.segments.size
        }
        if (incoming.organized.length != local.organized.length) {
            return incoming.organized.length > local.organized.length
        }
        if (incoming.audioBytes != local.audioBytes) {
            return incoming.audioBytes > local.audioBytes
        }
        return incoming.createdAt > local.createdAt
    }

    private fun parseHotwordsBlob(blob: BackupBlob): List<RecordingHotword> = try {
        val text = blob.open().use { it.readBytes().decodeToString(throwOnInvalidSequence = true) }
        RecordingHotwordPolicy.decode(text)
    } catch (error: Exception) {
        throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "备份中的热词库格式无效", error)
    }

    private fun parseVoiceprintsBlob(blob: BackupBlob): List<RecordingVoicePerson> {
        val raw = blob.open().use { it.readBytes() }
        return try {
            RecordingVoiceStore.decode(raw.decodeToString(throwOnInvalidSequence = true))
        } catch (error: Exception) {
            throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "备份中的声纹库格式无效", error)
        } finally {
            raw.fill(0)
        }
    }

    private sealed interface ParsedDefaults {
        data class Structured(val payload: VoiceBackupDefaultsPayload) : ParsedDefaults
        data class LegacyFlat(val json: JsonObject) : ParsedDefaults
    }

    private fun parseDefaultsBlob(blob: BackupBlob): ParsedDefaults = try {
        val text = blob.open().use { it.readBytes().decodeToString(throwOnInvalidSequence = true) }
        val obj = defaultsJson.parseToJsonElement(text) as? JsonObject
            ?: throw IllegalArgumentException("默认设置须为 JSON 对象")
        if ("schemaVersion" in obj || "byokConfig" in obj || "onboardingState" in obj) {
            val structured = defaultsJson.decodeFromString<VoiceBackupDefaultsPayload>(text)
            ParsedDefaults.Structured(structured)
        } else {
            ParsedDefaults.LegacyFlat(obj)
        }
    } catch (error: Exception) {
        throw VoiceBackupException(VoiceBackupError.INVALID_CONTENT, "备份中的默认设置格式无效", error)
    }

    private fun applyParsedDefaults(parsed: ParsedDefaults) {
        when (parsed) {
            is ParsedDefaults.Structured -> {
                val payload = parsed.payload
                RecordingMode.entries.firstOrNull { it.name == payload.mode }?.let { recordingStore.mode = it }
                recordingStore.fallback = payload.fallback
                recordingStore.distinguishSpeakers = payload.distinguishSpeakers
                RecordingLanguage.entries.firstOrNull { it.name == payload.summaryLanguage }
                    ?.let { recordingStore.outputLanguage = it }
                recordingStore.liveOrganization = payload.liveOrganization
                RecordingRefineMode.entries.firstOrNull { it.name == payload.refineMode }
                    ?.let { recordingStore.refineMode = it }
                RecordingArchivePolicy.entries.firstOrNull { it.name == payload.archivePolicy }
                    ?.let { recordingStore.archivePolicy = it }
                RecordingSyncMode.entries.firstOrNull { it.name == payload.recordingSyncMode }
                    ?.let { recordingStore.syncMode = it }
                localModelSelector?.let { selector ->
                    selector.setPreferredFileName(payload.preferredLocalModelFileName)
                    selector.setLocalEnabled(payload.localSummaryEnabled)
                }
                payload.byokConfig?.let { nonSecretConfig ->
                    // 仅恢复非敏感厂商/端点/模型配置；若本机对应槽位尚未录入 API Key，自动保持未启用或等待用户填入密钥。
                    byokStore.saveConfig(nonSecretConfig)
                }
                payload.onboardingState?.let { onboardingStore.restore(it) }
            }
            is ParsedDefaults.LegacyFlat -> {
                val obj = parsed.json
                obj["mode"]?.jsonPrimitive?.contentOrNull?.let { raw ->
                    RecordingMode.entries.firstOrNull { it.name == raw }?.let { recordingStore.mode = it }
                }
                obj["fallback"]?.jsonPrimitive?.booleanOrNull?.let { recordingStore.fallback = it }
                obj["distinguish_speakers"]?.jsonPrimitive?.booleanOrNull?.let {
                    recordingStore.distinguishSpeakers = it
                }
                obj["summary_language"]?.jsonPrimitive?.contentOrNull?.let { raw ->
                    RecordingLanguage.entries.firstOrNull { it.name == raw }?.let { recordingStore.outputLanguage = it }
                }
                obj["live_organization"]?.jsonPrimitive?.booleanOrNull?.let { recordingStore.liveOrganization = it }
                obj["refine_mode"]?.jsonPrimitive?.contentOrNull?.let { raw ->
                    RecordingRefineMode.entries.firstOrNull { it.name == raw }?.let { recordingStore.refineMode = it }
                }
            }
        }
    }

    private fun mergeHotwords(
        existing: List<RecordingHotword>,
        incoming: List<RecordingHotword>,
    ): List<RecordingHotword> {
        val result = ArrayList<RecordingHotword>(existing.size + incoming.size)
        val usedIds = HashSet<String>()
        val usedTexts = HashSet<String>()

        for (entry in existing) {
            val clean = runCatching { RecordingHotwordPolicy.normalize(entry) }.getOrNull() ?: continue
            val lower = clean.text.lowercase(Locale.ROOT)
            if (result.size < RecordingHotwordPolicy.MAX_LIBRARY && usedTexts.add(lower)) {
                val safeId = if (usedIds.add(clean.id)) clean.id else UUID.randomUUID().toString().also(usedIds::add)
                result += clean.copy(id = safeId)
            }
        }
        for (entry in incoming) {
            if (result.size >= RecordingHotwordPolicy.MAX_LIBRARY) break
            val clean = runCatching { RecordingHotwordPolicy.normalize(entry) }.getOrNull() ?: continue
            val lower = clean.text.lowercase(Locale.ROOT)
            if (usedTexts.add(lower)) {
                val safeId = if (usedIds.add(clean.id)) clean.id else UUID.randomUUID().toString().also(usedIds::add)
                result += clean.copy(id = safeId)
            }
        }
        return RecordingHotwordPolicy.validate(result)
    }

    private fun mergeVoiceprints(
        existing: List<RecordingVoicePerson>,
        incoming: List<RecordingVoicePerson>,
    ): List<RecordingVoicePerson> {
        val mergedById = LinkedHashMap<String, RecordingVoicePerson>()
        for (person in existing) {
            mergedById[person.id] = person
        }
        for (person in incoming) {
            val current = mergedById[person.id]
            if (current == null) {
                if (mergedById.size < MAX_VOICEPRINT_PEOPLE) {
                    mergedById[person.id] = person.copy(samples = person.samples.take(MAX_SAMPLES_PER_PERSON))
                }
            } else {
                val seenSampleIds = current.samples.mapTo(HashSet()) { it.id }
                val combinedSamples = (current.samples + person.samples.filter { seenSampleIds.add(it.id) })
                    .sortedByDescending { it.createdAt }
                    .take(MAX_SAMPLES_PER_PERSON)
                mergedById[person.id] = current.copy(samples = combinedSamples)
            }
        }
        val list = mergedById.values.toList()
        RecordingVoiceStore.encode(list)
        return list
    }

    private fun ensureWorkDir(): Path {
        val dir = File(workParentDir, "voice-backup-staging").apply { mkdirs() }
        return Files.createDirectories(dir.toPath().toAbsolutePath().normalize())
    }

    private companion object {
        const val MAX_VOICEPRINT_PEOPLE = 100
        const val MAX_SAMPLES_PER_PERSON = 12
        val defaultsJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
