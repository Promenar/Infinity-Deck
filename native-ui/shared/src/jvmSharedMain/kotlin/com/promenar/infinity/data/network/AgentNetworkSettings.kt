package com.promenar.infinity.data.network

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore

/** 应用启动时移除已停用的网络偏好。 */
class AgentNetworkSettings(preferences: KeyValueStore) {
    constructor(preferences: LegacyPreferences) : this(preferences.asKeyValueStore(PREFERENCES_NAME))

    init {
        preferences.edit().remove("script_lan_hosts").apply()
    }

    companion object {
        const val PREFERENCES_NAME = "infinity_settings"
    }
}
