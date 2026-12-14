package com.promenar.infinity.data.repository

import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.UserDefinedFileAttributeView
import java.security.MessageDigest
import java.util.UUID

/** 跨进程身份只编码随机 nonce 与 inode；设备号只可用于存活句柄的瞬时校验。 */
object PersistentFileIdentity {
    private val uuid = PersistentFileIdentityFormat.nonce
    private val identity = PersistentFileIdentityFormat.identity
    private val legacyFileKey = Regex("\\(dev=[0-9a-fA-F]+,ino=[0-9]+\\)")
    private const val ATTRIBUTE = "infinity_persistent_identity"
    private const val LEGACY_ATTRIBUTE = "nexara_persistent_identity"

    fun inode(fileKey: Any?): String {
        val raw = fileKey?.toString() ?: throw SecurityException("文件系统缺少 inode 身份")
        val value = Regex("(?:\\(dev=[^,()]+,ino=|ino=)([0-9]+)\\)?").matchEntire(raw)?.groupValues?.get(1)
            ?: throw SecurityException("文件系统 inode 身份格式无效")
        val number = value.toBigInteger()
        if (number.signum() <= 0 || number.bitLength() > 64) throw SecurityException("文件系统 inode 身份无效")
        return "ino=$number"
    }

    fun encode(nonce: String, fileKey: Any?): String {
        requireNonce(nonce)
        return "nx1:$nonce|${digest(inode(fileKey))}"
    }

    fun nonce(value: String): String = identity.matchEntire(value)?.groupValues?.get(1)
        ?: throw SecurityException("持久身份格式无效")

    fun isValid(value: String): Boolean = identity.matches(value)

    fun marker(nonce: String, fileKey: Any?): String {
        requireNonce(nonce)
        return "nx1:$nonce\n${inode(fileKey)}"
    }

    fun parseMarker(value: String): Pair<String, String> {
        parseLegacyMarker(value)?.let { return it.first to inode(it.second) }
        val parts = value.split('\n')
        if (parts.size != 2 || !parts[0].startsWith("nx1:")) throw SecurityException("持久身份标记格式无效")
        val nonce = parts[0].removePrefix("nx1:")
        requireNonce(nonce)
        val key = inode(parts[1])
        if (key != parts[1]) throw SecurityException("持久身份 inode 编码无效")
        return nonce to key
    }

    /** 保留旧标记的完整 fileKey 原文，供旧数据库摘要核验；持久目录比较只使用 inode。 */
    internal fun parseLegacyMarker(value: String): Pair<String, String>? {
        val parts = value.split('\n')
        if (parts.size != 2 || !uuid.matches(parts[0]) || !legacyFileKey.matches(parts[1])) return null
        try { inode(parts[1]) } catch (_: SecurityException) { return null }
        return parts[0] to parts[1]
    }

    fun verifyMarker(value: String, fileKey: Any?): String {
        val proof = parseMarker(value)
        if (proof.second != inode(fileKey)) throw SecurityException("持久身份标记与 inode 不匹配")
        return encode(proof.first, fileKey)
    }

    /** 不支持 nonce 属性时失败关闭，不用路径、设备号或时间戳替代目录身份。 */
    fun read(path: Path): String {
        val before = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (before.isSymbolicLink || (!before.isDirectory && !before.isRegularFile)) {
            throw SecurityException("持久身份只接受普通文件或目录")
        }
        val result = readPlatformPersistentIdentity(path, before) ?: readNio(path, before)
        val after = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (before.fileKey() != after.fileKey()) throw SecurityException("持久身份节点在读取期间被替换")
        return result
    }

    /** 预检只能读取；恢复目录可能只有内置标记，交给调用方核验。 */
    internal fun readExistingNio(path: Path): String? {
        val before = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!before.isDirectory || before.isSymbolicLink) throw SecurityException("工作区根不是普通目录")
        val view = Files.getFileAttributeView(path, UserDefinedFileAttributeView::class.java, NOFOLLOW_LINKS)
            ?: return null
        val nonce = synchronized(this) { readNonceAttributes(view) }
        val after = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (before.fileKey() != after.fileKey()) throw SecurityException("工作区根身份在读取期间发生变化")
        return nonce?.let { encode(it, before.fileKey()) }
    }

    private fun readNonceAttributes(view: UserDefinedFileAttributeView): String? {
        val attributes = view.list()
        fun readAttribute(name: String): String {
            if (view.size(name) != 36) throw SecurityException("持久 nonce 属性长度无效")
            val bytes = ByteBuffer.allocate(36)
            if (view.read(name, bytes) != 36) throw SecurityException("持久 nonce 属性读取不完整")
            return String(bytes.array(), Charsets.US_ASCII)
        }
        val current = ATTRIBUTE.takeIf { it in attributes }?.let(::readAttribute)
        val legacy = LEGACY_ATTRIBUTE.takeIf { it in attributes }?.let(::readAttribute)
        if (current != null && legacy != null && current != legacy) throw SecurityException("新旧持久 nonce 属性冲突")
        return current ?: legacy
    }

    private fun readNio(path: Path, before: BasicFileAttributes): String {
        val view = Files.getFileAttributeView(path, UserDefinedFileAttributeView::class.java, NOFOLLOW_LINKS)
            ?: throw UnsupportedOperationException("文件系统不支持持久 nonce 属性")
        return synchronized(this) {
            val attributes = view.list()
            if (ATTRIBUTE !in attributes && LEGACY_ATTRIBUTE !in attributes) {
                view.write(ATTRIBUTE, ByteBuffer.wrap(UUID.randomUUID().toString().toByteArray(Charsets.US_ASCII)))
            }
            encode(readNonceAttributes(view) ?: throw SecurityException("持久 nonce 属性缺失"), before.fileKey())
        }
    }

    internal fun readFd(fd: Int, fileKey: Any?): String = readPlatformPersistentIdentityFromFd(fd, fileKey)

    /** 读取方也同步可见属性，覆盖另一进程写入后尚未完成 fsync 的窗口。 */
    internal fun claimPersistentNonce(
        read: () -> String?,
        create: (String) -> Unit,
        sync: () -> Unit,
        newNonce: () -> String = { UUID.randomUUID().toString() },
    ): String {
        var nonce = read()
        if (nonce == null) {
            val candidate = newNonce()
            try { create(candidate) }
            catch (failure: java.io.IOException) {
                nonce = read() ?: throw failure
                if (nonce == candidate) throw failure
            }
            nonce = nonce ?: read()
        }
        val actual = nonce ?: throw SecurityException("持久 nonce 属性写入后不可读")
        requireNonce(actual)
        sync()
        return actual
    }

    private fun requireNonce(value: String) {
        if (!uuid.matches(value)) throw SecurityException("持久 nonce 格式无效")
    }

    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.US_ASCII)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

internal expect fun readPlatformPersistentIdentity(path: Path, before: BasicFileAttributes): String?
internal expect fun readPlatformPersistentIdentityFromFd(fd: Int, fileKey: Any?): String
