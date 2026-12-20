cmake_minimum_required(VERSION 3.22.1)
project("infinity_voice_llama")

option(INFINITY_ENABLE_LOCAL_INFERENCE "Build the local llama.cpp inference engine" ON)
option(INFINITY_ENABLE_MTMD "Enable libmtmd vision projector" OFF)

# 32 位 ABI 不编译推理引擎；Infinity Voice 默认仅打包 arm64-v8a。
if(ANDROID_ABI STREQUAL "armeabi-v7a" OR ANDROID_ABI STREQUAL "x86")
    set(INFINITY_ENABLE_LOCAL_INFERENCE OFF)
endif()

# 所有共享库（含静态并入的 llama/ggml）强制按 16KB 最大页大小链接，兼容 Android 15+ 16KB 页设备。
string(APPEND CMAKE_SHARED_LINKER_FLAGS " -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384")

if(NOT INFINITY_ENABLE_LOCAL_INFERENCE)
    set(_infinity_disabled_variant_inputs
        "${CMAKE_EXPORT_COMPILE_COMMANDS}"
        "${CMAKE_LIBRARY_OUTPUT_DIRECTORY}"
        "${CMAKE_RUNTIME_OUTPUT_DIRECTORY}"
    )
    unset(_infinity_disabled_variant_inputs)
    message(STATUS "Infinity Voice local inference is disabled for this variant")
    return()
endif()

# Infinity Voice 仅需纯文本整理推理，强制关闭 libmtmd 视觉投影器以缩减原生库体积与编译耗时。
set(INFINITY_ENABLE_MTMD OFF)
set(LLAMA_BUILD_MTMD OFF CACHE BOOL "Disable libmtmd vision projector in Infinity Voice" FORCE)

set(INFINITY_LLAMA_SOURCE_DIR "" CACHE PATH "Optional pre-extracted llama.cpp b12076 source directory")

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
add_compile_options(
    "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=infinity-voice-native"
    "-ffile-prefix-map=${CMAKE_BINARY_DIR}=infinity-voice-native-build"
    "-ffile-prefix-map=${CMAKE_ANDROID_NDK}=android-ndk"
)

# 在加载 llama.cpp CMake 子工程前锁定最小纯文本 CPU 编译开关
set(BUILD_SHARED_LIBS      OFF CACHE BOOL "静态链接 llama/ggml 到 JNI 库" FORCE)
set(GGML_NATIVE            OFF CACHE BOOL "不使用构建主机 CPU 特性" FORCE)
set(LLAMA_BUILD_TOOLS      OFF CACHE BOOL "" FORCE)
set(MTMD_VIDEO             OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON     OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN            OFF CACHE BOOL "Android 默认关闭 Vulkan 着色器交叉编译" FORCE)
set(GGML_CUDA              OFF CACHE BOOL "Disable CUDA on Android" FORCE)
set(GGML_METAL             OFF CACHE BOOL "Disable Metal on Android" FORCE)
set(LLAMA_BUILD_TESTS      OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER     OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL             OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP            OFF CACHE BOOL "" FORCE)

if(INFINITY_LLAMA_SOURCE_DIR AND EXISTS "${INFINITY_LLAMA_SOURCE_DIR}/CMakeLists.txt")
    message(STATUS "Using local llama.cpp source override: ${INFINITY_LLAMA_SOURCE_DIR}")
    set(LLAMA_SRC_DIR "${INFINITY_LLAMA_SOURCE_DIR}")
    add_subdirectory("${LLAMA_SRC_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/llama-cpp-build")
else()
    include(FetchContent)
    FetchContent_Declare(
        llama_cpp
        # llama.cpp b12076，与 :app 及 :core-local-llm 锁定同一源码提交与 SHA-256。
        URL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/36ee3caf7aa2dcb0210bedab1b61ee9f269765d3
        URL_HASH SHA256=f10eaf455fff10745f702a78760ea42c00a482db1ad6be16136de9b744653deb
    )
    FetchContent_MakeAvailable(llama_cpp)
    set(LLAMA_SRC_DIR "${llama_cpp_SOURCE_DIR}")
endif()

add_library(infinity_llama SHARED
    ../../../../core-local-llm/src/native/llama/native-lib.cpp
)
target_compile_definitions(infinity_llama PRIVATE INFINITY_ENABLE_MTMD=0)

find_library(log-lib log)

target_link_libraries(infinity_llama
    llama
    ${log-lib}
)
target_include_directories(infinity_llama PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${LLAMA_SRC_DIR}/include
    ${LLAMA_SRC_DIR}/ggml/include
)

set_target_properties(infinity_llama PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
)
