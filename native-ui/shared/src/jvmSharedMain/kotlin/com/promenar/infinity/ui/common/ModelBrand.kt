package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ic_provider_anthropic
import com.promenar.infinity.resources.ic_provider_baichuan
import com.promenar.infinity.resources.ic_provider_cohere
import com.promenar.infinity.resources.ic_provider_deepseek
import com.promenar.infinity.resources.ic_provider_doubao
import com.promenar.infinity.resources.ic_provider_gemini
import com.promenar.infinity.resources.ic_provider_google
import com.promenar.infinity.resources.ic_provider_groq
import com.promenar.infinity.resources.ic_provider_kimi
import com.promenar.infinity.resources.ic_provider_local
import com.promenar.infinity.resources.ic_provider_meta
import com.promenar.infinity.resources.ic_provider_minimax
import com.promenar.infinity.resources.ic_provider_mistral
import com.promenar.infinity.resources.ic_provider_nvidia
import com.promenar.infinity.resources.ic_provider_ollama
import com.promenar.infinity.resources.ic_provider_openai
import com.promenar.infinity.resources.ic_provider_opencode
import com.promenar.infinity.resources.ic_provider_openrouter
import com.promenar.infinity.resources.ic_provider_qwen
import com.promenar.infinity.resources.ic_provider_siliconflow
import com.promenar.infinity.resources.ic_provider_xai
import com.promenar.infinity.resources.ic_provider_zhipu
import com.promenar.infinity.ui.theme.infinityBrandAccentColor
import java.net.URI
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val KNOWN_BRAND_SVG_KEYS = setOf(
    "ai21", "anthropic", "cohere", "deepseek", "google", "grok", "groq", "kimi", "meta",
    "minimax", "mistral", "moonshot", "nvidia", "ollama", "openai", "openrouter", "perplexity",
    "qwen", "sensenova", "volcengine", "xai", "zhipu",
)

/**
 * 模型 ID / family / 提供商名 → 品牌资产键映射。
 * 常见品牌优先同步渲染内置矢量 Drawable，其余通过 composeResources/files/model_brands/ 下的 Lobe Icons SVG 渲染。
 */
object ModelBrandResolver {
    private val rules = listOf(
        "opencode" to "opencode",
        "openrouter" to "openrouter",
        "siliconflow" to "siliconflow",
        "siliconcloud" to "siliconflow",
        "deepseek" to "deepseek",
        "sensenova" to "sensenova",
        "claude" to "anthropic",
        "anthropic" to "anthropic",
        "gemini" to "google",
        "gemma" to "google",
        "lyria" to "google",
        "veo" to "google",
        "google" to "google",
        "gpt" to "openai",
        "codex" to "openai",
        "chatgpt" to "openai",
        "openai" to "openai",
        "glm" to "zhipu",
        "chatglm" to "zhipu",
        "zhipu" to "zhipu",
        "bigmodel" to "zhipu",
        "z.ai" to "zhipu",
        "智谱" to "zhipu",
        "doubao" to "volcengine",
        "seed" to "volcengine",
        "volcengine" to "volcengine",
        "volces" to "volcengine",
        "豆包" to "volcengine",
        "方舟" to "volcengine",
        "kimi" to "kimi",
        "moonshot" to "kimi",
        "minimax" to "minimax",
        "minimaxi" to "minimax",
        "abab" to "minimax",
        "qwen" to "qwen",
        "qwq" to "qwen",
        "dashscope" to "qwen",
        "bailian" to "qwen",
        "通义" to "qwen",
        "百炼" to "qwen",
        "baichuan" to "baichuan",
        "百川" to "baichuan",
        "llama" to "meta",
        "mistral" to "mistral",
        "ministral" to "mistral",
        "mixtral" to "mistral",
        "grok" to "grok",
        "xai" to "grok",
        "groq" to "groq",
        "nemotron" to "nvidia",
        "nvidia" to "nvidia",
        "command" to "cohere",
        "cohere" to "cohere",
        "jamba" to "ai21",
        "ai21" to "ai21",
        "ollama" to "ollama",
        "local" to "local",
        "本地" to "local",
    )

    val knownBrands: Set<String> = rules.map { it.second }.toSet()

    private const val BRAND_CACHE_MAX_ENTRIES = 512
    private const val BRAND_CACHE_MISS = ""
    private val singleSourceCache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > BRAND_CACHE_MAX_ENTRIES
    }

    private fun resolveSingle(trimmed: String): String? {
        synchronized(singleSourceCache) {
            singleSourceCache[trimmed]?.let { cached ->
                return cached.takeIf { it.isNotEmpty() }
            }
        }
        val resolved = resolveSingleUncached(trimmed)
        synchronized(singleSourceCache) {
            singleSourceCache[trimmed] = resolved ?: BRAND_CACHE_MISS
        }
        return resolved
    }

    private fun resolveSingleUncached(trimmed: String): String? {
        if ("://" in trimmed) {
            val host = runCatching { URI(trimmed).host }.getOrNull()?.lowercase()
            if (!host.isNullOrBlank()) {
                for ((needle, brand) in rules) {
                    if (needle in host) return brand
                }
            }
        }
        val source = trimmed.lowercase()
        for ((needle, brand) in rules) {
            if (needle in source) return brand
        }
        return null
    }

    /** 依次在给定的来源字符串（模型 ID、family、提供商名称、地址等）中查找品牌键；URL 先按主机名匹配再退回完整串，避免路径中的 `/anthropic` 劫持 MiniMax/智谱/百炼。 */
    fun brandKey(vararg sources: String?): String? {
        for (raw in sources) {
            val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            resolveSingle(trimmed)?.let { return it }
        }
        return null
    }
}

