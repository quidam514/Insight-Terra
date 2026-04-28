#include <android/log.h>
#include <jni.h>
#include <sampling.h>
#include <string>
#include <unistd.h>
#include <vector>

#include "chat.h"
#include "common.h"
#include "llama.h"
#include "logging.h"
#include "mtmd-helper.h"
#include "mtmd.h"

constexpr int N_THREADS_MIN = 2;
constexpr int N_THREADS_MAX = 4;
constexpr int N_THREADS_HEADROOM = 2;
constexpr int DEFAULT_CONTEXT_SIZE = 4096;
constexpr int OVERFLOW_HEADROOM = 4;
constexpr int BATCH_SIZE = 512;
constexpr float DEFAULT_SAMPLER_TEMP = 0.3f;
constexpr int DEFAULT_SAMPLER_TOP_K = 40;
constexpr float DEFAULT_SAMPLER_TOP_P = 0.95f;
constexpr float DEFAULT_SAMPLER_MIN_P = 0.05f;
constexpr float DEFAULT_SAMPLER_REPEAT_PENALTY = 1.0f;

constexpr const char * ROLE_SYSTEM = "system";
constexpr const char * ROLE_USER = "user";
constexpr const char * ROLE_ASSISTANT = "assistant";

static llama_model * g_model = nullptr;
static llama_context * g_context = nullptr;
static llama_batch g_batch;
static common_chat_templates_ptr g_chat_templates;
static common_sampler * g_sampler = nullptr;
static mtmd_context * g_mtmd_context = nullptr;
static std::vector<common_chat_msg> g_chat_messages;
static llama_pos g_system_prompt_position = 0;
static llama_pos g_current_position = 0;
static llama_pos g_stop_generation_position = 0;
static int g_context_size = DEFAULT_CONTEXT_SIZE;
static std::string g_cached_token_chars;
static std::ostringstream g_assistant_stream;

static void free_mtmd_context() {
    if (g_mtmd_context != nullptr) {
        mtmd_free(g_mtmd_context);
        g_mtmd_context = nullptr;
    }
}

static void reset_short_term_states() {
    g_stop_generation_position = 0;
    g_cached_token_chars.clear();
    g_assistant_stream.str("");
    g_assistant_stream.clear();
}

static void reset_long_term_states(const bool clear_kv_cache = true) {
    g_chat_messages.clear();
    g_system_prompt_position = 0;
    g_current_position = 0;

    if (clear_kv_cache && g_context != nullptr) {
        llama_memory_clear(llama_get_memory(g_context), false);
    }
}

static void shift_context() {
    const int discard = (g_current_position - g_system_prompt_position) / 2;
    if (discard <= 0 || g_context == nullptr) {
        return;
    }

    LOGi("%s: discarding %d tokens", __func__, discard);
    llama_memory_seq_rm(
        llama_get_memory(g_context),
        0,
        g_system_prompt_position,
        g_system_prompt_position + discard
    );
    llama_memory_seq_add(
        llama_get_memory(g_context),
        0,
        g_system_prompt_position + discard,
        g_current_position,
        -discard
    );
    g_current_position -= discard;
}

static std::string chat_add_and_format(const std::string & role, const std::string & content) {
    common_chat_msg message;
    message.role = role;
    message.content = content;
    auto formatted = common_chat_format_single(
        g_chat_templates.get(),
        g_chat_messages,
        message,
        role == ROLE_USER,
        false
    );
    g_chat_messages.push_back(message);
    return formatted;
}

static int resolve_thread_count(const int requested_threads) {
    const int available_threads = std::max(1, static_cast<int>(sysconf(_SC_NPROCESSORS_ONLN)));
    if (requested_threads > 0) {
        return std::min(requested_threads, available_threads);
    }

    return std::max(
        N_THREADS_MIN,
        std::min(N_THREADS_MAX, available_threads - N_THREADS_HEADROOM)
    );
}

static llama_context * init_context(
    llama_model * model,
    const int n_ctx = DEFAULT_CONTEXT_SIZE,
    const int requested_threads = 0
) {
    if (model == nullptr) {
        return nullptr;
    }

    const int n_threads = resolve_thread_count(requested_threads);

    llama_context_params params = llama_context_default_params();
    params.n_ctx = n_ctx;
    params.n_batch = BATCH_SIZE;
    params.n_ubatch = BATCH_SIZE;
    params.n_threads = n_threads;
    params.n_threads_batch = n_threads;

    return llama_init_from_model(model, params);
}

