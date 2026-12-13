package com.promenar.infinity.ui.ssh

import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.tailnet.TailnetHosts
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.data.tailnet.TailnetPhase
import java.util.Locale

/** 编辑面板里“从 Tailscale 选择”的状态：未启用内置 Tailscale 时不显示入口，已启用但未连接时灰显并说明原因。 */
internal enum class SshTailnetAvailability { HIDDEN, DISCONNECTED, CONNECTED }

internal fun sshTailnetAvailability(available: Boolean, phase: TailnetPhase): SshTailnetAvailability = when {
    !available || phase == TailnetPhase.UNAVAILABLE || phase == TailnetPhase.DISABLED -> SshTailnetAvailability.HIDDEN
    phase == TailnetPhase.RUNNING -> SshTailnetAvailability.CONNECTED
    else -> SshTailnetAvailability.DISCONNECTED
}

/** 可导入的 tailnet 设备：[address] 为填入主机名的 tailnet IP；[existingAlias] 为已指向该设备的 SSH 主机。 */
internal data class SshTailnetCandidate(val peer: TailnetPeer, val address: String, val existingAlias: String?)

/** 选中设备后的编辑面板字段：主机名填 tailnet IP，主机 ID 留空时按设备名生成。 */
internal fun SshHostEditorFieldsTarget.applyTailnetCandidate(candidate: SshTailnetCandidate) {
    hostname = candidate.address
    tailnetPeer = candidate.peer
}

/** [applyTailnetCandidate] 写入的字段；由编辑面板的字段类实现，便于单元测试。 */
internal interface SshHostEditorFieldsTarget {
    var hostname: String
    var tailnetPeer: TailnetPeer?
}

/** 表单只传递非秘密配置；认证材料仅以存在性参与校验。 */
internal data class SshHostDraft(
    val alias: String,
    val hostname: String,
    val port: String,
    val username: String,
    val authType: SshAuthType,
    val keepTerminal: Boolean,
    val forwarding: Boolean,
    val localPort: String,
    val forwardHost: String,
    val forwardPort: String,
    /** 从 tailnet 选择设备时为设备名：主机 ID 留空时按它生成，而不是按填入的 IP。 */
    val aliasSeed: String? = null,
) {
    /**
     * 新建主机且主机 ID 留空时按 [aliasSeed]（没有时按主机名）生成；[takenAliases] 为已有主机 ID，新建时不得重复。
     * 主机 ID 规则不放宽，生成值本身满足同一规则。
     */
    fun toHost(
        existing: SshHost?,
        hasPrivateKey: Boolean,
        hasPassword: Boolean,
        generate: Boolean,
        takenAliases: Set<String> = emptySet(),
    ): SshHost {
        val safeAlias = alias.trim().ifEmpty {
            if (existing == null) suggestAlias(aliasSeed ?: hostname, takenAliases).orEmpty() else ""
        }
        val safeHost = hostname.trim()
        val safeUsername = username.trim()
        val parsedPort = port.trim().toIntOrNull()
        val parsedLocal = localPort.trim().toIntOrNull()
        val parsedForward = forwardPort.trim().toIntOrNull()
        val safeForwardHost = forwardHost.trim().ifEmpty { "127.0.0.1" }
        val effectiveAuth = if (generate) SshAuthType.KEY else authType
        when {
            !ALIAS.matches(safeAlias) -> invalid("SSH_ALIAS_INVALID")
            existing != null && existing.alias != safeAlias -> invalid("SSH_ALIAS_IMMUTABLE")
            existing == null && safeAlias in takenAliases -> invalid("SSH_ALIAS_TAKEN")
            !safeHost.validHost() -> invalid("SSH_HOST_INVALID")
            parsedPort == null || parsedPort !in 1..65535 -> invalid("SSH_PORT_INVALID")
            safeUsername.isBlank() || safeUsername.any(Char::isISOControl) -> invalid("SSH_USERNAME_INVALID")
            !safeForwardHost.validHost() -> invalid("SSH_FORWARD_INVALID")
            forwarding && (parsedLocal == null || parsedLocal !in 1..65535 ||
                parsedForward == null || parsedForward !in 1..65535) -> invalid("SSH_FORWARD_INVALID")
            !generate && (existing == null || existing.authType != effectiveAuth) &&
                effectiveAuth == SshAuthType.KEY && !hasPrivateKey -> invalid("SSH_KEY_REQUIRED")
            !generate && (existing == null || existing.authType != effectiveAuth) &&
                effectiveAuth == SshAuthType.PASSWORD && !hasPassword -> invalid("SSH_PASSWORD_REQUIRED")
        }
        return (existing ?: SshHost(alias = safeAlias, hostname = safeHost, username = safeUsername)).copy(
            alias = safeAlias,
            hostname = safeHost,
            port = parsedPort!!,
            username = safeUsername,
            authType = effectiveAuth,
            keepTerminal = keepTerminal,
            localForwardPort = if (forwarding) parsedLocal else null,
            forwardHost = safeForwardHost,
            forwardPort = if (forwarding) parsedForward else null,
        )
    }

    private fun String.validHost(): Boolean = isNotBlank() && none { it.isWhitespace() || it.isISOControl() }
    private fun invalid(code: String): Nothing = throw SshInputException(code)

    companion object {
        private val ALIAS = Regex("^[a-z][a-z0-9_-]{0,47}$")
        private const val ALIAS_MAX = 48

        /** 输入框只做小写化；其余字符原样保留，由保存时的规则校验给出提示。 */
        fun normalizeAliasInput(value: String): String = value.lowercase(Locale.ROOT)

        /**
         * 由主机名生成主机 ID：域名取第一段（`fnos.tail1.ts.net` → `fnos`），IP 字面量整体保留并加 `host-` 前缀；
         * 非法字符折叠为 `-`，与已有主机 ID 冲突时追加序号。主机名为空或无可用字符时返回 null。
         */
        fun suggestAlias(hostname: String, takenAliases: Set<String> = emptySet()): String? {
            val name = TailnetHosts.normalize(hostname)
            if (name.isEmpty()) return null
            val isAddress = TailnetHosts.parseAddressLiteral(name) != null
            val source = if (isAddress) name else name.substringBefore('.')
            val slug = source.replace(Regex("[^a-z0-9_-]+"), "-").trim('-', '_')
            if (slug.isEmpty()) return null
            val base = (if (isAddress || !slug.first().isLetter()) "host-$slug" else slug).take(ALIAS_MAX).trimEnd('-', '_')
            if (base !in takenAliases) return base
            return (2..999).asSequence().map { index ->
                val suffix = "-$index"
                base.take(ALIAS_MAX - suffix.length).trimEnd('-', '_') + suffix
            }.firstOrNull { it !in takenAliases }
        }
    }
}
