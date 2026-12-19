#include <jni.h>
#include <string>
#include <vector>
#include <cmath>
#include <mutex>
#include <algorithm>
#include <exception>
#include <memory>
#include <utility>
#include <chrono>
#include <thread>
#include <cstdlib>

#include "llama.h"
#if INFINITY_ENABLE_MTMD
#include "mtmd.h"
#include "mtmd-helper.h"
#endif

#ifdef __ANDROID__
#include <android/log.h>
#define LOG_TAG "InfinityLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#else
#include <cstdio>
#define LOGI(...) ((void)0)
#define LOGE(fmt, ...) fprintf(stderr, "[InfinityLlama] " fmt "\n", ##__VA_ARGS__)
#endif

struct LlamaSession {
    llama_model   *model = nullptr;
    llama_context *ctx   = nullptr;
    const llama_vocab *vocab = nullptr;
#if INFINITY_ENABLE_MTMD
    mtmd_context *mtmd = nullptr;
#endif
    std::vector<llama_token> active_tokens;
    llama_pos n_past = 0;
    bool has_multimodal_prefix = false;
    int32_t n_threads = 4;
    bool use_gpu = false;
};

constexpr uint32_t kGpuPrefillChunkTokens = 256u;
constexpr auto kGpuChunkYield = std::chrono::milliseconds(2);

static llama_context * init_context_with_kv_fallback(
        llama_model *model, uint32_t n_ctx, int32_t n_threads) {
    auto create_params = [&](enum ggml_type type_k, enum ggml_type type_v, enum llama_flash_attn_type fa) {
        llama_context_params ctx_params = llama_context_default_params();
        ctx_params.n_ctx           = n_ctx;
        ctx_params.n_batch         = std::min<uint32_t>(n_ctx, 2048u);
        ctx_params.n_ubatch        = ctx_params.n_batch;
        ctx_params.n_threads       = n_threads;
        ctx_params.n_threads_batch = n_threads;
        ctx_params.embeddings      = false;
        ctx_params.type_k          = type_k;
        ctx_params.type_v          = type_v;
        ctx_params.flash_attn_type = fa;
        return ctx_params;
    };

    // 首选双向 Q8_0 KV 量化 + Flash Attention（内存减半、适配 8K~16K 上下文）。
    if (llama_context *ctx = llama_init_from_model(
            model, create_params(GGML_TYPE_Q8_0, GGML_TYPE_Q8_0, LLAMA_FLASH_ATTN_TYPE_ENABLED))) {
        return ctx;
    }
    LOGI("Falling back to Q8_0 K / F16 V KV cache with auto Flash Attention");
    if (llama_context *ctx = llama_init_from_model(
            model, create_params(GGML_TYPE_Q8_0, GGML_TYPE_F16, LLAMA_FLASH_ATTN_TYPE_AUTO))) {
        return ctx;
    }
    LOGI("Falling back to default F16 KV cache");
    return llama_init_from_model(
            model, create_params(GGML_TYPE_F16, GGML_TYPE_F16, LLAMA_FLASH_ATTN_TYPE_AUTO));
}

static std::once_flag backend_once;

