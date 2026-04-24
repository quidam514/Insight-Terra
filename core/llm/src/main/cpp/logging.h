#pragma once

#include <android/log.h>
#include "ggml.h"

#ifndef LOG_TAG
#define LOG_TAG "survival-llama"
#endif

#ifndef LOG_MIN_LEVEL
#if defined(NDEBUG)
#define LOG_MIN_LEVEL ANDROID_LOG_INFO
#else
#define LOG_MIN_LEVEL ANDROID_LOG_DEBUG
#endif
#endif

#define LOGi(...) do { __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__); } while (0)

static inline int survival_android_log_prio_from_ggml(enum ggml_log_level level) {
    switch (level) {
        case GGML_LOG_LEVEL_ERROR: return ANDROID_LOG_ERROR;
        case GGML_LOG_LEVEL_WARN: return ANDROID_LOG_WARN;
        case GGML_LOG_LEVEL_INFO: return ANDROID_LOG_INFO;
        case GGML_LOG_LEVEL_DEBUG: return ANDROID_LOG_DEBUG;
        default: return ANDROID_LOG_DEFAULT;
    }
}

static inline void survival_android_log_callback(
    enum ggml_log_level level,
    const char * text,
    void *
) {
    const int priority = survival_android_log_prio_from_ggml(level);
    __android_log_write(priority, LOG_TAG, text);
}
