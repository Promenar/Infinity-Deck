package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.platform.KeyValueStore
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UserProfileSettingsViewModel(
    private val preferences: KeyValueStore,
    private val defaultName: () -> String,
    private val avatars: AvatarStore? = null,
    remoteChanges: Flow<Long>? = null,
) : ViewModel() {
    private val name = MutableStateFlow(defaultName())
    val userName = name.asStateFlow()

    private val avatar = MutableStateFlow<String?>(null)
    val userAvatar = avatar.asStateFlow()

    private val showsBrand = MutableStateFlow(false)
    val profilePrefersBrand = showsBrand.asStateFlow()

    init {
        refresh()
        if (remoteChanges != null) viewModelScope.launch {
            remoteChanges.collect { refresh() }
        }
    }

    fun refresh(showBrand: Boolean = preferences.getBoolean("profile_show_brand", false)) {
        val fallback = defaultName()
        name.value = preferences.getString("user_name", fallback) ?: fallback
        avatar.value = preferences.getString("user_avatar")
        showsBrand.value = showBrand
    }

    fun updateUserName(value: String) {
        preferences.edit().putString("user_name", value).apply()
        name.value = value
    }

    fun setProfilePrefersBrand(prefersBrand: Boolean) {
        preferences.edit().putBoolean("profile_show_brand", prefersBrand).apply()
        showsBrand.value = prefersBrand
    }

    fun clearAvatar() {
        preferences.edit().remove("user_avatar").apply()
        avatar.value = null
    }

    internal fun useImportedAvatar(localPath: String) {
        val edit = preferences.edit().putString("user_avatar", localPath)
        if (showsBrand.value) edit.putBoolean("profile_show_brand", false)
        edit.apply()
        avatar.value = localPath
        showsBrand.value = false
    }

    suspend fun importAvatar(mimeType: String?, openInput: () -> InputStream?): Boolean = withContext(Dispatchers.IO) {
        val file = checkNotNull(avatars) { "头像存储未初始化" }.save(mimeType, "user-avatar", openInput)
            ?: return@withContext false
        useImportedAvatar(file)
        true
    }
}
