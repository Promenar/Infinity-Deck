package com.promenar.infinity.platform

import com.promenar.infinity.util.LocaleStore
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DesktopPlatformLocaleController(
    private val store: KeyValueStore? = null,
    private val systemLocale: Locale = Locale.getDefault(),
) : PlatformLocaleController {
    private val language = MutableStateFlow(
        readStoredLanguage(),
    )
    override val languageTag = language.asStateFlow()

    init {
        Locale.setDefault(currentLocale())
    }

    override fun applyLanguage(code: String) {
        val tag = validatedLanguageTag(code)
        store?.edit(commit = true) { putString(LocaleStore.KEY_LANGUAGE, tag) }
        publish(tag)
    }

    internal fun reload() {
        if (store != null) publish(readStoredLanguage())
    }

    private fun readStoredLanguage(): String =
        runCatching { validatedLanguageTag(store?.getString(LocaleStore.KEY_LANGUAGE, "system") ?: "system") }
            .getOrDefault("system")

    private fun publish(tag: String) {
        if (language.value == tag) return
        Locale.setDefault(resolveDesktopLocale(tag, systemLocale))
        language.value = tag
    }

    override fun currentLocale(): Locale = resolveDesktopLocale(language.value, systemLocale)
}

/**
 * 将应用语言标签归一化为 Compose Resources 可精确匹配的 JVM [Locale]：
 * - 中文资源目录为 `values-zh-rCN`（要求 `LanguageQualifier("zh")` + `RegionQualifier("CN")` 且无 ScriptQualifier），
 *   设置项保存的裸 `"zh"` 以及 macOS 系统常见区域（如 `zh_Hans_US`、`zh_CN_#Hans`）必须统一映射到 [Locale.SIMPLIFIED_CHINESE]；
 * - 英文裸标签 `"en"` 映射为 [Locale.US]，稳定命中默认英文资源。
 */
internal fun resolveDesktopLocale(tag: String, systemLocale: Locale): Locale {
    val raw = if (tag == "system") systemLocale else Locale.forLanguageTag(tag)
    return when {
        raw.language.equals("zh", ignoreCase = true) -> Locale.SIMPLIFIED_CHINESE
        raw.language.equals("en", ignoreCase = true) && raw.country.isEmpty() -> Locale.US
        raw.language.isEmpty() -> Locale.US
        else -> raw
    }
}
