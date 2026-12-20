package com.promenar.infinity.voice

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.backup.BackupCrypto
import com.promenar.infinity.data.backup.BackupKdfMetadata
import com.promenar.infinity.data.backup.voice.VoiceBackupError
import com.promenar.infinity.data.backup.voice.VoiceBackupException
import com.promenar.infinity.data.backup.voice.VoiceBackupFormat
import com.promenar.infinity.data.backup.voice.VoiceBackupOrigin
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingOrganizeSource
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceSample
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import com.promenar.infinity.recording.recordingStoreWithPreferences
import com.promenar.infinity.voice.backup.VoiceBackupManager
import com.promenar.infinity.voice.brand.VoiceOnboardingAiMode
import com.promenar.infinity.voice.brand.VoiceOnboardingStore
import com.promenar.infinity.voice.llm.InMemoryVoiceKeyValuePort
import com.promenar.infinity.voice.llm.InMemoryVoiceSecretPort
import com.promenar.infinity.voice.llm.VoiceByokConfig
import com.promenar.infinity.voice.llm.VoiceByokPreset
import com.promenar.infinity.voice.llm.VoiceByokStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class VoiceBackupManagerTest {

    @TempDir
    lateinit var tempDir: Path

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test
    fun `ivb 备份严格遵守声纹仅加密导出约束、零明文 API Key 泄漏，并按修订号安全合并恢复`() = runTest {
        val sourceEnv = createIsolatedEnv(tempDir.resolve("source").toFile())
        val secretApiKey = "sk-NEVER-EXPORT-THIS-API-KEY-88990011"
        sourceEnv.byokStore.saveConfig(
            VoiceByokConfig(
                preset = VoiceByokPreset.CLAUDE,
                modelId = "claude-haiku-5-5",
                enabled = true,
            ),
        )
        sourceEnv.byokStore.saveApiKey(secretApiKey)
        sourceEnv.onboardingStore.completeWith(
            offlineModelDownloadSkipped = true,
            aiMode = VoiceOnboardingAiMode.CLOUD_BYOK,
        )
        sourceEnv.store.mode = RecordingMode.Local
        sourceEnv.store.distinguishSpeakers = true

        sourceEnv.hotwordStore.write(
            listOf(RecordingHotword(id = "hw-1", text = "Infinity Voice", spoken = "无界语音")),
        )
        val voicePerson = sampleVoicePerson(id = "person-1", name = "陈工")
        sourceEnv.voiceStore.write(listOf(voicePerson))

        val sessionSharedOlderInBackup = writeSessionWithAudio(
            store = sourceEnv.store,
            recordingsDir = sourceEnv.recordingsDir,
            id = UUID.randomUUID().toString(),
            title = "共享会话-备份旧版",
            audioRevision = 1L,
            completedAt = 1_000L,
            pcmBytes = ByteArray(640) { 3 },
        )
        val sessionSharedNewerInBackup = writeSessionWithAudio(
            store = sourceEnv.store,
            recordingsDir = sourceEnv.recordingsDir,
            id = UUID.randomUUID().toString(),
            title = "共享会话-备份新版",
            audioRevision = 5L,
            completedAt = 9_000L,
            pcmBytes = ByteArray(960) { 7 },
        )
        val sessionOnlyInBackup = writeSessionWithAudio(
            store = sourceEnv.store,
            recordingsDir = sourceEnv.recordingsDir,
            id = UUID.randomUUID().toString(),
            title = "仅在备份中的历史录音",
            audioRevision = 1L,
            completedAt = 2_000L,
            pcmBytes = ByteArray(320) { 5 },
        )

        // 1. 未加密导出：必须自动剥离声纹库（voiceprintsOmitted == true），且归档内绝不含 API Key 或声纹
        val plainIvb = tempDir.resolve("plain.ivb").toFile()
        val plainExport = sourceEnv.backupManager.exportIvbToFile(plainIvb, password = null)
        assertThat(plainExport.manifest.encrypted).isFalse()
        assertThat(plainExport.manifest.containsVoiceprints).isFalse()
        assertThat(plainExport.voiceprintsOmitted).isTrue()
        assertThat(plainIvb.readBytes().decodeToString()).doesNotContain(secretApiKey)
        ZipFile(plainIvb).use { zip ->
            assertThat(zip.getEntry(VoiceBackupFormat.VOICEPRINTS)).isNull()
            zip.entries().asSequence().forEach { entry ->
                val text = zip.getInputStream(entry).use { it.readBytes().decodeToString() }
                assertThat(text).doesNotContain(secretApiKey)
            }
        }

        // 2. 加密导出：包含声纹库，且密文与解密后明文均零 API Key 泄漏
        val password = "VoiceStrongPassword!2026".toCharArray()
        val encryptedIvb = tempDir.resolve("encrypted.ivb").toFile()
        val encExport = sourceEnv.backupManager.exportIvbToFile(encryptedIvb, password = password)
        assertThat(encExport.manifest.encrypted).isTrue()
        assertThat(encExport.manifest.containsVoiceprints).isTrue()
        assertThat(encExport.voiceprintsOmitted).isFalse()
        assertThat(encryptedIvb.readBytes().decodeToString()).doesNotContain(secretApiKey)
        assertThat(encryptedIvb.readBytes().decodeToString()).doesNotContain("陈工")

        val decryptedZipBytes = ByteArrayOutputStream().also { out ->
            encryptedIvb.inputStream().use { input ->
                BackupCrypto().decryptStreamBounded(input, out, password, 64L * 1024 * 1024)
            }
        }.toByteArray()
        assertThat(decryptedZipBytes.decodeToString()).doesNotContain(secretApiKey)

        // 3. 目标设备上预先存在：
        // - 未冲突的全新本地录音（恢复后绝不能被误删）
        // - 同 UUID 但本地修订更新的录音（恢复后必须保留本地新版）
        // - 同 UUID 但本地修订较旧的录音（恢复后升级为备份新版）
        val targetEnv = createIsolatedEnv(tempDir.resolve("target").toFile())
        val unrelatedLocalSession = writeSessionWithAudio(
            store = targetEnv.store,
            recordingsDir = targetEnv.recordingsDir,
            id = UUID.randomUUID().toString(),
            title = "本机未冲突新录音",
            audioRevision = 1L,
            completedAt = 12_000L,
            pcmBytes = ByteArray(480) { 9 },
        )
        writeSessionWithAudio(
            store = targetEnv.store,
            recordingsDir = targetEnv.recordingsDir,
            id = sessionSharedOlderInBackup.id,
            title = "共享会话-本机更新修订",
            audioRevision = 3L,
            completedAt = 8_000L,
            pcmBytes = ByteArray(1280) { 11 },
        )
        writeSessionWithAudio(
            store = targetEnv.store,
            recordingsDir = targetEnv.recordingsDir,
            id = sessionSharedNewerInBackup.id,
            title = "共享会话-本机旧版",
            audioRevision = 2L,
            completedAt = 3_000L,
            pcmBytes = ByteArray(320) { 1 },
        )
        targetEnv.hotwordStore.write(
            listOf(RecordingHotword(id = "local-hw", text = "本机专属热词")),
        )

        // 口令错误必须失败关闭
        val wrongPwd = assertThrows<VoiceBackupException> {
            targetEnv.backupManager.previewIvbFile(encryptedIvb, password = "wrong".toCharArray())
        }
        assertThat(wrongPwd.error).isEqualTo(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED)

        val preview = targetEnv.backupManager.previewIvbFile(encryptedIvb, password = password)
        assertThat(preview.origin).isEqualTo(VoiceBackupOrigin.VOICE_IVB)
        assertThat(preview.encrypted).isTrue()
        assertThat(preview.containsVoiceprints).isTrue()
        assertThat(preview.newSessionIds).containsExactly(sessionOnlyInBackup.id)
        assertThat(preview.updatableSessionIds).containsExactly(sessionSharedNewerInBackup.id)
        assertThat(preview.skippedNewerOrCapturingLocalSessionIds).containsExactly(sessionSharedOlderInBackup.id)

        val mergeReport = targetEnv.backupManager.restoreIvbFile(encryptedIvb, password = password)
        assertThat(mergeReport.importedNewSessions).isEqualTo(1)
        assertThat(mergeReport.updatedExistingSessions).isEqualTo(1)
        assertThat(mergeReport.preservedNewerOrActiveLocalSessions).isEqualTo(1)
        assertThat(mergeReport.preservedUnrelatedLocalSessions).isEqualTo(1)
        assertThat(mergeReport.defaultsApplied).isTrue()

        // 验证合并结果
        assertThat(targetEnv.store.readSession(unrelatedLocalSession.id)?.title).isEqualTo("本机未冲突新录音")
        assertThat(targetEnv.store.readSession(sessionOnlyInBackup.id)?.title).isEqualTo("仅在备份中的历史录音")
        assertThat(targetEnv.store.readSession(sessionSharedOlderInBackup.id)?.title).isEqualTo("共享会话-本机更新修订")
        assertThat(targetEnv.store.readSession(sessionSharedNewerInBackup.id)?.title).isEqualTo("共享会话-备份新版")
        assertThat(targetEnv.hotwordStore.read().map { it.text }).containsAtLeast("本机专属热词", "Infinity Voice")
        assertThat(targetEnv.voiceStore.read().map { it.name }).containsExactly("陈工")
        assertThat(targetEnv.byokStore.loadConfig().preset).isEqualTo(VoiceByokPreset.CLAUDE)
        // 目标端从未填入 API Key，备份也绝未恢复任何 API Key！
        assertThat(targetEnv.byokStore.loadApiKey()).isNull()
        assertThat(targetEnv.onboardingStore.current().completed).isTrue()
    }

    @Test
    fun `支持单向导入 Infinity Deck iwb 备份中的录音、热词与加密声纹并忽略聊天知识库剧场数据`() = runTest {
        val env = createIsolatedEnv(tempDir.resolve("voice-host").toFile())
        val existingLocal = writeSessionWithAudio(
            store = env.store,
            recordingsDir = env.recordingsDir,
            id = UUID.randomUUID().toString(),
            title = "Voice 本机既有录音",
            audioRevision = 1L,
            completedAt = 5_000L,
            pcmBytes = ByteArray(320) { 4 },
        )

        val deckRecId = UUID.randomUUID().toString()
        val deckSession = RecordingSession(
            id = deckRecId,
            createdAt = 1_700_000_000_000L,
            title = "Deck 迁移过来的访谈录音",
            phase = RecordingPhase.Finished,
            audioBytes = 64_000L,
            segments = listOf(RecordingSegment(0L, 2_000L, "这是从 Deck 导出的访谈记录")),
            organized = "## 访谈摘要\n- 完成了跨应用录音迁移验证",
            hotwords = listOf("跨端同步", "SherpaOnnx"),
            audio = RecordingAudioMetadata(
                audioRevision = 2L,
                representationRevision = 2L,
                availability = RecordingAudioAvailability.ARCHIVE_ONLY,
            ),
        )
        val deckTranscriptBytes = json.encodeToString(deckSession).encodeToByteArray()
        val deckM4aBytes = ByteArray(1024) { (it * 7).toByte() }
        val deckVoiceprintBytes = RecordingVoiceStore.encode(
            listOf(sampleVoicePerson(id = "deck-person-1", name = "Deck 嘉宾林总")),
        ).encodeToByteArray()

        val deckEntries = listOf(
            DeckArchiveEntry("preferences.json", "CORE", """{"deckChatSetting":true}""".encodeToByteArray()),
            DeckArchiveEntry("sessions/chat-1.json", "SESSIONS", """{"messages":["聊天私密记录"]}""".encodeToByteArray()),
            DeckArchiveEntry("knowledge/rag-doc.md", "KNOWLEDGE", "知识库正文不应导入".encodeToByteArray()),
            DeckArchiveEntry("story/theater-room.json", "SESSIONS", """{"theater":"剧场房间不应导入"}""".encodeToByteArray()),
            DeckArchiveEntry("recordings/$deckRecId/transcript.json", "RECORDINGS", deckTranscriptBytes),
            DeckArchiveEntry("recordings/$deckRecId/audio.m4a", "RECORDINGS", deckM4aBytes),
            DeckArchiveEntry(VoiceBackupFormat.VOICEPRINTS, "CORE", deckVoiceprintBytes),
        )

        val password = "DeckMigrationPassword#1".toCharArray()
        val iwbFile = tempDir.resolve("deck-export.iwb").toFile()
        iwbFile.outputStream().buffered().use { fileOut ->
            BackupCrypto().encryptStream(fileOut, password) { sink, kdf ->
                writeDeckV3Zip(sink, deckEntries, kdf)
            }
        }

        val report = env.backupManager.importDeckIwbFile(iwbFile, password = password)
        assertThat(report.origin).isEqualTo(VoiceBackupOrigin.DECK_IWB)
        assertThat(report.encrypted).isTrue()
        assertThat(report.importedNewSessions).isEqualTo(1)
        assertThat(report.preservedUnrelatedLocalSessions).isEqualTo(1)
        assertThat(report.defaultsApplied).isFalse()

        // 验证 Deck 录音、M4A 音频、会话热词与声纹已完整合入，本机既有录音完好保留，且无任何聊天/知识库/剧场污染
        assertThat(env.store.readSession(existingLocal.id)?.title).isEqualTo("Voice 本机既有录音")
        val imported = checkNotNull(env.store.readSession(deckRecId))
        assertThat(imported.title).isEqualTo("Deck 迁移过来的访谈录音")
        assertThat(imported.audio.availability).isEqualTo(RecordingAudioAvailability.ARCHIVE_ONLY)
        assertThat(env.store.archiveAudio(deckRecId).readBytes()).isEqualTo(deckM4aBytes)
        assertThat(env.hotwordStore.read().map { it.text }).containsAtLeast("跨端同步", "SherpaOnnx")
        assertThat(env.voiceStore.read().map { it.name }).containsExactly("Deck 嘉宾林总")

        val allFilesInHost = env.rootDir.walkTopDown().filter { it.isFile }.map { it.name }.toSet()
        assertThat(allFilesInHost).doesNotContain("chat-1.json")
        assertThat(allFilesInHost).doesNotContain("rag-doc.md")
        assertThat(allFilesInHost).doesNotContain("theater-room.json")
    }

    private data class IsolatedBackupEnv(
        val rootDir: File,
        val recordingsDir: File,
        val store: RecordingStore,
        val hotwordStore: RecordingHotwordStore,
        val voiceStore: RecordingVoiceStore,
        val byokStore: VoiceByokStore,
        val onboardingStore: VoiceOnboardingStore,
        val backupManager: VoiceBackupManager,
    )

    private fun createIsolatedEnv(rootDir: File): IsolatedBackupEnv {
        val recordingsDir = File(rootDir, "recordings").apply { mkdirs() }
        val store = recordingStoreWithPreferences(
            root = recordingsDir,
            preferences = InMemoryKeyValueStore(),
            savedLanguage = { RecordingLanguage.Chinese },
        )
        val hotwordStore = RecordingHotwordStore(File(rootDir, RecordingHotwordStore.FILE_NAME))
        val voiceStore = RecordingVoiceStore(File(rootDir, RecordingVoiceStore.FILE_NAME))
        val byokStore = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())
        val onboardingStore = VoiceOnboardingStore(InMemoryKeyValueStore())
        val workDir = File(rootDir, "cache").apply { mkdirs() }
        val manager = VoiceBackupManager(
            recordingsDir = recordingsDir,
            recordingStore = store,
            hotwordStore = hotwordStore,
            voiceStore = voiceStore,
            byokStore = byokStore,
            onboardingStore = onboardingStore,
            workParentDir = workDir,
        )
        return IsolatedBackupEnv(
            rootDir = rootDir,
            recordingsDir = recordingsDir,
            store = store,
            hotwordStore = hotwordStore,
            voiceStore = voiceStore,
            byokStore = byokStore,
            onboardingStore = onboardingStore,
            backupManager = manager,
        )
    }

    private suspend fun writeSessionWithAudio(
        store: RecordingStore,
        recordingsDir: File,
        id: String,
        title: String,
        audioRevision: Long,
        completedAt: Long,
        pcmBytes: ByteArray,
    ): RecordingSession {
        val sessionDir = File(recordingsDir, id).apply { mkdirs() }
        val wavFile = File(sessionDir, "audio.wav")
        wavFile.writeBytes(ByteArray(44) + pcmBytes)
        val session = RecordingSession(
            id = id,
            createdAt = completedAt,
            title = title,
            phase = RecordingPhase.Finished,
            audioBytes = pcmBytes.size.toLong(),
            segments = listOf(RecordingSegment(0L, 1_000L, title)),
            organized = "摘要：$title",
            organizedSource = RecordingOrganizeSource(
                cloud = false,
                model = "local.gguf",
                completedAt = completedAt,
            ),
            audio = RecordingAudioMetadata(
                audioRevision = audioRevision,
                representationRevision = audioRevision,
                availability = RecordingAudioAvailability.PCM_ONLY,
            ),
        )
        store.write(session)
        return session
    }

    private fun sampleVoicePerson(id: String, name: String) = RecordingVoicePerson(
        id = id,
        name = name,
        samples = listOf(
            RecordingVoiceSample(
                id = "$id-sample-1",
                source = "录入样本",
                durationMs = 3_200L,
                createdAt = 1_700_000_000_000L,
                embedding = List(192) { index -> ((index % 17) + 1) * 0.01f },
            ),
        ),
    )

    private data class DeckArchiveEntry(
        val path: String,
        val layer: String,
        val bytes: ByteArray,
    )

    private fun writeDeckV3Zip(
        output: java.io.OutputStream,
        entries: List<DeckArchiveEntry>,
        kdf: BackupKdfMetadata?,
    ) {
        val manifestJson = buildJsonObject {
            put("formatVersion", 3)
            put("appVersion", "1.9.0-beta")
            put("createdAt", 1_700_000_000_000L)
            put("encrypted", kdf != null)
            if (kdf != null) {
                putJsonObject("kdf") {
                    put("algorithm", kdf.algorithm)
                    put("saltBase64", kdf.saltBase64)
                    put("iterations", kdf.iterations)
                    put("keySizeBits", kdf.keySizeBits)
                }
            }
            putJsonObject("layers") {
                entries.groupBy { it.layer }.forEach { (layer, items) ->
                    putJsonObject(layer) {
                        put("entryCount", items.size)
                        put("sizeBytes", items.sumOf { it.bytes.size.toLong() })
                    }
                }
            }
            putJsonArray("entries") {
                entries.forEach { entry ->
                    addJsonObject {
                        put("path", entry.path)
                        put("sizeBytes", entry.bytes.size.toLong())
                        put("sha256", Sha256Utils.hash(entry.bytes))
                        put("layer", entry.layer)
                    }
                }
            }
        }.toString().encodeToByteArray()

        ZipOutputStream(output).use { zip ->
            for (entry in entries) {
                zip.putNextEntry(ZipEntry(entry.path))
                zip.write(entry.bytes)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(VoiceBackupFormat.MANIFEST))
            zip.write(manifestJson)
            zip.closeEntry()
        }
        Files.size(tempDir) // 保持引用
    }
}