static void init_llama_backend() {
#if defined(__APPLE__)
    // ggml-metal 默认在空闲 180 秒后逐出驻留集，由引擎的空闲计时器负责实际内存释放。
    // d_loop = 200 * keep_alive_s 使用 32 位 int，86400 秒（24 小时）处于安全范围内。
    static constexpr const char *kMetalResidencyKeepAliveSeconds = "86400";
    // 保留显式设置的环境变量。
    setenv("GGML_METAL_RESIDENCY_KEEP_ALIVE_S", kMetalResidencyKeepAliveSeconds, 0);
#endif
    llama_backend_init();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_00024Companion_nativeSupportsGpuOffload(
        JNIEnv *, jobject) {
    std::call_once(backend_once, init_llama_backend);
    return llama_supports_gpu_offload() ? JNI_TRUE : JNI_FALSE;
}

static std::string utf8_bytes(JNIEnv *env, jbyteArray bytes) {
    const jsize length = env->GetArrayLength(bytes);
    std::string result(static_cast<size_t>(length), '\0');
    env->GetByteArrayRegion(bytes, 0, length, reinterpret_cast<jbyte *>(result.data()));
    return result;
}

static llama_token greedy_sample(const llama_vocab *vocab, const float *logits) {
    int32_t n_vocab = llama_vocab_n_tokens(vocab);
    llama_token best = 0;
    float max_logit = -INFINITY;
    for (int32_t i = 0; i < n_vocab; i++) {
        if (logits[i] > max_logit) {
            max_logit = logits[i];
            best = i;
        }
    }
    return best;
}

// ═══════════════════════════════════════════════
// 1. Model loading
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jlong JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_00024Companion_nativeLoadModel(
        JNIEnv *env, jobject /* this */,
        jbyteArray modelPath, jint nCtx, jint nThreads, jboolean useGpu) {

    auto *session = new LlamaSession();

    std::call_once(backend_once, init_llama_backend);

    llama_model_params model_params = llama_model_default_params();
    if (useGpu) {
        model_params.n_gpu_layers = 999;
    }

    const auto path = utf8_bytes(env, modelPath);
    session->model = llama_model_load_from_file(path.c_str(), model_params);

    if (!session->model) {
        LOGE("Failed to load model");
        delete session;
        return 0;
    }

    int32_t train_ctx = llama_model_n_ctx_train(session->model);
    uint32_t resolved_ctx = static_cast<uint32_t>(std::max<int32_t>(nCtx, 512));
    if (train_ctx > 0 && resolved_ctx > static_cast<uint32_t>(train_ctx)) {
        resolved_ctx = static_cast<uint32_t>(train_ctx);
    }

    session->ctx = init_context_with_kv_fallback(
            session->model, resolved_ctx, static_cast<int32_t>(nThreads));
    if (!session->ctx) {
        LOGE("Failed to create context");
        llama_model_free(session->model);
        delete session;
        return 0;
    }

    session->vocab = llama_model_get_vocab(session->model);
    session->n_threads = nThreads;
    session->use_gpu = (useGpu == JNI_TRUE);
    session->n_past = 0;
    session->has_multimodal_prefix = false;

    // 在加载阶段完成首次 GPU 计算，并清除预热留下的缓存。
    if (session->use_gpu && llama_vocab_n_tokens(session->vocab) > 0) {
        const llama_token bos = llama_vocab_bos(session->vocab);
        llama_token warmup_token = bos >= 0 ? bos : 0;
        llama_batch warmup_batch = llama_batch_get_one(&warmup_token, 1);
        const int32_t warmup_res = llama_decode(session->ctx, warmup_batch);
        llama_synchronize(session->ctx);
        llama_memory_clear(llama_get_memory(session->ctx), true);
        session->n_past = 0;
        session->active_tokens.clear();
        if (warmup_res != 0) {
            LOGE("GPU warmup failed: %d", warmup_res);
        }
    }

    LOGI("Model loaded (requested_ctx=%d, actual_ctx=%u, train_ctx=%d, threads=%d, gpu=%s)",
         nCtx, llama_n_ctx(session->ctx), train_ctx, nThreads, useGpu ? "on" : "off");
    return reinterpret_cast<jlong>(session);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeGetContextSize(
        JNIEnv *, jobject, jlong ptr) {
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    return static_cast<jint>(llama_n_ctx(session->ctx));
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeLoadProjector(
        JNIEnv *env, jobject, jlong ptr, jbyteArray mmprojPath, jboolean useGpu) {
#if INFINITY_ENABLE_MTMD
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    if (!session || !session->model || !session->ctx) return JNI_FALSE;

    if (session->mtmd) {
        mtmd_free(session->mtmd);
        session->mtmd = nullptr;
    }
    if (!mmprojPath) return JNI_FALSE;

    try {
        const auto path = utf8_bytes(env, mmprojPath);
        if (env->ExceptionCheck() || path.empty() || path.find('\0') != std::string::npos) {
            return JNI_FALSE;
        }

        mtmd_context_params mparams = mtmd_context_params_default();
        mparams.use_gpu = (useGpu == JNI_TRUE);
        mparams.n_threads = session->n_threads;
        mparams.print_timings = false;
        mparams.warmup = false;

        // 非因果注意力需要将整张图片的视觉 token 放在同一个 ubatch 中。
        const int n_ubatch = static_cast<int>(llama_n_ubatch(session->ctx));
        auto mem = mtmd_get_memory_usage(path.c_str(), mparams);
        if (mem.use_non_causal && mem.image_max_tokens > n_ubatch) {
            mparams.image_max_tokens = n_ubatch;
            if (mparams.image_min_tokens > n_ubatch) {
                mparams.image_min_tokens = n_ubatch;
            }
        }

        mtmd_context *mctx = mtmd_init_from_file(path.c_str(), session->model, mparams);
        if (!mctx || !mtmd_support_vision(mctx)) {
            if (mctx) mtmd_free(mctx);
            LOGE("Failed to load a vision projector");
            return JNI_FALSE;
        }
        session->mtmd = mctx;
        return JNI_TRUE;
    } catch (const std::exception &) {
        LOGE("Exception during vision projector loading");
        return JNI_FALSE;
    }
#else
    return JNI_FALSE;
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeUnloadProjector(
        JNIEnv *, jobject, jlong ptr) {
#if INFINITY_ENABLE_MTMD
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    if (session && session->mtmd) {
        mtmd_free(session->mtmd);
        session->mtmd = nullptr;
    }
#endif
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeSupportsVision(
        JNIEnv *, jobject, jlong ptr) {
#if INFINITY_ENABLE_MTMD
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    return (session && session->mtmd && mtmd_support_vision(session->mtmd)) ? JNI_TRUE : JNI_FALSE;
#else
    return JNI_FALSE;
#endif
}

// ═══════════════════════════════════════════════
// 2. Tokenize
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jintArray JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeTokenize(
        JNIEnv *env, jobject, jlong ptr, jbyteArray text, jboolean addBos) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    const auto utf8 = utf8_bytes(env, text);
    const auto *str = utf8.data();
    int32_t text_len = static_cast<int32_t>(utf8.size());

    std::vector<llama_token> tokens(text_len + 4);
    int32_t n_tokens = llama_tokenize(
            session->vocab, str, text_len,
            tokens.data(), static_cast<int32_t>(tokens.size()),
            addBos, true);

    if (n_tokens < 0) {
        tokens.resize(static_cast<size_t>(-n_tokens));
        n_tokens = llama_tokenize(
                session->vocab, str, text_len,
                tokens.data(), static_cast<int32_t>(tokens.size()),
                addBos, true);
    }


    if (n_tokens < 0) {
        LOGE("Tokenization failed");
        return env->NewIntArray(0);
    }

    jintArray result = env->NewIntArray(n_tokens);
    env->SetIntArrayRegion(result, 0, n_tokens,
                           reinterpret_cast<const jint *>(tokens.data()));
    return result;
}

// ═══════════════════════════════════════════════
// 3. Detokenize
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeDetokenize(
        JNIEnv *env, jobject, jlong ptr, jintArray tokens) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    jsize len = env->GetArrayLength(tokens);
    jint *token_arr = env->GetIntArrayElements(tokens, nullptr);

    std::string result;
    std::vector<char> buf(256);

    for (jsize t = 0; t < len; t++) {
        llama_token tok = static_cast<llama_token>(token_arr[t]);
        int n = llama_token_to_piece(
                session->vocab, tok,
                buf.data(), static_cast<int32_t>(buf.size()),
                0, true);
        if (n < 0) {
            buf.resize(static_cast<size_t>(-n));
            n = llama_token_to_piece(
                    session->vocab, tok,
                    buf.data(), static_cast<int32_t>(buf.size()),
                    0, true);
        }
        if (n > 0) {
            result.append(buf.data(), static_cast<size_t>(n));
        }
    }

    env->ReleaseIntArrayElements(tokens, token_arr, 0);
    auto bytes = env->NewByteArray(static_cast<jsize>(result.size()));
    if (bytes && !result.empty()) {
        env->SetByteArrayRegion(bytes, 0, static_cast<jsize>(result.size()), reinterpret_cast<const jbyte *>(result.data()));
    }
    return bytes;
}

// ═══════════════════════════════════════════════
// 4. Ingest prompt tokens (batch prompt processing)
//    Positions are tracked automatically by llama_decode
//    via llama_batch_get_one. Only the last token
//    generates logits (default when logits == nullptr).
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jboolean JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeIngestPrompt(
        JNIEnv *env, jobject, jlong ptr, jintArray tokens) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    llama_memory_t mem = llama_get_memory(session->ctx);
    if (session->has_multimodal_prefix) {
        llama_memory_clear(mem, true);
        session->active_tokens.clear();
        session->n_past = 0;
        session->has_multimodal_prefix = false;
    }
    jsize len = env->GetArrayLength(tokens);
    if (len <= 0) {
        llama_memory_clear(mem, true);
        session->active_tokens.clear();
        session->n_past = 0;
        return JNI_FALSE;
    }
    jint *token_arr = env->GetIntArrayElements(tokens, nullptr);
    if (!token_arr) {
        llama_memory_clear(mem, true);
        session->active_tokens.clear();
        session->n_past = 0;
        return JNI_FALSE;
    }

    // 复用连续轮次间最长公共前缀 KV 缓存，至少保留末尾 1 个 token 重算最新 logits。
    jsize max_prefix = std::min<jsize>(len - 1, static_cast<jsize>(session->active_tokens.size()));
    jsize common_prefix = 0;
    while (common_prefix < max_prefix &&
           session->active_tokens[static_cast<size_t>(common_prefix)] ==
               static_cast<llama_token>(token_arr[common_prefix])) {
        common_prefix++;
    }

    if (common_prefix == 0) {
        llama_memory_clear(mem, true);
        session->active_tokens.clear();
    } else if (common_prefix < static_cast<jsize>(session->active_tokens.size())) {
        if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(common_prefix), -1)) {
            llama_memory_clear(mem, true);
            session->active_tokens.clear();
            common_prefix = 0;
        } else {
            session->active_tokens.resize(static_cast<size_t>(common_prefix));
        }
    }

    const uint32_t n_batch = llama_n_batch(session->ctx);
    const uint32_t chunk_tokens =
            session->use_gpu ? std::min<uint32_t>(n_batch, kGpuPrefillChunkTokens) : n_batch;
    bool succeeded = true;
    for (jsize i = common_prefix; i < len; i += static_cast<jsize>(chunk_tokens)) {
        int32_t batch_size = static_cast<int32_t>(
            std::min(static_cast<jsize>(chunk_tokens), len - i));
        llama_batch batch = llama_batch_get_one(
                reinterpret_cast<llama_token *>(&token_arr[i]),
                batch_size);

        int32_t ret = llama_decode(session->ctx, batch);
        if (ret != 0) {
            LOGE("llama_decode failed during prompt ingestion: %d (prefix=%d, len=%d)",
                 ret, static_cast<int>(common_prefix), static_cast<int>(len));
            llama_memory_clear(mem, true);
            session->active_tokens.clear();
            succeeded = false;
            break;
        }
        auto *start_tok = reinterpret_cast<llama_token *>(&token_arr[i]);
        session->active_tokens.insert(session->active_tokens.end(), start_tok, start_tok + batch_size);
        // 等待已提交的 GPU 计算完成，为界面渲染留出间隔。
        if (session->use_gpu && i + batch_size < len) {
            llama_synchronize(session->ctx);
            std::this_thread::sleep_for(kGpuChunkYield);
        }
    }

    env->ReleaseIntArrayElements(tokens, token_arr, JNI_ABORT);
    session->n_past = static_cast<llama_pos>(session->active_tokens.size());
    return succeeded;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeIngestMultimodalPrompt(
        JNIEnv *env, jobject, jlong ptr, jbyteArray promptText, jobjectArray imageBuffers,
        jboolean addBos) {
#if INFINITY_ENABLE_MTMD
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    if (!session || !session->ctx || !session->mtmd) return -1;

    llama_memory_t mem = llama_get_memory(session->ctx);
    llama_memory_clear(mem, true);
    session->active_tokens.clear();
    session->n_past = 0;
    session->has_multimodal_prefix = true;

    const auto fail = [&]() -> jint {
        llama_memory_clear(mem, true);
        session->n_past = 0;
        session->has_multimodal_prefix = false;
        return -1;
    };

    try {
        if (!promptText || !imageBuffers) return fail();
        const auto prompt = utf8_bytes(env, promptText);
        if (env->ExceptionCheck()) return fail();

        const jsize image_count = env->GetArrayLength(imageBuffers);
        if (image_count <= 0) return fail();
        // 上游 RAII 类型在析构时调用 mtmd_bitmap_free，覆盖中途解码失败的情况。
        std::vector<mtmd::bitmap_ptr> bitmaps;
        std::vector<const mtmd_bitmap *> bitmap_ptrs;
        bitmaps.reserve(static_cast<size_t>(image_count));
        bitmap_ptrs.reserve(static_cast<size_t>(image_count));

        for (jsize i = 0; i < image_count; ++i) {
            const auto delete_ref = [env](jbyteArray ref) { env->DeleteLocalRef(ref); };
            std::unique_ptr<_jbyteArray, decltype(delete_ref)> image(
                    static_cast<jbyteArray>(env->GetObjectArrayElement(imageBuffers, i)), delete_ref);
            if (env->ExceptionCheck() || !image) return fail();
            const auto buf = utf8_bytes(env, image.get());
            image.reset();
            if (env->ExceptionCheck() || buf.empty()) return fail();

            const auto decoded = mtmd_helper_bitmap_init_from_buf(
                    session->mtmd, reinterpret_cast<const unsigned char *>(buf.data()), buf.size(),
                    false, mtmd_helper_init_opt_default());
            mtmd_helper::video_ptr video(decoded.video_ctx);
            mtmd::bitmap_ptr bitmap(decoded.bitmap);
            if (!bitmap || video || mtmd_bitmap_is_audio(bitmap.get())) {
                LOGE("Failed to decode image %d", static_cast<int>(i));
                return fail();
            }
            bitmap_ptrs.push_back(bitmap.get());
            bitmaps.push_back(std::move(bitmap));
        }

        mtmd_input_text input_text = {
            prompt.c_str(),
            prompt.size(),
            (addBos == JNI_TRUE),
            true,
        };
        // 上游 RAII 类型在离开作用域时调用 mtmd_input_chunks_free。
        mtmd::input_chunks_ptr chunks(mtmd_input_chunks_init());
        if (!chunks) return fail();
        int32_t tok_res = mtmd_tokenize(
                session->mtmd, chunks.get(), &input_text, bitmap_ptrs.data(), bitmap_ptrs.size());
        if (tok_res != 0) {
            LOGE("Multimodal tokenization failed: %d", tok_res);
            return fail();
        }

        size_t total_tokens = mtmd_helper_get_n_tokens(chunks.get());
        if (total_tokens == 0 || total_tokens >= llama_n_ctx(session->ctx)) return fail();

        llama_pos new_n_past = 0;
        const size_t n_chunks = mtmd_input_chunks_size(chunks.get());
        const int32_t n_batch = static_cast<int32_t>(llama_n_batch(session->ctx));
        for (size_t i = 0; i < n_chunks; ++i) {
            const auto *chunk = mtmd_input_chunks_get(chunks.get(), i);
            // 仅拆分文本，确保 Gemma 4 非因果视觉 token 在同一批次内完成评估。
            const int32_t chunk_batch =
                    session->use_gpu && mtmd_input_chunk_get_type(chunk) == MTMD_INPUT_CHUNK_TYPE_TEXT
                    ? std::min<int32_t>(n_batch, static_cast<int32_t>(kGpuPrefillChunkTokens)) : n_batch;
            const bool logits_last = (i == n_chunks - 1);
            int32_t eval_res = mtmd_helper_eval_chunk_single(
                    session->mtmd, session->ctx, chunk, new_n_past, 0,
                    chunk_batch, logits_last, &new_n_past);
            if (eval_res != 0) {
                LOGE("Multimodal prompt evaluation failed: %d", eval_res);
                return fail();
            }
            if (session->use_gpu && i + 1 < n_chunks) {
                llama_synchronize(session->ctx);
                std::this_thread::sleep_for(kGpuChunkYield);
            }
        }

        // M-RoPE 的位置跨度可能与实际评估的 token 数不同，续写使用评估返回的位置。
        session->n_past = new_n_past;
        return static_cast<jint>(total_tokens);
    } catch (const std::exception &) {
        LOGE("Exception during multimodal prompt evaluation");
        return fail();
    }
#else
    return -1;
#endif
}

// ═══════════════════════════════════════════════
// 5. Sample from current logits (no decode)
//    Used after ingestPrompt to get the first
//    generated token.
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jint JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeSample(
        JNIEnv *, jobject, jlong ptr) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);

    const float *logits = llama_get_logits_ith(session->ctx, -1);
    if (!logits) {
        LOGE("No logits available for sampling");
        return -1;
    }

    return static_cast<jint>(greedy_sample(session->vocab, logits));
}

