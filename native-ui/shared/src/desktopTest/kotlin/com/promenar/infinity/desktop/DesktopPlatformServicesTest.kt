package com.promenar.infinity.desktop

import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.ssh.SshPrivateKeyCodec
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.domain.keychain.SshKeyType
import com.promenar.infinity.recording.RecordingPhase
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.HexFormat
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopPlatformServicesTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `桌面目录可注入且能重复创建`() {
        val root = directory.toFile().canonicalFile
        val paths = DesktopAppPaths.fromBaseDir(directory.toFile().resolve("instance/../instance"))
        paths.ensureCreated()
        paths.ensureCreated()

        assertEquals(root.resolve("instance/data"), paths.dataDir)
        assertEquals(root.resolve("instance/logs"), paths.logsDir)
        assertEquals(root.resolve("instance/caches"), paths.cachesDir)
        assertEquals(paths.dataDir.resolve("db/infinity_v2.db"), paths.databaseFile)
        assertEquals(paths.dataDir.resolve("recording-models"), paths.recordingModelsDir)
        assertEquals(paths.dataDir.resolve("recordings"), paths.recordingsDir)
        assertEquals(paths.dataDir.resolve("workspaces"), paths.workspacesDir)
        assertEquals(paths.dataDir.resolve("portraits"), paths.portraitsDir)
        assertEquals(paths.cachesDir.resolve("sync-staging"), paths.syncStagingDir)
        val directories = listOf(paths.dataDir, paths.logsDir, paths.cachesDir, paths.databaseFile.parentFile,
            paths.recordingModelsDir, paths.recordingsDir, paths.workspacesDir, paths.portraitsDir, paths.syncStagingDir)
        assertTrue(directories.all(File::isDirectory))
        assertFalse(paths.databaseFile.exists())
    }

    @Test
    fun `钥匙串桩验证仅标准输入携带密钥 索引与监听同步更新`() {
        val root = directory.toFile()
        val index = root.resolve("secret-index.json")
        val keychain = root.resolve("isolated.keychain-db")
        val id = SecretId("synthetic-id")
        val runner = StubSecurityCli(keychain)
        val store = MacKeychainSecretStore(index, keychain, runner, service = "test.infinity")
        val fixture = "合成测试值\n\"".encodeToByteArray() + byteArrayOf(0, -128, -1)
        val rawHex = HexFormat.of().formatHex(fixture)
        val observed = mutableListOf<SecretId>()
        try {
            store.observeChanges(observed::add).use {
                assertEquals(emptySet<SecretId>(), store.ids())
                store.put(id, fixture)
                assertEquals(1L, store.changes.value)
                assertEquals(setOf(id), store.ids())
                assertEquals(setOf(id), MacKeychainSecretStore(index, keychain, runner, "test.infinity").ids())
                assertTrue(store.contains(id))
                val restored = checkNotNull(store.get(id))
                try { assertTrue(restored.contentEquals(fixture)) } finally { restored.fill(0) }
                assertEquals("[\"synthetic-id\"]", index.readText())
                store.remove(id)
                assertFalse(store.contains(id))
                assertNull(store.get(id))
                assertEquals(emptySet<SecretId>(), store.ids())
                assertEquals(2L, store.changes.value)
            }
            assertEquals(listOf(id, id), observed)
            store.remove(id)
            assertEquals(listOf(id, id), observed)
            assertEquals(3L, store.changes.value)

            assertTrue(runner.argsSeen.flatten().none { arg ->
                arg.contains("合成测试值") || arg.contains(rawHex, ignoreCase = true) ||
                    arg.contains(checkNotNull(runner.writeHex), ignoreCase = true)
            })
            assertEquals(listOf("-i"), runner.argsSeen.first())
            assertTrue(runner.argsSeen.drop(1).all { it.last() == keychain.absolutePath })
            assertTrue(checkNotNull(runner.stdinSeen).all { it == 0.toByte() })
        } finally {
            fixture.fill(0)
            runner.close()
        }
    }

    @Test
    fun `交互进程没有写入钥匙串时撤回索引标识`() {
        val keychain = directory.resolve("isolated.keychain-db").toFile()
        val index = directory.resolve("secret-index.json").toFile()
        val runner = StubSecurityCli(keychain, ignoreWrite = true)
        val store = MacKeychainSecretStore(index, keychain, runner, "test.infinity")
        val id = SecretId("synthetic-id")
        val fixture = byteArrayOf(0, -1)
        try {
            assertThrows<IllegalStateException> { store.put(id, fixture) }
            assertTrue(store.ids().isEmpty())
            assertEquals(0L, store.changes.value)
            assertNull(store.get(id))
            assertTrue(checkNotNull(runner.stdinSeen).all { it == 0.toByte() })
        } finally {
            fixture.fill(0)
            runner.close()
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `独立临时钥匙串可往返非 ASCII 与二进制值`() {
        val root = directory.toFile()
        val keychain = root.resolve("isolated test.keychain-db")
        val password = UUID.randomUUID().toString()
        val create = ("create-keychain -p ${securityCliQuote(password)} ${securityCliQuote(keychain.absolutePath)}\n")
            .encodeToByteArray()
        val fixture = "\n二进制\"\\".encodeToByteArray() + byteArrayOf(0, 1, 127, -128, -1, 10)
        val runner = ProcessSecurityCliRunner
        try {
            val result = runner.run(listOf("-i"), create)
            result.stdout.fill(0)
            assertEquals(0, result.exitCode)
            assertTrue(keychain.isFile, "独立临时钥匙串未创建")
            val store = MacKeychainSecretStore(root.resolve("secret-index.json"), keychain)
            val id = SecretId("binary-fixture")
            store.put(id, fixture)
            val restored = checkNotNull(store.get(id))
            try { assertTrue(fixture.contentEquals(restored)) } finally { restored.fill(0) }
            assertTrue(store.contains(id))
            assertEquals(setOf(id), store.ids())
            store.remove(id)
            assertFalse(store.contains(id))
            assertNull(store.get(id))
            assertTrue(store.ids().isEmpty())
        } finally {
            create.fill(0)
            fixture.fill(0)
            if (keychain.exists()) {
                val deleted = runner.run(listOf("delete-keychain", keychain.absolutePath))
                deleted.stdout.fill(0)
                assertEquals(0, deleted.exitCode)
                assertFalse(keychain.exists())
            }
        }
    }

    @Test
    fun `沙箱规则解析现有祖先和敏感目录别名`() {
        val workspace = Files.createDirectory(directory.resolve("workspace"))
        val alias = Files.createSymbolicLink(directory.resolve("alias"), workspace)
        val home = Files.createDirectory(directory.resolve("home"))
        Files.createSymbolicLink(home.resolve(".ssh"), workspace)
        val profile = MacSeatbeltProfileBuilder.build(
            MacExecutionPolicy.WORKSPACE_WRITE, alias.toFile(), alias.resolve("future").toFile(), home.toFile(),
        )
        val real = workspace.toRealPath()
        assertTrue(profile.contains("""(allow file-write* (subpath "$real"))"""))
        assertTrue(profile.contains("""(allow file-write* (subpath "${real.resolve("future")}"))"""))
        assertTrue(profile.contains("""(deny file-read* (subpath "${home.toRealPath().resolve(".ssh")}"))"""))
        assertTrue(profile.contains("""(deny file-read* (subpath "$real"))"""))
        val unusual = directory.resolve("带\"引号\\和括号()")
        val escaped = MacSeatbeltProfileBuilder.build(
            MacExecutionPolicy.WORKSPACE_WRITE, unusual.toFile(), workspace.toFile(), home.toFile(),
        )
        assertTrue(escaped.contains("""带\"引号\\和括号()"""))
        assertThrows<IllegalArgumentException> {
            MacSeatbeltProfileBuilder.build(
                MacExecutionPolicy.WORKSPACE_WRITE, directory.resolve("换\n行").toFile(), workspace.toFile(), home.toFile(),
            )
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `真实 Seatbelt 隔离工作区写入与敏感目录读取`() = runBlocking<Unit> {
        val root = directory.toFile()
        val workspace = root.resolve("workspace").apply { mkdir() }
        val temp = root.resolve("allowed-temp").apply { mkdir() }
        val fakeHome = root.resolve("home").apply { mkdir() }
        val sensitive = root.resolve("sensitive").apply { mkdir() }
        val privateFile = sensitive.resolve("fixture.txt").apply { writeText("测试内容") }
        val defaultDenied = fakeHome.resolve(".ssh").apply { mkdir() }.resolve("fixture.txt").apply { writeText("测试内容") }
        val executor = MacSeatbeltExecutor(fakeHome)
        suspend fun run(policy: MacExecutionPolicy, args: List<String>) = executor.execute(
            args, workspace, policy, temp, extraDeniedReadPaths = listOf(sensitive),
        )
        suspend fun write(policy: MacExecutionPolicy, target: File) =
            run(policy, listOf("/bin/sh", "-c", "printf '%s' ok > \"$1\"", "sh", target.absolutePath))

        val inside = workspace.resolve("allowed.txt")
        assertEquals(0, write(MacExecutionPolicy.WORKSPACE_WRITE, inside).exitCode)
        assertEquals("ok", inside.readText())
        val tempFile = temp.resolve("allowed.txt")
        assertEquals(0, write(MacExecutionPolicy.WORKSPACE_WRITE, tempFile).exitCode)
        assertTrue(tempFile.isFile)

        val outside = root.resolve("outside.txt")
        assertDenied(write(MacExecutionPolicy.WORKSPACE_WRITE, outside))
        assertFalse(outside.exists())
        val readOnly = workspace.resolve("read-only.txt")
        assertDenied(write(MacExecutionPolicy.READ_ONLY, readOnly))
        assertFalse(readOnly.exists())

        for (policy in listOf(MacExecutionPolicy.READ_ONLY, MacExecutionPolicy.WORKSPACE_WRITE)) {
            assertEquals(0, run(policy, listOf("/bin/cat", inside.absolutePath)).exitCode)
            for (file in listOf(privateFile, defaultDenied)) {
                val blocked = run(policy, listOf("/bin/cat", file.absolutePath))
                assertDenied(blocked)
                assertEquals("", blocked.stdout)
            }
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `命令输出按流截断且超时返回`() = runBlocking<Unit> {
        val root = directory.toFile()
        val executor = MacSeatbeltExecutor(root)
        val output = executor.execute(
            listOf("/bin/sh", "-c", "printf abcdef; printf uvwxyz >&2"),
            root, MacExecutionPolicy.UNRESTRICTED_HOST, root, maxOutputBytes = 3,
        )
        assertEquals(0, output.exitCode)
        assertEquals("abc", output.stdout)
        assertEquals("uvw", output.stderr)
        assertTrue(output.stdoutTruncated && output.stderrTruncated)
        val timeout = executor.execute(
            listOf("/bin/sleep", "10"), root, MacExecutionPolicy.READ_ONLY, root, timeoutMs = 250,
        )
        assertTrue(timeout.timedOut)
        assertNull(timeout.exitCode)
    }

    @Test
    fun `桌面装配根关闭再开启可读回剧场 密钥元数据和录音`() = runBlocking<Unit> {
        val paths = DesktopAppPaths.fromBaseDir(directory.toFile())
        val secrets = MemorySecrets()
        try {
            val graph = DesktopAppGraph.create(paths, secretStore = secrets)
            val (roomId, keyId, recording) = graph.use {
                val room = it.storyRoomManager.createRoom(StoryRoomDraft(
                    title = "桌面试演",
                    participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("向导")),
                    perspective = StoryPerspective.DIRECTOR,
                    opening = "试演开始。",
                ))
                val key = it.keychainRepository.generateSshKey("桌面合成密钥", SshKeyType.ED25519, null)
                val finished = it.recordingStore.newSession("桌面录音").copy(phase = RecordingPhase.Finished)
                it.recordingStore.write(finished)
                Triple(room.sessionId, key.ref, finished)
            }
            graph.close()

            DesktopAppGraph.create(paths, secretStore = secrets).use {
                val snapshot = checkNotNull(it.storySnapshotService.observeRoomSnapshot(roomId, StoryReader.Director).first())
                assertEquals(roomId, snapshot.room.sessionId)
                assertEquals("桌面试演", snapshot.session.title)
                assertEquals("桌面合成密钥", it.database.keychainDao().find(keyId)?.name)
                val bytes = checkNotNull(it.secretStore.get(SecretCatalog.keychain(keyId)))
                try {
                    SshPrivateKeyCodec.normalizeImport(bytes, null).use { key ->
                        assertTrue(key.publicKey.startsWith("ssh-ed25519 "))
                    }
                } finally {
                    bytes.fill(0)
                }
                // 后台录音库同步会异步写入资料库文档关联与哈希字段，断言持久化的录音核心字段完整回读。
                assertEquals(
                    recording,
                    it.recordingStore.restore().single().copy(
                        documentId = null,
                        documentHash = null,
                        pendingDocumentHash = null,
                        libraryDocumentSnapshotHash = null,
                    ),
                )
            }
        } finally {
            secrets.close()
        }
    }

    private fun assertDenied(result: MacCommandResult) {
        assertFalse(result.timedOut)
        assertTrue(result.exitCode != null && result.exitCode != 0)
    }

    private class StubSecurityCli(
        private val keychainPath: File,
        private val ignoreWrite: Boolean = false,
    ) : SecurityCliRunner, AutoCloseable {
        val argsSeen = mutableListOf<List<String>>()
        var stdinSeen: ByteArray? = null
        var writeHex: String? = null
        private var password: ByteArray? = null

        override fun run(args: List<String>, stdin: ByteArray?): SecurityCliResult {
            argsSeen += args.toList()
            return when (args.first()) {
                "-i" -> {
                    val input = checkNotNull(stdin)
                    stdinSeen = input
                    val line = input.decodeToString()
                    assertTrue(line.startsWith("add-generic-password -U -s \"test.infinity\" -a \"synthetic-id\" -X \""))
                    assertTrue(line.endsWith(" \"${keychainPath.absolutePath}\"\n"))
                    val hex = line.substringAfter(" -X \"").substringBefore('"')
                    writeHex = hex
                    if (!ignoreWrite) {
                        password?.fill(0)
                        password = HexFormat.of().parseHex(hex)
                    }
                    SecurityCliResult(0)
                }
                "find-generic-password" -> {
                    assertNull(stdin)
                    val saved = password ?: return SecurityCliResult(44)
                    SecurityCliResult(0, if ("-w" in args) saved + byteArrayOf(10) else ByteArray(0))
                }
                "delete-generic-password" -> {
                    assertNull(stdin)
                    val saved = password ?: return SecurityCliResult(44)
                    saved.fill(0)
                    password = null
                    SecurityCliResult(0)
                }
                else -> error("桩收到未预期的钥匙串命令")
            }
        }

        override fun close() { password?.fill(0) }
    }

    private class MemorySecrets : SecretStore, AutoCloseable {
        private val values = mutableMapOf<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { values.put(id, value.copyOf())?.fill(0) }
        override fun get(id: SecretId) = values[id]?.copyOf()
        override fun contains(id: SecretId) = id in values
        override fun remove(id: SecretId) { values.remove(id)?.fill(0) }
        override fun ids() = values.keys.toSet()
        override fun close() {
            values.values.forEach { it.fill(0) }
            values.clear()
        }
    }
}
