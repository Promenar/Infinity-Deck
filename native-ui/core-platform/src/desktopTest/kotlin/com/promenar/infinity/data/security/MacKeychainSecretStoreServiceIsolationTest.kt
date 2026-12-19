package com.promenar.infinity.data.security

import com.promenar.infinity.desktop.MacKeychainSecretStore
import com.promenar.infinity.desktop.SecurityCliResult
import com.promenar.infinity.desktop.SecurityCliRunner
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.HexFormat

class MacKeychainSecretStoreServiceIsolationTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `公开构造保持 Infinity Deck 默认 service 且支持独立应用传入自定义 service`() {
        val defaultStore = MacKeychainSecretStore(directory.resolve("deck-index.json").toFile())
        assertEquals("work.infinityware.infinity-deck.secrets", MacKeychainSecretStore.DEFAULT_SERVICE)
        assertEquals(MacKeychainSecretStore.DEFAULT_SERVICE, defaultStore.service)

        val voiceStore = MacKeychainSecretStore(
            indexFile = directory.resolve("voice-index.json").toFile(),
            service = "work.infinityware.infinity-voice.secrets",
        )
        assertEquals("work.infinityware.infinity-voice.secrets", voiceStore.service)
    }

    @Test
    fun `不同 service 命名空间的钥匙串读写删除与进程内缓存彻底隔离`() {
        val runner = NamespacedSecurityCli()
        val keychainFile = directory.resolve("shared.keychain-db").toFile()
        val deckStore = MacKeychainSecretStore(
            indexFile = directory.resolve("deck-secrets.json").toFile(),
            keychainFile = keychainFile,
            runner = runner,
        )
        val voiceStore = MacKeychainSecretStore(
            indexFile = directory.resolve("voice-secrets.json").toFile(),
            keychainFile = keychainFile,
            runner = runner,
            service = "work.infinityware.infinity-voice.secrets",
        )
        val sharedId = SecretId("provider_api_key:shared-account")

        deckStore.put(sharedId, "deck-secret".encodeToByteArray())
        voiceStore.put(sharedId, "voice-secret".encodeToByteArray())

        assertArrayEquals("deck-secret".encodeToByteArray(), deckStore.get(sharedId))
        assertArrayEquals("voice-secret".encodeToByteArray(), voiceStore.get(sharedId))
        assertTrue(deckStore.contains(sharedId))
        assertTrue(voiceStore.contains(sharedId))
        assertEquals(
            setOf(
                "work.infinityware.infinity-deck.secrets",
                "work.infinityware.infinity-voice.secrets",
            ),
            runner.servicesSeen,
        )

        // 删除其中一个应用命名空间下的同 ID 密钥，不影响另一应用的持久化数据与进程内缓存。
        voiceStore.remove(sharedId)
        assertFalse(voiceStore.contains(sharedId))
        assertNull(voiceStore.get(sharedId))
        assertTrue(deckStore.contains(sharedId))
        assertArrayEquals("deck-secret".encodeToByteArray(), deckStore.get(sharedId))

        // 重建实例穿透缓存重新从底层钥匙串读取，仍然互不干扰。
        val reopenedDeck = MacKeychainSecretStore(
            indexFile = directory.resolve("deck-secrets.json").toFile(),
            keychainFile = keychainFile,
            runner = NamespacedSecurityCli(runner.snapshot()),
        )
        assertArrayEquals("deck-secret".encodeToByteArray(), reopenedDeck.get(sharedId))
    }

    @Test
    fun `空白或包含控制字符的 service 在构造时立即拒绝`() {
        val index = directory.resolve("invalid-index.json").toFile()
        assertThrows<IllegalArgumentException> {
            MacKeychainSecretStore(indexFile = index, service = "   ")
        }
        assertThrows<IllegalArgumentException> {
            MacKeychainSecretStore(indexFile = index, service = "work.infinityware\nvoice")
        }
    }

    private class NamespacedSecurityCli(
        initial: Map<Pair<String, String>, ByteArray> = emptyMap(),
    ) : SecurityCliRunner {
        private val entries = initial.mapValuesTo(mutableMapOf()) { it.value.copyOf() }
        val servicesSeen = linkedSetOf<String>()

        fun snapshot(): Map<Pair<String, String>, ByteArray> =
            entries.mapValues { it.value.copyOf() }

        override fun run(args: List<String>, stdin: ByteArray?): SecurityCliResult = when (args.first()) {
            "-i" -> {
                val line = checkNotNull(stdin).decodeToString()
                val service = extractQuotedOption(line, "-s")
                val account = extractQuotedOption(line, "-a")
                val hex = line.substringAfter(" -X \"").substringBefore('"')
                servicesSeen += service
                entries.put(service to account, HexFormat.of().parseHex(hex))?.fill(0)
                SecurityCliResult(0)
            }
            "find-generic-password" -> {
                val service = optionValue(args, "-s")
                val account = optionValue(args, "-a")
                servicesSeen += service
                val stored = entries[service to account]
                if (stored == null) {
                    SecurityCliResult(44)
                } else {
                    SecurityCliResult(0, if ("-w" in args) stored.copyOf() else ByteArray(0))
                }
            }
            "delete-generic-password" -> {
                val service = optionValue(args, "-s")
                val account = optionValue(args, "-a")
                servicesSeen += service
                val removed = entries.remove(service to account)
                if (removed == null) {
                    SecurityCliResult(44)
                } else {
                    removed.fill(0)
                    SecurityCliResult(0)
                }
            }
            else -> error("未预期的钥匙串命令: ${args.first()}")
        }

        private fun optionValue(args: List<String>, flag: String): String {
            val idx = args.indexOf(flag)
            check(idx >= 0 && idx + 1 < args.size) { "缺少参数 $flag" }
            return args[idx + 1]
        }

        private fun extractQuotedOption(command: String, flag: String): String {
            val marker = " $flag \""
            val start = command.indexOf(marker)
            check(start >= 0) { "命令缺少 $flag: $command" }
            val contentStart = start + marker.length
            val sb = StringBuilder()
            var index = contentStart
            while (index < command.length) {
                val ch = command[index]
                if (ch == '\\' && index + 1 < command.length) {
                    sb.append(command[index + 1])
                    index += 2
                } else if (ch == '"') {
                    return sb.toString()
                } else {
                    sb.append(ch)
                    index++
                }
            }
            error("引号未闭合: $command")
        }
    }
}
