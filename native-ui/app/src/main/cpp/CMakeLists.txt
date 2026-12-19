cmake_minimum_required(VERSION 3.22.1)
project("infinity_llama")

option(INFINITY_ENABLE_LOCAL_INFERENCE "Build the local llama.cpp inference engine" OFF)
option(INFINITY_ENABLE_MTMD "Enable libmtmd vision projector" ON)
option(INFINITY_SIDELOAD "Sideload distribution" OFF)
option(INFINITY_RELEASE "Signed release build type" OFF)
if(INFINITY_RELEASE)
    set(INFINITY_ENABLE_LOCAL_INFERENCE ${INFINITY_SIDELOAD})
endif()
# llama.cpp 的 CPU 内核依赖 64 位 NEON 与 fp16 指令；32 位 ABI 不编译推理引擎，运行时门禁同步判定不可用。
if(ANDROID_ABI STREQUAL "armeabi-v7a" OR ANDROID_ABI STREQUAL "x86")
    set(INFINITY_ENABLE_LOCAL_INFERENCE OFF)
endif()

# 本工程所有共享库（含 FetchContent 拉取的 llama/ggml）显式按 16KB 最大页大小链接，兼容 16KB 页设备；
# APK 级检查见 scripts/ci/check-native-page-alignment.py。
string(APPEND CMAKE_SHARED_LINKER_FLAGS " -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384")

# 工作区持久文件身份只依赖NDK/libc；所有变体均提供，不触发推理引擎下载或初始化。
add_library(infinity_workspace_fs SHARED workspace-file-identity.cpp)
set_target_properties(infinity_workspace_fs PROPERTIES CXX_STANDARD 17 CXX_STANDARD_REQUIRED ON)

# 终端 PTY 桥接：重新编译 terminal-emulator 的 JNI 源码，替换其 AAR 内按 4KB 对齐的 libtermux.so（来源见 termux/README.md）。
add_library(termux SHARED termux/termux.c)

if(NOT INFINITY_ENABLE_LOCAL_INFERENCE)
    # 推理关闭时仍构建工作区文件身份与终端 PTY 桥接。
    set(_infinity_disabled_variant_inputs
        "${CMAKE_EXPORT_COMPILE_COMMANDS}"
        "${CMAKE_LIBRARY_OUTPUT_DIRECTORY}"
        "${CMAKE_RUNTIME_OUTPUT_DIRECTORY}"
    )
    unset(_infinity_disabled_variant_inputs)
    message(STATUS "Infinity Deck local inference is disabled for this variant")
    return()
endif()

# ──────────────────────────────────────────────────────────────
# Option: Use pre-built llama.cpp .so files instead of building
# from source. Set -DINFINITY_LLAMA_PREBUILT=ON to enable.
#
# When PREBUILT=ON, place .so files at:
#   app/src/main/jniLibs/arm64-v8a/libllama.so
#   app/src/main/jniLibs/armeabi-v7a/libllama.so
# And place llama.h header in: app/src/main/cpp/llama.h
# 启用 INFINITY_ENABLE_MTMD 时，同一 ABI 下还需提供同版本、关闭 MTMD_VIDEO 的 libmtmd.a，
# 并在 app/src/main/cpp 放置对应的 mtmd、llama 与 ggml 头文件。
# ──────────────────────────────────────────────────────────────
option(INFINITY_LLAMA_PREBUILT "Use pre-built llama.cpp .so files" OFF)
set(LLAMA_BUILD_MTMD ${INFINITY_ENABLE_MTMD} CACHE BOOL "" FORCE)

if(NOT INFINITY_LLAMA_PREBUILT)
    # ── Build llama.cpp from source via FetchContent ──
    include(FetchContent)
    set(CMAKE_POSITION_INDEPENDENT_CODE ON)
    add_compile_options(
        "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=infinity-native"
        "-ffile-prefix-map=${CMAKE_BINARY_DIR}=infinity-native-build"
        "-ffile-prefix-map=${CMAKE_ANDROID_NDK}=android-ndk"
    )

    # Configure llama.cpp options BEFORE fetching
    set(BUILD_SHARED_LIBS      OFF CACHE BOOL "静态链接 llama/ggml 到 JNI 库" FORCE)
    set(GGML_NATIVE            OFF CACHE BOOL "不使用构建主机 CPU 特性" FORCE)
    set(LLAMA_BUILD_TOOLS      OFF CACHE BOOL "" FORCE)
    set(MTMD_VIDEO             OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_COMMON     OFF CACHE BOOL "" FORCE)
    set(GGML_VULKAN            OFF CACHE BOOL "Vulkan needs host shader cross-compilation; enable only with proper host build" FORCE)
    set(GGML_CUDA              OFF CACHE BOOL "Disable CUDA (not on Android)" FORCE)
    set(GGML_METAL             OFF CACHE BOOL "Disable Metal (not on Android)" FORCE)
    set(LLAMA_BUILD_TESTS      OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES   OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER     OFF CACHE BOOL "" FORCE)
    set(LLAMA_CURL             OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP            OFF CACHE BOOL "" FORCE)

    FetchContent_Declare(
        llama_cpp
        # llama.cpp b12076，升版时一起校验 JNI API 和实际模型加载。
        URL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/36ee3caf7aa2dcb0210bedab1b61ee9f269765d3
        URL_HASH SHA256=f10eaf455fff10745f702a78760ea42c00a482db1ad6be16136de9b744653deb
    )
    FetchContent_MakeAvailable(llama_cpp)
endif()

# ── JNI bridge library ──
add_library(infinity_llama SHARED
    ../../../../core-local-llm/src/native/llama/native-lib.cpp
)
target_compile_definitions(infinity_llama PRIVATE INFINITY_ENABLE_MTMD=$<BOOL:${INFINITY_ENABLE_MTMD}>)

# Android log library
find_library(log-lib log)

if(NOT INFINITY_LLAMA_PREBUILT)
    target_link_libraries(infinity_llama
        llama
        $<$<BOOL:${INFINITY_ENABLE_MTMD}>:mtmd>
        ${log-lib}
    )
    target_include_directories(infinity_llama PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${llama_cpp_SOURCE_DIR}/include
        $<$<BOOL:${INFINITY_ENABLE_MTMD}>:${llama_cpp_SOURCE_DIR}/tools/mtmd>
    )
else()
    set(INFINITY_LLAMA_PREBUILT_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}")
    target_link_libraries(infinity_llama
        "$<$<BOOL:${INFINITY_ENABLE_MTMD}>:${INFINITY_LLAMA_PREBUILT_DIR}/libmtmd.a>"
        "${INFINITY_LLAMA_PREBUILT_DIR}/libllama.so"
        ${log-lib}
    )
    target_include_directories(infinity_llama PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
    )
endif()

# Strip debug symbols for release builds
set_target_properties(infinity_llama PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
)
