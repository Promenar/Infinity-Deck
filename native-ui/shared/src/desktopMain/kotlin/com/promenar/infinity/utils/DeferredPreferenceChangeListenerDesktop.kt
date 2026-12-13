package com.promenar.infinity.utils

import com.promenar.infinity.platform.LegacyPreferences

actual interface PlatformPreferenceChangeListener {
    actual fun onSharedPreferenceChanged(sharedPreferences: LegacyPreferences?, key: String?)
}
