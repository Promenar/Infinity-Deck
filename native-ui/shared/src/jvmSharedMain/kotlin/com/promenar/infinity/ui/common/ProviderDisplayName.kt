package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.provider_models_default_provider
import org.jetbrains.compose.resources.stringResource

/** 旧版本保存本地推理提供商时写入的名称。 */
private const val LEGACY_LOCAL_PROVIDER_NAME = "本地模型"

/** 模型缺少提供商信息时写入的历史占位名，只在不知道协议时视为未命名。 */
private val LEGACY_UNKNOWN_PROVIDER_NAMES = setOf("Cloud", "Provider")

internal sealed interface ProviderDisplayKey {
    data class Custom(val name: String) : ProviderDisplayKey
    data class Protocol(val protocol: ProtocolType) : ProviderDisplayKey
    data object Default : ProviderDisplayKey
}

internal fun resolveProviderDisplayKey(name: String, protocol: ProtocolType?): ProviderDisplayKey {
    val trimmed = name.trim()
    val defaultProtocol = when {
        trimmed.isEmpty() -> protocol
        trimmed == LEGACY_LOCAL_PROVIDER_NAME -> ProtocolType.Local
        protocol == null && trimmed in LEGACY_UNKNOWN_PROVIDER_NAMES -> null
        else -> ProtocolType.fromLegacyDisplayName(trimmed) ?: return ProviderDisplayKey.Custom(name)
    }
    return defaultProtocol?.let(ProviderDisplayKey::Protocol) ?: ProviderDisplayKey.Default
}

/**
 * 提供商在界面上的名称（跨端非组合解析重载）。
 *
 * 未命名提供商的名称在存储里是空串或旧版本写入的默认名（协议的历史显示名、“本地模型”），
 * 这些默认名按当前语言显示为协议名称；用户自己起的名称原样返回。
 */
fun providerDisplayName(
    name: String,
    protocol: ProtocolType?,
    protocolLabel: (ProtocolType) -> String,
    defaultLabel: String,
): String = when (val key = resolveProviderDisplayKey(name, protocol)) {
    is ProviderDisplayKey.Custom -> key.name
    is ProviderDisplayKey.Protocol -> protocolLabel(key.protocol)
    ProviderDisplayKey.Default -> defaultLabel
}

@Composable
fun providerDisplayName(name: String, protocol: ProtocolType?): String = when (val key = resolveProviderDisplayKey(name, protocol)) {
    is ProviderDisplayKey.Custom -> key.name
    is ProviderDisplayKey.Protocol -> key.protocol.label()
    ProviderDisplayKey.Default -> stringResource(Res.string.provider_models_default_provider)
}

/** 名称是否为未命名提供商的存储形态；表单据此把名称输入框留空。 */
fun isDefaultProviderName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.isEmpty() || trimmed == LEGACY_LOCAL_PROVIDER_NAME || ProtocolType.fromLegacyDisplayName(trimmed) != null
}
