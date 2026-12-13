package com.promenar.infinity.utils

import android.content.SharedPreferences

actual interface PlatformPreferenceChangeListener : SharedPreferences.OnSharedPreferenceChangeListener {
    actual override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?)
}
