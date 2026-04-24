#!/bin/sh

set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
DRY_RUN=false

usage() {
    printf 'Usage: %s [--dry-run]\n' "$0" >&2
    exit 1
}

while [ "$#" -gt 0 ]; do
    case "$1" in
        --dry-run)
            DRY_RUN=true
            ;;
        *)
            usage
            ;;
    esac
    shift
done

remove_path() {
    target_path=$1
    if [ ! -e "${target_path}" ]; then
        return 0
    fi

    if [ "${DRY_RUN}" = "true" ]; then
        printf 'Would remove %s\n' "${target_path}"
        return 0
    fi

    rm -rf -- "${target_path}"
    printf 'Removed %s\n' "${target_path}"
}

find_generated_directories() {
    find \
        "${ROOT_DIR}/app" \
        "${ROOT_DIR}/core" \
        "${ROOT_DIR}/feature" \
        "${ROOT_DIR}/backend" \
        "${ROOT_DIR}/Insight Package Store" \
        -type d \
        \( -name build -o -name dist -o -name node_modules -o -name .cxx \) \
        -prune \
        -print 2>/dev/null
}

remove_path "${ROOT_DIR}/.gradle"
remove_path "${ROOT_DIR}/TEMP"
remove_path "${ROOT_DIR}/release"

find_generated_directories | while IFS= read -r generated_dir; do
    [ -n "${generated_dir}" ] || continue
    remove_path "${generated_dir}"
done

if [ "${DRY_RUN}" = "true" ]; then
    printf 'Dry run complete.\n'
else
    printf 'Workspace cleanup complete.\n'
fi
