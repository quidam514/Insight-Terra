#include <jni.h>
#include <string>

namespace {
constexpr jint RUNTIME_UNAVAILABLE_CODE = -100;
constexpr const char * RUNTIME_UNAVAILABLE_MESSAGE =
    "Local LLM runtime is unavailable in this build. Configure LLAMA_CPP_SOURCE_DIR "
    "or vendor third_party/llama.cpp-b8565 before attempting on-device inference.";
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_isRuntimeAvailable(
    JNIEnv *,
    jobject
) {
    return JNI_FALSE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_runtimeStatusCode(
    JNIEnv *,
    jobject
) {
    return 1;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_runtimeStatusMessage(
    JNIEnv * env,
    jobject
) {
    return env->NewStringUTF(RUNTIME_UNAVAILABLE_MESSAGE);
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_initRuntime(
    JNIEnv *,
    jobject,
    jstring
) {}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_loadModel(
    JNIEnv *,
    jobject,
    jstring,
    jboolean,
    jboolean
) {
    return RUNTIME_UNAVAILABLE_CODE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_prepareContext(
    JNIEnv *,
    jobject,
    jint,
    jstring,
    jstring,
    jint,
    jfloat,
    jint,
    jfloat,
    jfloat,
    jfloat
) {
    return RUNTIME_UNAVAILABLE_CODE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processSystemPrompt(
    JNIEnv *,
    jobject,
    jstring
) {
    return RUNTIME_UNAVAILABLE_CODE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processUserPrompt(
    JNIEnv *,
    jobject,
    jstring,
    jint
) {
    return RUNTIME_UNAVAILABLE_CODE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_processUserPromptWithImages(
    JNIEnv *,
    jobject,
    jstring,
    jobjectArray,
    jint
) {
    return RUNTIME_UNAVAILABLE_CODE;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_generateNextToken(
    JNIEnv *,
    jobject
) {
    return nullptr;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_cancelGeneration(
    JNIEnv *,
    jobject
) {
}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_unloadModel(
    JNIEnv *,
    jobject
) {}

extern "C"
JNIEXPORT void JNICALL
Java_com_vasyl_survivalai_core_llm_NativeBridge_shutdownRuntime(
    JNIEnv *,
    jobject
) {}