internal fun isGoogleGeminiBrandSource(rawSource: String? = null, secondarySource: String? = null): Boolean {
    val primaryLower = rawSource?.lowercase().orEmpty()
    val secondaryLower = secondarySource?.lowercase().orEmpty()
    return (rawSource == null && secondarySource == null) || "gemini" in primaryLower || "gemini" in secondaryLower
}

/** 同步矢量 DrawableResource 映射：避免异步图片加载延迟导致列表或预览显示白块或首字回退。 */
internal fun localBrandDrawable(
    brand: String,
    rawSource: String? = null,
    secondarySource: String? = null,
): DrawableResource? = when (brand) {
    "openai" -> Res.drawable.ic_provider_openai
    "anthropic" -> Res.drawable.ic_provider_anthropic
    "google" -> if (isGoogleGeminiBrandSource(rawSource, secondarySource)) {
        Res.drawable.ic_provider_gemini
    } else {
        Res.drawable.ic_provider_google
    }
    "deepseek" -> Res.drawable.ic_provider_deepseek
    "qwen" -> Res.drawable.ic_provider_qwen
    "mistral" -> Res.drawable.ic_provider_mistral
    "kimi" -> Res.drawable.ic_provider_kimi
    "zhipu" -> Res.drawable.ic_provider_zhipu
    "volcengine" -> Res.drawable.ic_provider_doubao
    "baichuan" -> Res.drawable.ic_provider_baichuan
    "minimax" -> Res.drawable.ic_provider_minimax
    "opencode" -> Res.drawable.ic_provider_opencode
    "openrouter" -> Res.drawable.ic_provider_openrouter
    "siliconflow" -> Res.drawable.ic_provider_siliconflow
    "grok" -> Res.drawable.ic_provider_xai
    "cohere" -> Res.drawable.ic_provider_cohere
    "ollama" -> Res.drawable.ic_provider_ollama
    "meta" -> Res.drawable.ic_provider_meta
    "groq" -> Res.drawable.ic_provider_groq
    "nvidia" -> Res.drawable.ic_provider_nvidia
    "local" -> Res.drawable.ic_provider_local
    else -> null
}

/** 自带多色渐变的品牌矢量资源，绘制时默认保持原色（`Color.Unspecified`）而非叠加单色 tint。 */
internal fun isMulticolorBrandDrawable(drawable: DrawableResource): Boolean =
    drawable == Res.drawable.ic_provider_gemini

/** 品牌对应的辨识强调色（委托主题色表集中定义）。 */
internal fun brandAccentColor(brand: String?): Color? = infinityBrandAccentColor(brand)

/**
 * 模型品牌图标：优先同步渲染矢量资源并配以品牌强调色（多色矢量保留原色）；
 * 未内置矢量资源时回退到 composeResources/files/model_brands/ SVG，仍失败时显示通用芯片图标。
 */
@Composable
fun ModelBrandIcon(
    modelId: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    fallbackTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tintOverride: Color? = null,
    brandOverride: String? = null,
    fallbackIcon: ImageVector = Icons.Rounded.Memory,
    secondarySource: String? = null,
) {
    val brand = remember(brandOverride, modelId, secondarySource) {
        brandOverride ?: ModelBrandResolver.brandKey(modelId, secondarySource)
    }
    val localRes = remember(brand, modelId, secondarySource) {
        brand?.let { localBrandDrawable(it, modelId, secondarySource) }
    }
    if (localRes != null) {
        val tint = when {
            tintOverride != null -> tintOverride
            isMulticolorBrandDrawable(localRes) -> Color.Unspecified
            else -> brandAccentColor(brand) ?: fallbackTint
        }
        Icon(
            painter = painterResource(localRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier,
        )
        return
    }
    if (brand == null || brand !in KNOWN_BRAND_SVG_KEYS) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Icon(
                fallbackIcon,
                contentDescription = contentDescription,
                tint = fallbackTint,
            )
        }
        return
    }
    SubcomposeAsyncImage(
        model = Res.getUri("files/model_brands/$brand.svg"),
        contentDescription = contentDescription,
        modifier = modifier,
        error = {
            Box(modifier = Modifier, contentAlignment = Alignment.Center) {
                Icon(
                    fallbackIcon,
                    contentDescription = contentDescription,
                    tint = fallbackTint,
                )
            }
        },
    )
}

/** 品牌 Logo 的标准底座：柔和品牌色底板配同步矢量图标，可传入形状以适配圆标或圆角方形头像。 */
@Composable
fun ModelBrandTile(
    modelId: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    shape: Shape = CircleShape,
    brandOverride: String? = null,
    fallbackIcon: ImageVector = Icons.Rounded.Memory,
    withHairlineBorder: Boolean = false,
    secondarySource: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val brand = remember(brandOverride, modelId, secondarySource) {
        brandOverride ?: ModelBrandResolver.brandKey(modelId, secondarySource)
    }
    val accent = brandAccentColor(brand)
    val container = accent?.copy(alpha = if (withHairlineBorder) 0.12f else 0.14f)
        ?: scheme.surfaceContainerHighest.copy(alpha = if (withHairlineBorder) 0.85f else 0.65f)
    val rim = if (accent != null) accent.copy(alpha = 0.20f) else scheme.outlineVariant.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .size(size)
            .background(container, shape)
            .then(if (withHairlineBorder) Modifier.border(0.5.dp, rim, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        ModelBrandIcon(
            modelId = modelId,
            modifier = Modifier.size(size * 0.56f),
            contentDescription = contentDescription,
            fallbackTint = accent ?: scheme.onSurfaceVariant,
            brandOverride = brand,
            fallbackIcon = fallbackIcon,
            secondarySource = secondarySource,
        )
    }
}