// ═══════════════════════════════════════════════
// 6. Single-step decode + greedy sample
//    Input: one token; Returns: next token id
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jint JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeDecode(
        JNIEnv *, jobject, jlong ptr, jint token) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);

    llama_token tok = static_cast<llama_token>(token);
    llama_pos pos_val = session->n_past;
    int32_t one = 1;
    llama_seq_id seq = 0;
    llama_seq_id *seq_ptr = &seq;
    int8_t logit_yes = 1;
    llama_batch batch{};
    batch.n_tokens = 1;
    batch.token = &tok;
    batch.pos = &pos_val;
    batch.n_seq_id = &one;
    batch.seq_id = &seq_ptr;
    batch.logits = &logit_yes;

    int32_t ret = llama_decode(session->ctx, batch);
    if (ret != 0) {
        LOGE("llama_decode failed: %d", ret);
        llama_memory_t mem = llama_get_memory(session->ctx);
        llama_memory_clear(mem, true);
        session->active_tokens.clear();
        session->n_past = 0;
        session->has_multimodal_prefix = false;
        return -1;
    }
    session->n_past++;
    if (!session->has_multimodal_prefix) {
        session->active_tokens.push_back(tok);
    }

    const float *logits = llama_get_logits_ith(session->ctx, -1);
    if (!logits) {
        LOGE("No logits after decode");
        llama_memory_clear(llama_get_memory(session->ctx), true);
        session->active_tokens.clear();
        session->n_past = 0;
        session->has_multimodal_prefix = false;
        return -1;
    }

    return static_cast<jint>(greedy_sample(session->vocab, logits));
}

