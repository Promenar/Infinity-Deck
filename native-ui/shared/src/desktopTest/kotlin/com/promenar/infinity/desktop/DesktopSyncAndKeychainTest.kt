package com.promenar.infinity.desktop

import androidx.room.useReaderConnection
import com.google.common.truth.Truth.assertThat
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupOptions
import com.promenar.infinity.data.backup.BackupSnapshot
import com.promenar.infinity.data.backup.BackupSourceEntry
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.backup.DefaultBackupPackageCodec
import com.promenar.infinity.data.backup.PendingRestoreCryptor
import com.promenar.infinity.data.backup.PendingRestorePhase
import com.promenar.infinity.data.backup.SkillBackupMetadata
import com.promenar.infinity.data.backup.SkillBackupPartition
import com.promenar.infinity.data.backup.StreamingPendingRestoreStore
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.keychain.DefaultKeychainRepository
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.ssh.RoomSshHostStore
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.ssh.SshPrivateKeyCodec
import com.promenar.infinity.data.storage.RemoteTransferJournal
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.engine.SyncPeerListener
import com.promenar.infinity.data.sync.engine.SyncResources
import com.promenar.infinity.data.sync.engine.SyncTransferEngine
import com.promenar.infinity.data.sync.engine.connectSyncPeer
import com.promenar.infinity.data.sync.engine.syncPassword
import com.promenar.infinity.data.sync.protocol.DesktopSyncQrCodec
import com.promenar.infinity.data.sync.protocol.SyncEndpointType
import com.promenar.infinity.data.sync.protocol.SyncEphemeralTls
import com.promenar.infinity.data.sync.protocol.SyncOffer
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import com.promenar.infinity.data.sync.protocol.SyncScope
import com.promenar.infinity.data.sync.protocol.syncSha256
import com.promenar.infinity.data.sync.transport.DesktopLanAddress
import com.promenar.infinity.data.sync.transport.DesktopSyncLanProvider
import com.promenar.infinity.data.sync.transport.SyncNetworkDialer
import com.promenar.infinity.data.sync.transport.selectDesktopLanAddresses
import com.promenar.infinity.domain.keychain.KeychainDeleteResult
import com.promenar.infinity.domain.keychain.KeychainMetadata
import com.promenar.infinity.domain.keychain.SshKeyType
import com.promenar.infinity.domain.storage.RemoteOverwritePolicy
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.domain.storage.RemoteTransferTask
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopSyncAndKeychainTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    private val root: Path get() = temporaryDirectory.toRealPath()

    @Test
    fun `回环同步经 TLS 1点3 拉取加密归档且拒绝错误指纹和令牌`() = runBlocking<Unit> {
        val loopback = InetAddress.getByName("127.0.0.1")
        val now = { System.nanoTime() / 1_000_000 }
        val key = ByteArray(32).also { Random(71).nextBytes(it) }
        val password = syncPassword(key)
        val clearBytes = Random(17).nextBytes(2 * 1024 * 1024)
        val archive = root.resolve("sender.bin")
        val codec = DefaultBackupPackageCodec()
        val summary = writeBackup(codec, archive, password, clearBytes)
        val encryptedBytes = Files.readAllBytes(archive)
        val offer = SyncOffer(
            1, 3, SyncOffer.SNAPSHOT_REPLACE, SyncOffer.CAPABILITIES,
            SyncScope(setOf(BackupLayer.CORE), summary.layers, false),
            checkNotNull(summary.manifestDigest), BackupStreams.hex(syncSha256(encryptedBytes)),
            encryptedBytes.size.toLong(), "回环设备",
        )
        val dialer = SyncNetworkDialer { endpoint, timeout, track ->
            val socket = Socket()
            track(socket)
            socket.connect(InetSocketAddress(loopback, endpoint.port), timeout)
            socket
        }

        try {
            SyncEphemeralTls.create().use { tls ->
                SyncResources().use { serverResources ->
                    val listener = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, serverResources, now)
                    SyncQrPayload.create(tls.fingerprint, ByteArray(16) { it.toByte() }, listener.endpoints).use { senderQr ->
                        val uri = senderQr.encode()
                        val matrix = DesktopSyncQrCodec.encodeQrMatrix(senderQr)
                        assertThat(matrix.size).isEqualTo(256)
                        assertThat(matrix.all { it.size == 256 }).isTrue()
                        assertThat(readQr(matrix)).isEqualTo(uri)
                        DesktopSyncQrCodec.parse(uri).use { decoded ->
                            assertThat(decoded.sessionId).isEqualTo(senderQr.sessionId)
                            assertThat(decoded.fingerprint).isEqualTo(tls.fingerprint)
                            assertThat(decoded.endpoints).isEqualTo(listener.endpoints)
                        }

                        coroutineScope {
                            val engine = SyncTransferEngine(now)
                            val deadline = now() + 20_000L
                            val sender = async(Dispatchers.IO) {
                                var securityCode: String? = null
                                engine.send(senderQr, listener, deadline, offer, archive, key, { securityCode = it }, {})
                                checkNotNull(securityCode)
                            }
                            try {
                                val receiverCode = withContext(Dispatchers.IO) {
                                    SyncQrPayload.decode(uri).use { qr ->
                                        SyncResources().use { resources ->
                                            connectSyncPeer(qr, dialer, resources, deadline, now).use {
                                                assertThat(it.socket.session.protocol).isEqualTo("TLSv1.3")
                                            }
                                        }
                                    }
                                    for (tamperFingerprint in listOf(true, false)) {
                                        SyncQrPayload.decode(uri).use { qr ->
                                            val tampered = if (tamperFingerprint) qr.fingerprint else qr.pairingToken
                                            tampered[0] = (tampered[0].toInt() xor 1).toByte()
                                            SyncResources().use { resources ->
                                                val failure = try {
                                                    engine.receive(qr, dialer, resources, deadline, root,
                                                        { _, _, _ -> error("认证失败后不应出现确认请求") }, {},
                                                        { _, _, _ -> error("认证失败后不应暂存归档") })
                                                    error("同步接受了篡改后的配对凭据")
                                                } catch (error: SyncException) { error }
                                                assertThat(failure.error).isEqualTo(SyncError.AUTHENTICATION)
                                            }
                                        }
                                    }

                                    var code: String? = null
                                    var didStage = false
                                    SyncQrPayload.decode(uri).use { qr ->
                                        SyncResources().use { resources ->
                                            engine.receive(qr, dialer, resources, deadline, root,
                                                { received, securityCode, _ ->
                                                    assertThat(received).isEqualTo(offer)
                                                    code = securityCode
                                                }, {}, { file, receivedPassword, received ->
                                                    val bytes = Files.readAllBytes(file)
                                                    assertThat(BackupStreams.hex(syncSha256(bytes))).isEqualTo(received.packageDigest)
                                                    assertThat(bytes).isEqualTo(encryptedBytes)
                                                    codec.decodeFile(file, receivedPassword, root).use { restored ->
                                                        assertThat(restored.manifestDigest).isEqualTo(received.manifestDigest)
                                                        assertThat(restored.blobs.getValue(BACKUP_ENTRY).open().use { it.readBytes() })
                                                            .isEqualTo(clearBytes)
                                                    }
                                                    didStage = true
                                                })
                                        }
                                    }
                                    assertThat(didStage).isTrue()
                                    checkNotNull(code)
                                }
                                assertThat(sender.await()).isEqualTo(receiverCode)
                            } finally {
                                serverResources.close()
                            }
                        }
                    }
                }
            }
        } finally {
            password.fill('\u0000')
            key.fill(0)
        }
    }

    @Test
    fun `桌面局域网仅列出可用 IPv4 并优先排列物理网卡和私有地址`() {
        val snapshot = DesktopSyncLanProvider().snapshot()
        assertThat(snapshot.summary.addresses).containsExactlyElementsIn(snapshot.addresses.map { it.hostAddress }).inOrder()
        assertThat(snapshot.addresses.size).isAtMost(8)
        assertThat(snapshot.addresses.all { it.address.size == 4 && !it.isLoopbackAddress && !it.isLinkLocalAddress }).isTrue()

        fun candidate(name: String, ip: String, up: Boolean = true, loopback: Boolean = false) =
            DesktopLanAddress(name, InetAddress.getByName(ip), up, loopback, prefixLength = 24)

        val selected = selectDesktopLanAddresses(listOf(
            candidate("bridge0", "192.0.2.8"), candidate("en1", "192.0.2.7"),
            candidate("en0", "10.0.0.4"), candidate("bridge0", "172.23.0.2"),
            candidate("bridge0", "192.168.0.8"), candidate("bridge1", "192.168.0.8"),
            candidate("en2", "169.254.1.2"), candidate("en2", "192.168.0.3", up = false),
            candidate("lo0", "127.0.0.1"), candidate("lo0", "10.0.0.3", loopback = true),
            candidate("en0", "fd00::1"), candidate("en0", "0.0.0.0"), candidate("en0", "224.0.0.1"),
        ))
        assertThat(selected.map { it.address.hostAddress }).containsExactly(
            "10.0.0.4", "192.0.2.7", "172.23.0.2", "192.168.0.8", "192.0.2.8",
        ).inOrder()
    }

    @Test
    fun `Ed25519 密钥在 Room v42 的钥匙串与 SSH 主机间绑定并清理`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val database = handle.database
            val schemaVersion = database.useReaderConnection { connection ->
                connection.usePrepared("PRAGMA user_version") { statement ->
                    check(statement.step()) { "数据库没有返回 schema 版本" }
                    statement.getLong(0)
                }
            }
            assertThat(schemaVersion).isEqualTo(42L)
            val secrets = MemorySecrets()
            val keyDao = database.keychainDao()
            val hostDao = database.sshHostDao()
            val hosts = RoomSshHostStore(hostDao, secrets, keyDao)
            val keychain = DefaultKeychainRepository(keyDao, hostDao, hosts, secrets, SecretGitCredentialStore(secrets), flowOf(emptyList()))
            val item = keychain.generateSshKey("桌面测试密钥", SshKeyType.ED25519, null)
            val stored = checkNotNull(secrets.get(SecretCatalog.keychain(item.ref)))
            try {
                SshPrivateKeyCodec.normalizeImport(stored, null).use { normalized ->
                    val fingerprint = DefaultKeychainRepository.fingerprint(normalized.publicKey)
                    assertThat(normalized.publicKey).startsWith("ssh-ed25519 ")
                    assertThat(item.fingerprintSha256).isEqualTo(fingerprint)
                    assertThat(keyDao.findByFingerprint(fingerprint)?.id).isEqualTo(item.ref)
                }
            } finally { stored.fill(0) }

            val host = SshHost(alias = "desktop-test", hostname = "localhost", username = "tester")
            hosts.saveWithKey(host, item.ref)
            val bound = checkNotNull(hosts.find(host.alias))
            assertThat(bound.keyEntryId).isEqualTo(item.ref)
            assertThat(hostDao.findById(host.id)?.keyEntryId).isEqualTo(item.ref)
            checkNotNull(hosts.credential(bound)).use { credential ->
                SshPrivateKeyCodec.normalizeImport(credential.privateKey, credential.passphrase).use { key ->
                    assertThat(DefaultKeychainRepository.fingerprint(key.publicKey)).isEqualTo(item.fingerprintSha256)
                }
            }
            assertThat(keychain.delete(item.ref)).isInstanceOf(KeychainDeleteResult.InUse::class.java)

            keychain.update(item.ref, KeychainMetadata("已更新密钥"))
            assertThat(keyDao.find(item.ref)?.name).isEqualTo("已更新密钥")
            val passphrase = "合成私钥口令".encodeToByteArray()
            try {
                keychain.changePassphrase(item.ref, passphrase)
                val updatedPassphrase = checkNotNull(secrets.get(SecretCatalog.keychainPassphrase(item.ref)))
                try { assertThat(updatedPassphrase).isEqualTo(passphrase) }
                finally { updatedPassphrase.fill(0) }
            } finally { passphrase.fill(0) }
            assertThat(keyDao.find(item.ref)?.fingerprintSha256).isEqualTo(item.fingerprintSha256)
            hosts.save(bound.copy(port = 2222))
            val updatedHost = checkNotNull(hosts.find(host.alias))
            assertThat(updatedHost.port).isEqualTo(2222)
            assertThat(updatedHost.keyEntryId).isEqualTo(item.ref)
            hosts.delete(host.alias)
            assertThat(hostDao.findById(host.id)).isNull()
            assertThat(keychain.delete(item.ref)).isEqualTo(KeychainDeleteResult.Deleted)
            assertThat(keyDao.find(item.ref)).isNull()
            assertThat(secrets.ids()).isEmpty()
        }
    }

    @Test
    fun `v3 流式加密归档可往返且拒绝错误口令`() {
        val codec = DefaultBackupPackageCodec()
        val archive = root.resolve("backup.bin")
        val content = Random(42).nextBytes(2 * 1024 * 1024)
        val correct = "合成测试口令".toCharArray()
        val wrong = "错误测试口令".toCharArray()
        try {
            val summary = writeBackup(codec, archive, correct, content)
            codec.decodeFile(archive, correct, root).use { restored ->
                assertThat(restored.manifest.formatVersion).isEqualTo(3)
                assertThat(restored.manifest.databaseSchemaVersion).isEqualTo(41)
                assertThat(restored.manifest.encrypted).isTrue()
                assertThat(restored.manifestDigest).isEqualTo(summary.manifestDigest)
                assertThat(restored.blobs.getValue(BACKUP_ENTRY).open().use { it.readBytes() }).isEqualTo(content)
            }
            assertThrows(BackupValidationException::class.java) {
                codec.decodeFile(archive, wrong, root).close()
            }
            val ticket = root.resolve("pending").toFile()
            val cryptor = TestPendingRestoreCryptor()
            val pending = StreamingPendingRestoreStore(ticket, cryptor)
            val tx = "desktop-restore"
            pending.begin(tx)
            pending.stage(tx, archive, correct).let {
                assertThat(it.phase).isEqualTo(PendingRestorePhase.STAGING)
                it.packageSha256.fill(0)
            }
            pending.authorize(tx).packageSha256.fill(0)
            val reopened = StreamingPendingRestoreStore(ticket, cryptor)
            reopened.read(authorizedOnly = true).use { restored ->
                assertThat(restored.metadata.phase).isEqualTo(PendingRestorePhase.STAGED)
                assertThat(restored.openPackage().use { it.readBytes() }).isEqualTo(Files.readAllBytes(archive))
            }
            reopened.clear(tx) {}
            assertThat(reopened.exists()).isFalse()
        } finally {
            correct.fill('\u0000')
            wrong.fill('\u0000')
        }
    }

    @Test
    fun `多实例多协程保存传输日志后留下完整快照且无临时文件`() = runBlocking<Unit> {
        val journal = RemoteTransferJournal(root.toFile())
        val instances = listOf(journal, RemoteTransferJournal(root.toFile()))
        val snapshots = List(16) { writer -> List(3) { index -> record("$writer-$index") } }
        coroutineScope {
            snapshots.mapIndexed { index, records ->
                async(Dispatchers.IO) { repeat(8) { instances[index % instances.size].save(records) } }
            }.awaitAll()
        }
        assertThat(snapshots).contains(journal.load())
        assertThat(journal.directory.list().orEmpty().toList()).containsExactly("journal.json")
    }

    private fun record(id: String) = RemoteTransferJournal.Record(RemoteTransferTask(
        id = id, direction = RemoteTransferDirection.UPLOAD, state = RemoteTransferState.SUCCEEDED,
        mountId = "mount", hostAlias = "desktop-test", fileName = "file.bin", sourceLabel = "本地",
        targetLabel = "远端", mountVirtualPath = "/mount", remoteFullPath = "/file.bin", localTargetPath = null,
        bytesTotal = 12, bytesTransferred = 12, bytesPerSecond = 0, etaSeconds = null,
        overwritePolicy = RemoteOverwritePolicy.REFUSE_DIFFERING, canResume = false, receipt = null,
        errorCode = null, errorMessage = null, sessionId = null, createdAt = 1, updatedAt = 2,
    ))

    private fun writeBackup(codec: DefaultBackupPackageCodec, archive: Path, password: CharArray, bytes: ByteArray) =
        Files.newOutputStream(archive).use { output ->
            codec.encodeTo(BackupSnapshot(
                databaseSchemaVersion = 41, appVersion = "test", layers = setOf(BackupLayer.CORE),
                streamEntries = listOf(
                    BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{}".encodeToByteArray())),
                    BackupSourceEntry(BACKUP_ENTRY, BackupLayer.CORE, BackupBlob.Bytes(bytes)),
                ),
                skills = SkillBackupPartition(emptyMap(), SkillBackupMetadata(directories = listOf("demo"))),
            ), BackupOptions(emptySet(), password = password, encryptPackage = true), output)
        }

    private fun readQr(matrix: Array<BooleanArray>): String {
        val size = matrix.size
        val pixels = IntArray(size * size) { index -> if (matrix[index / size][index % size]) 0xFF000000.toInt() else -1 }
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels)))).text
    }

    private class MemorySecrets : SecretStore {
        private val values = ConcurrentHashMap<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { values.put(id, value.copyOf())?.fill(0) }
        override fun get(id: SecretId) = values[id]?.copyOf()
        override fun contains(id: SecretId) = values.containsKey(id)
        override fun remove(id: SecretId) { values.remove(id)?.fill(0) }
        override fun ids() = values.keys.toSet()
    }

    private class TestPendingRestoreCryptor : PendingRestoreCryptor {
        private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun encrypt(plain: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            return cipher.iv + cipher.doFinal(plain)
        }

        override fun decrypt(encrypted: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, encrypted, 0, 12))
            return cipher.doFinal(encrypted, 12, encrypted.size - 12)
        }
    }

    private companion object { const val BACKUP_ENTRY = "skills/demo/file.bin" }
}