static common_sampler * new_sampler(
    const float temperature,
    const int top_k,
    const float top_p,
    const float min_p,
    const float repetition_penalty
) {
    common_params_sampling params;
    params.temp = temperature >= 0.0f ? temperature : DEFAULT_SAMPLER_TEMP;
    params.top_k = top_k > 0 ? top_k : DEFAULT_SAMPLER_TOP_K;
    params.top_p = top_p >= 0.0f ? top_p : DEFAULT_SAMPLER_TOP_P;
    params.min_p = min_p >= 0.0f ? min_p : DEFAULT_SAMPLER_MIN_P;
    params.penalty_repeat = repetition_penalty >= 1.0f ? repetition_penalty : DEFAULT_SAMPLER_REPEAT_PENALTY;
    return common_sampler_init(g_model, params);
}

static int decode_tokens_in_batches(
    llama_context * context,
    llama_batch & batch,
    const llama_tokens & tokens,
    const llama_pos start_pos,
    const bool compute_last_logit = false
) {
    for (int i = 0; i < static_cast<int>(tokens.size()); i += BATCH_SIZE) {
        const int current_batch_size = std::min(static_cast<int>(tokens.size()) - i, BATCH_SIZE);
        common_batch_clear(batch);

        if (start_pos + i + current_batch_size >= g_context_size - OVERFLOW_HEADROOM) {
            shift_context();
        }

        for (int j = 0; j < current_batch_size; ++j) {
            const llama_token token_id = tokens[i + j];
            const llama_pos position = start_pos + i + j;
            const bool want_logit = compute_last_logit && (i + j == static_cast<int>(tokens.size()) - 1);
            common_batch_add(batch, token_id, position, {0}, want_logit);
        }

        if (llama_decode(context, batch) != 0) {
            return 1;
        }
    }

    return 0;
}

