cmake_minimum_required(VERSION 3.22.1)
project(llama_bridge LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(ANDROID)
    add_link_options("-Wl,-z,max-page-size=16384")
endif()

set(LLAMA_SRC "")
get_filename_component(REPO_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../../.." ABSOLUTE)
set(VENDORED_LLAMA_SRC "${REPO_ROOT}/third_party/llama.cpp-b8565")
set(REFERENCES_LLAMA_SRC "${REPO_ROOT}/References/llama.cpp-b8565")
set(REFERENCES_UPPER_LLAMA_SRC "${REPO_ROOT}/REFERENCES/llama.cpp-b8565")

if(DEFINED LLAMA_CPP_SOURCE_DIR AND EXISTS "${LLAMA_CPP_SOURCE_DIR}")
    set(LLAMA_SRC "${LLAMA_CPP_SOURCE_DIR}")
elseif(EXISTS "${VENDORED_LLAMA_SRC}/CMakeLists.txt")
    set(LLAMA_SRC "${VENDORED_LLAMA_SRC}")
elseif(EXISTS "${REFERENCES_LLAMA_SRC}/CMakeLists.txt")
    set(LLAMA_SRC "${REFERENCES_LLAMA_SRC}")
elseif(EXISTS "${REFERENCES_UPPER_LLAMA_SRC}/CMakeLists.txt")
    set(LLAMA_SRC "${REFERENCES_UPPER_LLAMA_SRC}")
endif()

set(LLAMA_BUILD_COMMON ON CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_WEBUI OFF CACHE BOOL "" FORCE)
set(LLAMA_INSTALL_VERSION "0" CACHE STRING "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)

if(LLAMA_SRC)
    message(STATUS "Using llama.cpp sources from ${LLAMA_SRC}")

    add_subdirectory(${LLAMA_SRC} build-llama)
    add_subdirectory(${LLAMA_SRC}/tools/mtmd build-llama-mtmd)

    # Android's Debug configuration otherwise runs the tensor kernels at -O0.
    # Keep debug symbols, while making on-device model and vision checks practical.
    if(ANDROID)
        foreach(native_target ggml ggml-base ggml-cpu llama common mtmd)
            if(TARGET ${native_target})
                target_compile_options(${native_target} PRIVATE "$<$<CONFIG:Debug>:-O2>")
            endif()
        endforeach()
    endif()

    add_library(
        llama_bridge
        SHARED
        llama_bridge.cpp
    )

    target_include_directories(
        llama_bridge
        PRIVATE
        ${LLAMA_SRC}
        ${LLAMA_SRC}/common
        ${LLAMA_SRC}/include
        ${LLAMA_SRC}/ggml/include
        ${LLAMA_SRC}/ggml/src
        ${LLAMA_SRC}/tools/mtmd
    )

    target_link_libraries(
        llama_bridge
        llama
        common
        mtmd
        android
        log
    )
else()
    message(WARNING "llama.cpp sources are unavailable; building runtime-unavailable llama_bridge")

    add_library(
        llama_bridge
        SHARED
        llama_bridge_unavailable.cpp
    )

    target_link_libraries(
        llama_bridge
        android
        log
    )
endif()
