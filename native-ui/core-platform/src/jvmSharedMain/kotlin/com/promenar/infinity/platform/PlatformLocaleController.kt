package com.promenar.infinity.platform

import java.util.Locale
import kotlinx.coroutines.flow.StateFlow

interface PlatformLocaleController {
    /** system 表示跟随系统，其他值为有效的 BCP 47 标签。 */
    val languageTag: StateFlow<String>
    fun applyLanguage(code: String)
    fun currentLocale(): Locale
}
/** 校验并规范化语言标签；`system` 原样返回，其他值须为有效 BCP 47 标签。 */
fun validatedLanguageTag(code: String): String {
    if (code == "system") return code
    require(code.isNotBlank()) { "语言标签不能为空" }
    return Locale.Builder().setLanguageTag(code).build().toLanguageTag().also {
        require(it != "und") { "语言标签无效" }
    }
}