// ═══════════════════════════════════════════════
// 7. Embedding
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeEmbed(
        JNIEnv *env, jobject, jlong ptr, jbyteArray text) {

    auto *session = reinterpret_cast<LlamaSession *>(ptr);

    llama_set_embeddings(session->ctx, true);
    llama_memory_t mem = llama_get_memory(session->ctx);
    llama_memory_clear(mem, true);
    session->active_tokens.clear();
    session->n_past = 0;
    session->has_multimodal_prefix = false;

    const auto utf8 = utf8_bytes(env, text);
    const auto *str = utf8.data();
    int32_t text_len = static_cast<int32_t>(utf8.size());

    std::vector<llama_token> tokens(text_len + 4);
    int32_t n_tokens = llama_tokenize(
            session->vocab, str, text_len,
            tokens.data(), static_cast<int32_t>(tokens.size()),
            false, true);
    if (n_tokens < 0) {
        tokens.resize(static_cast<size_t>(-n_tokens));
        n_tokens = llama_tokenize(
                session->vocab, str, text_len,
                tokens.data(), static_cast<int32_t>(tokens.size()),
                false, true);
    }

    if (n_tokens <= 0) {
        LOGE("Embedding: tokenization returned %d tokens", n_tokens);
        llama_set_embeddings(session->ctx, false);
        llama_memory_clear(mem, true);
        return env->NewFloatArray(0);
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), n_tokens);
    int32_t ret = llama_decode(session->ctx, batch);
    if (ret != 0) {
        LOGE("Embedding: llama_decode failed: %d", ret);
        llama_set_embeddings(session->ctx, false);
        llama_memory_clear(mem, true);
        return env->NewFloatArray(0);
    }

    int32_t n_embd = llama_model_n_embd(
            llama_get_model(session->ctx));

    std::vector<float> embedding(static_cast<size_t>(n_embd), 0.0f);
    int32_t valid = 0;

    for (int32_t t = 0; t < n_tokens; t++) {
        const float *embd = llama_get_embeddings_ith(session->ctx, t);
        if (!embd) continue;
        valid++;
        for (int32_t i = 0; i < n_embd; i++) {
            embedding[static_cast<size_t>(i)] += embd[i];
        }
    }

    if (valid > 0) {
        for (int32_t i = 0; i < n_embd; i++) {
            embedding[static_cast<size_t>(i)] /= static_cast<float>(valid);
        }
    }

    llama_set_embeddings(session->ctx, false);
    llama_memory_clear(mem, true);

    jfloatArray result = env->NewFloatArray(n_embd);
    env->SetFloatArrayRegion(result, 0, n_embd, embedding.data());
    return result;
}

// ═══════════════════════════════════════════════
// 8. Get EOS token
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT jboolean JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeIsEndToken(
        JNIEnv *, jobject, jlong ptr, jint token) {
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    return llama_vocab_is_eog(session->vocab, token);
}

// ═══════════════════════════════════════════════
// 9. Clear KV cache
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT void JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeClear(
        JNIEnv *, jobject, jlong ptr) {
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
    llama_memory_t mem = llama_get_memory(session->ctx);
    llama_memory_clear(mem, true);
    session->active_tokens.clear();
    session->n_past = 0;
    session->has_multimodal_prefix = false;
}

// ═══════════════════════════════════════════════
// 10. Release
// ═══════════════════════════════════════════════
extern "C" JNIEXPORT void JNICALL
Java_com_promenar_infinity_data_local_inference_LlamaContext_nativeFree(
        JNIEnv *, jobject, jlong ptr) {
    auto *session = reinterpret_cast<LlamaSession *>(ptr);
#if INFINITY_ENABLE_MTMD
    if (session->mtmd)  mtmd_free(session->mtmd);
#endif
    if (session->ctx)   llama_free(session->ctx);
    if (session->model) llama_model_free(session->model);
    LOGI("Session released");
    delete session;
}
