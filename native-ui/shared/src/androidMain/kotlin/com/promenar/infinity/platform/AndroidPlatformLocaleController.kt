package com.promenar.infinity.platform

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.promenar.infinity.util.LocaleController
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidPlatformLocaleController(context: Context) : PlatformLocaleController {
    private val context = context.safeApplicationContext()
    private val prefs = this.context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
    private val language = MutableStateFlow(prefs.getString("language", "zh") ?: "zh")
    override val languageTag = language.asStateFlow()
    override fun applyLanguage(code: String) {
        val tag = validatedLanguageTag(code)
        if (tag == "en" || tag == "zh") {
            check(LocaleController.setApplicationLanguage(context, tag)) { "无法保存应用语言" }
        } else {
            check(prefs.edit().putString("language", tag).commit()) { "无法保存应用语言" }
            val tags = if (tag == "system") "" else tag
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(tags)
            } else {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tags))
            }
        }
        language.value = tag
    }
    override fun currentLocale(): Locale = if (language.value == "system") {
        android.content.res.Resources.getSystem().configuration.locales[0]
    } else Locale.forLanguageTag(if (language.value == "zh") "zh-CN" else language.value)
}
