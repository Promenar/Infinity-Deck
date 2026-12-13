package com.promenar.infinity.platform

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DesktopPlatformLocaleController(private val store: KeyValueStore? = null) : PlatformLocaleController {
    private val systemLocale = Locale.getDefault()
    private val language = MutableStateFlow(validatedLanguageTag(store?.getString("language", "system") ?: "system"))
    override val languageTag = language.asStateFlow()
    init { Locale.setDefault(currentLocale()) }
    override fun applyLanguage(code: String) {
        val tag = validatedLanguageTag(code)
        store?.edit(commit = true) { putString("language", tag) }
        Locale.setDefault(if (tag == "system") systemLocale else Locale.forLanguageTag(tag))
        language.value = tag
    }
    override fun currentLocale(): Locale = if (language.value == "system") systemLocale else Locale.forLanguageTag(language.value)
}
