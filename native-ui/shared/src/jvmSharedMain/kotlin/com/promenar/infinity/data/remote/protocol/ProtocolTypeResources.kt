package com.promenar.infinity.data.remote.protocol

import com.promenar.infinity.design.resources.Res as DesignRes
import com.promenar.infinity.resources.Res
import com.promenar.infinity.design.resources.ic_provider_anthropic
import com.promenar.infinity.design.resources.ic_provider_baichuan
import com.promenar.infinity.design.resources.ic_provider_cohere
import com.promenar.infinity.design.resources.ic_provider_custom
import com.promenar.infinity.design.resources.ic_provider_deepseek
import com.promenar.infinity.design.resources.ic_provider_doubao
import com.promenar.infinity.design.resources.ic_provider_gemini
import com.promenar.infinity.design.resources.ic_provider_kimi
import com.promenar.infinity.design.resources.ic_provider_local
import com.promenar.infinity.design.resources.ic_provider_mistral
import com.promenar.infinity.design.resources.ic_provider_openai
import com.promenar.infinity.design.resources.ic_provider_qwen
import com.promenar.infinity.design.resources.ic_provider_yi
import com.promenar.infinity.design.resources.ic_provider_zhipu
import com.promenar.infinity.resources.provider_protocol_anthropic_messages
import com.promenar.infinity.resources.provider_protocol_baichuan
import com.promenar.infinity.resources.provider_protocol_cohere_chat
import com.promenar.infinity.resources.provider_protocol_deepseek
import com.promenar.infinity.resources.provider_protocol_doubao
import com.promenar.infinity.resources.provider_protocol_generic_openai
import com.promenar.infinity.resources.provider_protocol_google_gemini
import com.promenar.infinity.resources.provider_protocol_google_vertex_ai
import com.promenar.infinity.resources.provider_protocol_local
import com.promenar.infinity.resources.provider_protocol_mistral_chat
import com.promenar.infinity.resources.provider_protocol_moonshot_kimi
import com.promenar.infinity.resources.provider_protocol_openai_chat_completions
import com.promenar.infinity.resources.provider_protocol_openai_responses
import com.promenar.infinity.resources.provider_protocol_qwen
import com.promenar.infinity.resources.provider_protocol_yi
import com.promenar.infinity.resources.provider_protocol_zhipu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

val ProtocolType.iconResource: DrawableResource?
    get() = when (this) {
        ProtocolType.OpenAI_ChatCompletions -> DesignRes.drawable.ic_provider_openai
        ProtocolType.OpenAI_Responses -> DesignRes.drawable.ic_provider_openai
        ProtocolType.Anthropic_Messages -> DesignRes.drawable.ic_provider_anthropic
        ProtocolType.Google_VertexAI -> DesignRes.drawable.ic_provider_gemini
        ProtocolType.Google_Gemini -> DesignRes.drawable.ic_provider_gemini
        ProtocolType.Cohere_Chat -> DesignRes.drawable.ic_provider_cohere
        ProtocolType.Mistral_Chat -> DesignRes.drawable.ic_provider_mistral
        ProtocolType.DeepSeek -> DesignRes.drawable.ic_provider_deepseek
        ProtocolType.Generic_OpenAI_Compat -> DesignRes.drawable.ic_provider_custom
        ProtocolType.Moonshot_Kimi -> DesignRes.drawable.ic_provider_kimi
        ProtocolType.Qwen_DashScope -> DesignRes.drawable.ic_provider_qwen
        ProtocolType.Zhipu_GLM -> DesignRes.drawable.ic_provider_zhipu
        ProtocolType.Doubao_ByteDance -> DesignRes.drawable.ic_provider_doubao
        ProtocolType.Yi_ZeroOne -> DesignRes.drawable.ic_provider_yi
        ProtocolType.Baichuan -> DesignRes.drawable.ic_provider_baichuan
        ProtocolType.Local -> DesignRes.drawable.ic_provider_local
    }

val ProtocolType.labelResource: StringResource
    get() = when (this) {
        ProtocolType.OpenAI_ChatCompletions -> Res.string.provider_protocol_openai_chat_completions
        ProtocolType.OpenAI_Responses -> Res.string.provider_protocol_openai_responses
        ProtocolType.Anthropic_Messages -> Res.string.provider_protocol_anthropic_messages
        ProtocolType.Google_VertexAI -> Res.string.provider_protocol_google_vertex_ai
        ProtocolType.Google_Gemini -> Res.string.provider_protocol_google_gemini
        ProtocolType.Cohere_Chat -> Res.string.provider_protocol_cohere_chat
        ProtocolType.Mistral_Chat -> Res.string.provider_protocol_mistral_chat
        ProtocolType.DeepSeek -> Res.string.provider_protocol_deepseek
        ProtocolType.Generic_OpenAI_Compat -> Res.string.provider_protocol_generic_openai
        ProtocolType.Moonshot_Kimi -> Res.string.provider_protocol_moonshot_kimi
        ProtocolType.Qwen_DashScope -> Res.string.provider_protocol_qwen
        ProtocolType.Zhipu_GLM -> Res.string.provider_protocol_zhipu
        ProtocolType.Doubao_ByteDance -> Res.string.provider_protocol_doubao
        ProtocolType.Yi_ZeroOne -> Res.string.provider_protocol_yi
        ProtocolType.Baichuan -> Res.string.provider_protocol_baichuan
        ProtocolType.Local -> Res.string.provider_protocol_local
    }