static bool is_valid_utf8(const char * text) {
    if (!text) {
        return true;
    }

    const auto * bytes = reinterpret_cast<const unsigned char *>(text);
    int count = 0;

    while (*bytes != 0x00) {
        if ((*bytes & 0x80) == 0x00) {
            count = 1;
        } else if ((*bytes & 0xE0) == 0xC0) {
            count = 2;
        } else if ((*bytes & 0xF0) == 0xE0) {
            count = 3;
        } else if ((*bytes & 0xF8) == 0xF0) {
            count = 4;
        } else {
            return false;
        }

        bytes += 1;
        for (int i = 1; i < count; ++i) {
            if ((*bytes & 0xC0) != 0x80) {
                return false;
            }
            bytes += 1;
        }
    }

    return true;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_isRuntimeAvailable(
    JNIEnv *,
    jobject
) {
    return JNI_TRUE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_runtimeStatusCode(
    JNIEnv *,
    jobject
) {
    return 0;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_runtimeStatusMessage(
    JNIEnv * env,
    jobject
) {
    return env->NewStringUTF("Local llama.cpp runtime is available.");
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_initRuntime(
    JNIEnv * env,
    jobject,
    jstring j_native_lib_dir
) {
    llama_log_set(survival_android_log_callback, nullptr);

    const auto * native_lib_dir = env->GetStringUTFChars(j_native_lib_dir, nullptr);
    ggml_backend_load_all_from_path(native_lib_dir);
    env->ReleaseStringUTFChars(j_native_lib_dir, native_lib_dir);

    llama_backend_init();
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_loadModel(
    JNIEnv * env,
    jobject,
    jstring j_model_path,
    jboolean j_use_mmap,
    jboolean j_use_mlock
) {
    llama_model_params params = llama_model_default_params();
    params.use_mmap = j_use_mmap == JNI_TRUE;
    params.use_mlock = j_use_mlock == JNI_TRUE;

    const auto * model_path = env->GetStringUTFChars(j_model_path, nullptr);
    auto * model = llama_model_load_from_file(model_path, params);
    env->ReleaseStringUTFChars(j_model_path, model_path);

    if (model == nullptr) {
        return 1;
    }

    g_model = model;
    return 0;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_prepareContext(
    JNIEnv * env,
    jobject,
    jint j_context_size,
    jstring j_chat_template,
    jstring j_vision_projector_path,
    jint j_thread_count,
    jfloat j_temperature,
    jint j_top_k,
    jfloat j_top_p,
    jfloat j_min_p,
    jfloat j_repetition_penalty
) {
    g_context_size = std::max(static_cast<int>(j_context_size), DEFAULT_CONTEXT_SIZE / 4);
    g_context = init_context(g_model, g_context_size, static_cast<int>(j_thread_count));
    if (g_context == nullptr) {
        return 1;
    }

    g_batch = llama_batch_init(BATCH_SIZE, 0, 1);
    const auto * chat_template = env->GetStringUTFChars(j_chat_template, nullptr);
    g_chat_templates = common_chat_templates_init(
        g_model,
        chat_template[0] == '\0' ? nullptr : chat_template
    );
    env->ReleaseStringUTFChars(j_chat_template, chat_template);
    g_sampler = new_sampler(
        j_temperature >= 0.0f ? static_cast<float>(j_temperature) : DEFAULT_SAMPLER_TEMP,
        j_top_k > 0 ? static_cast<int>(j_top_k) : DEFAULT_SAMPLER_TOP_K,
        j_top_p >= 0.0f ? static_cast<float>(j_top_p) : DEFAULT_SAMPLER_TOP_P,
        j_min_p >= 0.0f ? static_cast<float>(j_min_p) : DEFAULT_SAMPLER_MIN_P,
        j_repetition_penalty >= 1.0f
            ? static_cast<float>(j_repetition_penalty)
            : DEFAULT_SAMPLER_REPEAT_PENALTY
    );

    free_mtmd_context();
    const auto * vision_projector_path = env->GetStringUTFChars(j_vision_projector_path, nullptr);
    if (vision_projector_path[0] != '\0') {
        mtmd_helper_log_set(survival_android_log_callback, nullptr);
        mtmd_context_params mtmd_params = mtmd_context_params_default();
        mtmd_params.use_gpu = true;
        mtmd_params.print_timings = false;
        mtmd_params.n_threads = resolve_thread_count(static_cast<int>(j_thread_count));
        mtmd_params.warmup = false;
        g_mtmd_context = mtmd_init_from_file(vision_projector_path, g_model, mtmd_params);
        if (g_mtmd_context == nullptr) {
            env->ReleaseStringUTFChars(j_vision_projector_path, vision_projector_path);
            return 2;
        }
    }
    env->ReleaseStringUTFChars(j_vision_projector_path, vision_projector_path);
    return 0;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processSystemPrompt(
    JNIEnv * env,
    jobject,
    jstring j_system_prompt
) {
    reset_long_term_states();
    reset_short_term_states();

    const auto * system_prompt = env->GetStringUTFChars(j_system_prompt, nullptr);
    std::string formatted_prompt(system_prompt);
    const bool has_chat_template = common_chat_templates_was_explicit(g_chat_templates.get());
    if (has_chat_template) {
        formatted_prompt = chat_add_and_format(ROLE_SYSTEM, system_prompt);
    }
    env->ReleaseStringUTFChars(j_system_prompt, system_prompt);

    const auto system_tokens = common_tokenize(
        g_context,
        formatted_prompt,
        has_chat_template,
        has_chat_template
    );

    if (static_cast<int>(system_tokens.size()) > g_context_size - OVERFLOW_HEADROOM) {
        return 2;
    }

    if (decode_tokens_in_batches(g_context, g_batch, system_tokens, g_current_position) != 0) {
        return 3;
    }

    g_system_prompt_position = g_current_position = static_cast<llama_pos>(system_tokens.size());
    return 0;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processUserPrompt(
    JNIEnv * env,
    jobject,
    jstring j_user_prompt,
    jint n_predict
) {
    reset_short_term_states();

    const auto * user_prompt = env->GetStringUTFChars(j_user_prompt, nullptr);
    std::string formatted_prompt(user_prompt);
    const bool has_chat_template = common_chat_templates_was_explicit(g_chat_templates.get());
    if (has_chat_template) {
        formatted_prompt = chat_add_and_format(ROLE_USER, user_prompt);
    }
    env->ReleaseStringUTFChars(j_user_prompt, user_prompt);

    auto user_tokens = common_tokenize(
        g_context,
        formatted_prompt,
        has_chat_template,
        has_chat_template
    );

    const int max_batch_size = g_context_size - OVERFLOW_HEADROOM;
    const int token_count = static_cast<int>(user_tokens.size());
    if (token_count > max_batch_size) {
        user_tokens.resize(max_batch_size);
    }

    if (decode_tokens_in_batches(g_context, g_batch, user_tokens, g_current_position, true) != 0) {
        return 2;
    }

    g_current_position += token_count;
    g_stop_generation_position = g_current_position + n_predict;
    return 0;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processUserPromptWithImages(
    JNIEnv * env,
    jobject,
    jstring j_user_prompt,
    jobjectArray j_image_paths,
    jint n_predict
) {
    if (g_mtmd_context == nullptr) {
        return 4;
    }

    reset_short_term_states();

    const auto * user_prompt = env->GetStringUTFChars(j_user_prompt, nullptr);
    std::string formatted_prompt(user_prompt);
    const bool has_chat_template = common_chat_templates_was_explicit(g_chat_templates.get());
    if (has_chat_template) {
        formatted_prompt = chat_add_and_format(ROLE_USER, user_prompt);
    }
    env->ReleaseStringUTFChars(j_user_prompt, user_prompt);

    const jsize image_count = env->GetArrayLength(j_image_paths);
    std::vector<mtmd::bitmap> bitmaps;
    bitmaps.reserve(static_cast<size_t>(image_count));
    for (jsize index = 0; index < image_count; ++index) {
        auto j_path = static_cast<jstring>(env->GetObjectArrayElement(j_image_paths, index));
        const auto * image_path = env->GetStringUTFChars(j_path, nullptr);
        mtmd::bitmap bitmap(mtmd_helper_bitmap_init_from_file(g_mtmd_context, image_path));
        env->ReleaseStringUTFChars(j_path, image_path);
        env->DeleteLocalRef(j_path);
        if (!bitmap.ptr) {
            return 5;
        }
        bitmaps.push_back(std::move(bitmap));
    }

    if (formatted_prompt.find(mtmd_default_marker()) == std::string::npos) {
        std::string prompt_with_markers;
        for (jsize index = 0; index < image_count; ++index) {
            prompt_with_markers += mtmd_default_marker();
        }
        prompt_with_markers += formatted_prompt;
        formatted_prompt = prompt_with_markers;
    }

    mtmd_input_text text_input = {
        formatted_prompt.c_str(),
        false,
        true,
    };
    mtmd::input_chunks chunks(mtmd_input_chunks_init());
    std::vector<const mtmd_bitmap *> bitmaps_c_ptr(bitmaps.size());
    for (size_t index = 0; index < bitmaps.size(); ++index) {
        bitmaps_c_ptr[index] = bitmaps[index].ptr.get();
    }
    const int32_t tokenized = mtmd_tokenize(
        g_mtmd_context,
        chunks.ptr.get(),
        &text_input,
        bitmaps_c_ptr.data(),
        bitmaps_c_ptr.size()
    );
    if (tokenized != 0) {
        return 6;
    }

    llama_pos new_n_past = g_current_position;
    if (mtmd_helper_eval_chunks(
            g_mtmd_context,
            g_context,
            chunks.ptr.get(),
            g_current_position,
            0,
            BATCH_SIZE,
            true,
            &new_n_past
        ) != 0) {
        return 7;
    }

    g_current_position = new_n_past;
    g_stop_generation_position = g_current_position + n_predict;
    return 0;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_generateNextToken(
    JNIEnv * env,
    jobject
) {
    if (g_context == nullptr || g_model == nullptr) {
        return nullptr;
    }

    if (g_current_position >= g_context_size - OVERFLOW_HEADROOM) {
        shift_context();
    }

    if (g_current_position >= g_stop_generation_position) {
        return nullptr;
    }

    const auto token_id = common_sampler_sample(g_sampler, g_context, -1);
    common_sampler_accept(g_sampler, token_id, true);

    common_batch_clear(g_batch);
    common_batch_add(g_batch, token_id, g_current_position, {0}, true);
    if (llama_decode(g_context, g_batch) != 0) {
        return nullptr;
    }

    g_current_position += 1;

    if (llama_vocab_is_eog(llama_model_get_vocab(g_model), token_id)) {
        chat_add_and_format(ROLE_ASSISTANT, g_assistant_stream.str());
        return nullptr;
    }

    auto token_chars = common_token_to_piece(g_context, token_id);
    g_cached_token_chars += token_chars;

    if (!is_valid_utf8(g_cached_token_chars.c_str())) {
        return env->NewStringUTF("");
    }

    g_assistant_stream << g_cached_token_chars;
    auto * result = env->NewStringUTF(g_cached_token_chars.c_str());
    g_cached_token_chars.clear();
    return result;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_cancelGeneration(
    JNIEnv *,
    jobject
) {
    g_stop_generation_position = g_current_position;
    g_cached_token_chars.clear();
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_unloadModel(
    JNIEnv *,
    jobject
) {
    reset_long_term_states();
    reset_short_term_states();

    if (g_sampler != nullptr) {
        common_sampler_free(g_sampler);
        g_sampler = nullptr;
    }

    g_chat_templates.reset();
    free_mtmd_context();
    llama_batch_free(g_batch);
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_context_size = DEFAULT_CONTEXT_SIZE;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_shutdownRuntime(
    JNIEnv *,
    jobject
) {
    llama_backend_free();
}
