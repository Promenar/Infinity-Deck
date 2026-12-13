package com.promenar.infinity.ui.common

import androidx.annotation.DrawableRes
import com.promenar.infinity.R

/** Android 尚未迁移页面与单元测试使用的资源 ID 兼容映射；跨端代码请使用 [localBrandDrawable]。 */
@DrawableRes
internal fun localBrandDrawableRes(
    brand: String,
    rawSource: String? = null,
    secondarySource: String? = null,
): Int? = when (brand) {
    "openai" -> R.drawable.ic_provider_openai
    "anthropic" -> R.drawable.ic_provider_anthropic
    "google" -> if (isGoogleGeminiBrandSource(rawSource, secondarySource)) {
        R.drawable.ic_provider_gemini
    } else {
        R.drawable.ic_provider_google
    }
    "deepseek" -> R.drawable.ic_provider_deepseek
    "qwen" -> R.drawable.ic_provider_qwen
    "mistral" -> R.drawable.ic_provider_mistral
    "kimi" -> R.drawable.ic_provider_kimi
    "zhipu" -> R.drawable.ic_provider_zhipu
    "volcengine" -> R.drawable.ic_provider_doubao
    "baichuan" -> R.drawable.ic_provider_baichuan
    "minimax" -> R.drawable.ic_provider_minimax
    "opencode" -> R.drawable.ic_provider_opencode
    "openrouter" -> R.drawable.ic_provider_openrouter
    "siliconflow" -> R.drawable.ic_provider_siliconflow
    "grok" -> R.drawable.ic_provider_xai
    "cohere" -> R.drawable.ic_provider_cohere
    "ollama" -> R.drawable.ic_provider_ollama
    "meta" -> R.drawable.ic_provider_meta
    "groq" -> R.drawable.ic_provider_groq
    "nvidia" -> R.drawable.ic_provider_nvidia
    "local" -> R.drawable.ic_provider_local
    else -> null
}

/** Android 资源 ID 兼容重载，供尚未迁移的 Android 页面与测试调用。 */
internal fun isMulticolorBrandDrawable(@DrawableRes resId: Int): Boolean =
    resId == R.drawable.ic_provider_gemini
