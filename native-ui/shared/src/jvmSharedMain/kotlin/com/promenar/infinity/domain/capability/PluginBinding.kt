package com.promenar.infinity.domain.capability

import kotlinx.serialization.Serializable

/** 用户同意的是已核验的具体版本。目录有更新时，旧版仍可用，系统换包后必须重新启用。 */
@Serializable
internal data class PluginBinding(val entry: PluginEntry, val enabled: Boolean, val first: Long = 0, val updated: Long = 0) {
    fun active(current: PluginEntry?, installed: Long?, installedAt: Long = 0, updatedAt: Long = 0): PluginEntry? {
        if (first != installedAt || updated != updatedAt) return null
        if (!enabled || current == null || installed != entry.versionCode) return null
        if (entry.id != current.id || current.packageName != entry.packageName ||
            current.certSha256 != entry.certSha256 || current.versionCode < entry.versionCode ||
            current.versionCode == entry.versionCode && current.sha256 != entry.sha256
        ) return null
        return entry
    }
}
