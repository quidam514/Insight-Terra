#!/bin/sh

set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
DEBUG_KEYSTORE=${DEBUG_KEYSTORE:-"$HOME/.android/debug.keystore"}
UNSIGNED_APK="$ROOT_DIR/app/build/outputs/apk/release/app-release-unsigned.apk"
SIGNED_APK="$ROOT_DIR/app/build/outputs/apk/release/app-release-debug-signed.apk"

. "${ROOT_DIR}/scripts/setup-android-build-env.sh"

find_apksigner() {
    if [ "${APKSIGNER:-}" ] && [ -x "${APKSIGNER}" ]; then
        printf '%s\n' "${APKSIGNER}"
        return 0
    fi

    for sdk_root in "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "$HOME/android-sdk" "$HOME/Android/Sdk" "/usr/local/lib/android/sdk"; do
        if [ -n "${sdk_root}" ] && [ -d "${sdk_root}/build-tools" ]; then
            find "${sdk_root}/build-tools" -path '*/apksigner' -type f 2>/dev/null | sort | tail -n 1
            return 0
        fi
    done

    return 1
}

if [ ! -f "${DEBUG_KEYSTORE}" ]; then
    printf 'Missing debug keystore: %s\n' "${DEBUG_KEYSTORE}" >&2
    exit 1
fi

APKSIGNER_BIN=$(find_apksigner || true)
if [ -z "${APKSIGNER_BIN}" ] || [ ! -x "${APKSIGNER_BIN}" ]; then
    printf 'Unable to locate apksigner. Set APKSIGNER or ANDROID_SDK_ROOT.\n' >&2
    exit 1
fi

cd "${ROOT_DIR}"

./gradlew \
    -PallowEmbeddedPackStoreReleaseFallback=true \
    :app:assembleRelease \
    :app:lintRelease

if [ ! -f "${UNSIGNED_APK}" ]; then
    printf 'Unsigned release APK was not produced: %s\n' "${UNSIGNED_APK}" >&2
    exit 1
fi

rm -f "${SIGNED_APK}" "${SIGNED_APK}.idsig"
"${APKSIGNER_BIN}" sign \
    --ks "${DEBUG_KEYSTORE}" \
    --ks-key-alias androiddebugkey \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "${SIGNED_APK}" \
    "${UNSIGNED_APK}"

"${APKSIGNER_BIN}" verify --print-certs "${SIGNED_APK}"
printf 'Installable release APK: %s\n' "${SIGNED_APK}"
