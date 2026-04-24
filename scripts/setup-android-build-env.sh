#!/bin/sh

find_android_sdk() {
    for candidate in \
        "${ANDROID_SDK_ROOT:-}" \
        "${ANDROID_HOME:-}" \
        "$HOME/android-sdk" \
        "$HOME/Android/Sdk" \
        "/usr/local/lib/android/sdk" \
        "/opt/android-sdk"
    do
        if [ -n "${candidate}" ] && [ -d "${candidate}/platforms" ] && [ -d "${candidate}/build-tools" ]; then
            printf '%s\n' "${candidate}"
            return 0
        fi
    done

    return 1
}

find_java_home() {
    for candidate in \
        "${JAVA_HOME:-}" \
        "/usr/lib/jvm/java-17-openjdk-amd64" \
        "/usr/lib/jvm/java-21-openjdk-amd64" \
        "/usr/lib/jvm/java-17-openjdk" \
        "/usr/lib/jvm/java-21-openjdk"
    do
        if [ -n "${candidate}" ] && [ -x "${candidate}/bin/java" ]; then
            printf '%s\n' "${candidate}"
            return 0
        fi
    done

    return 1
}

if [ -f "./settings.gradle.kts" ] && [ -d "./app" ]; then
    ROOT_DIR=$(pwd)
else
    ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
fi
LOCAL_PROPERTIES_PATH="${ROOT_DIR}/local.properties"

ANDROID_SDK_PATH=$(find_android_sdk || true)
if [ -z "${ANDROID_SDK_PATH}" ]; then
    printf 'Unable to locate Android SDK. Set ANDROID_SDK_ROOT or ANDROID_HOME.\n' >&2
    return 1 2>/dev/null || exit 1
fi

JAVA_HOME_PATH=$(find_java_home || true)
if [ -z "${JAVA_HOME_PATH}" ]; then
    printf 'Unable to locate a usable JDK. Set JAVA_HOME to a JDK 17+ installation.\n' >&2
    return 1 2>/dev/null || exit 1
fi

export ANDROID_SDK_ROOT="${ANDROID_SDK_PATH}"
export ANDROID_HOME="${ANDROID_SDK_PATH}"
export JAVA_HOME="${JAVA_HOME_PATH}"
export PATH="${JAVA_HOME}/bin:${ANDROID_SDK_ROOT}/platform-tools:${PATH}"

if [ ! -f "${LOCAL_PROPERTIES_PATH}" ]; then
    printf 'sdk.dir=%s\n' "${ANDROID_SDK_ROOT}" > "${LOCAL_PROPERTIES_PATH}"
fi
