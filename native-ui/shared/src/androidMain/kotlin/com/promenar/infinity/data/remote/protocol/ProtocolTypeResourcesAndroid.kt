package com.promenar.infinity.data.remote.protocol

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.promenar.infinity.R

/** Android 尚未迁移页面与测试使用的资源 ID 兼容映射；跨端代码请改用 [iconResource] 与 [labelResource]。 */
@get:DrawableRes
val ProtocolType.iconRes: Int?
    get() = when (this) {
        ProtocolType.OpenAI_ChatCompletions -> R.drawable.ic_provider_openai
        ProtocolType.OpenAI_Responses -> R.drawable.ic_provider_openai
        ProtocolType.Anthropic_Messages -> R.drawable.ic_provider_anthropic
        ProtocolType.Google_VertexAI -> R.drawable.ic_provider_gemini
        ProtocolType.Google_Gemini -> R.drawable.ic_provider_gemini
        ProtocolType.Cohere_Chat -> R.drawable.ic_provider_cohere
        ProtocolType.Mistral_Chat -> R.drawable.ic_provider_mistral
        ProtocolType.DeepSeek -> R.drawable.ic_provider_deepseek
        ProtocolType.Generic_OpenAI_Compat -> R.drawable.ic_provider_custom
        ProtocolType.Moonshot_Kimi -> R.drawable.ic_provider_kimi
        ProtocolType.Qwen_DashScope -> R.drawable.ic_provider_qwen
        ProtocolType.Zhipu_GLM -> R.drawable.ic_provider_zhipu
        ProtocolType.Doubao_ByteDance -> R.drawable.ic_provider_doubao
        ProtocolType.Yi_ZeroOne -> R.drawable.ic_provider_yi
        ProtocolType.Baichuan -> R.drawable.ic_provider_baichuan
        ProtocolType.Local -> R.drawable.ic_provider_local
    }

@get:StringRes
val ProtocolType.labelRes: Int
    get() = when (this) {
        ProtocolType.OpenAI_ChatCompletions -> R.string.provider_protocol_openai_chat_completions
        ProtocolType.OpenAI_Responses -> R.string.provider_protocol_openai_responses
        ProtocolType.Anthropic_Messages -> R.string.provider_protocol_anthropic_messages
        ProtocolType.Google_VertexAI -> R.string.provider_protocol_google_vertex_ai
        ProtocolType.Google_Gemini -> R.string.provider_protocol_google_gemini
        ProtocolType.Cohere_Chat -> R.string.provider_protocol_cohere_chat
        ProtocolType.Mistral_Chat -> R.string.provider_protocol_mistral_chat
        ProtocolType.DeepSeek -> R.string.provider_protocol_deepseek
        ProtocolType.Generic_OpenAI_Compat -> R.string.provider_protocol_generic_openai
        ProtocolType.Moonshot_Kimi -> R.string.provider_protocol_moonshot_kimi
        ProtocolType.Qwen_DashScope -> R.string.provider_protocol_qwen
        ProtocolType.Zhipu_GLM -> R.string.provider_protocol_zhipu
        ProtocolType.Doubao_ByteDance -> R.string.provider_protocol_doubao
        ProtocolType.Yi_ZeroOne -> R.string.provider_protocol_yi
        ProtocolType.Baichuan -> R.string.provider_protocol_baichuan
        ProtocolType.Local -> R.string.provider_protocol_local
    }
