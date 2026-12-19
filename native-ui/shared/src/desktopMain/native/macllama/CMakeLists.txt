cmake_minimum_required(VERSION 3.22.1)
set(CMAKE_OSX_ARCHITECTURES "arm64" CACHE STRING "目标架构" FORCE)
set(CMAKE_OSX_DEPLOYMENT_TARGET "13.0" CACHE STRING "最低 macOS 版本" FORCE)
project("infinity_llama_mac" LANGUAGES C CXX OBJC OBJCXX)

option(INFINITY_ENABLE_MTMD "Enable libmtmd vision projector" ON)

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
set(GGML_METAL ON CACHE BOOL "" FORCE)
set(GGML_METAL_EMBED_LIBRARY ON CACHE BOOL "" FORCE)
set(GGML_ACCELERATE ON CACHE BOOL "" FORCE)
set(GGML_BLAS ON CACHE BOOL "" FORCE)
set(GGML_BLAS_VENDOR "Apple" CACHE STRING "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD ${INFINITY_ENABLE_MTMD} CACHE BOOL "" FORCE)
set(MTMD_VIDEO OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)

set(INFINITY_LLAMA_SOURCE_DIR "" CACHE PATH "已校验并解压的 llama.cpp 源码目录")
set(INFINITY_NATIVE_LIB_CPP "" CACHE FILEPATH "共用 JNI 桥接源码文件")
set(JAVA_INCLUDE_DIR "" CACHE PATH "JDK JNI 头文件目录")
set(JAVA_INCLUDE_DIR2 "" CACHE PATH "JDK Darwin JNI 头文件目录")

if(NOT EXISTS "${INFINITY_NATIVE_LIB_CPP}" OR
   NOT EXISTS "${JAVA_INCLUDE_DIR}/jni.h" OR
   NOT EXISTS "${JAVA_INCLUDE_DIR2}/jni_md.h")
    message(FATAL_ERROR "需要指定 JNI 桥接源码文件和包含 Darwin JNI 头文件的 JDK")
endif()

if(INFINITY_LLAMA_SOURCE_DIR)
    set(LLAMA_SRC_DIR "${INFINITY_LLAMA_SOURCE_DIR}")
    add_subdirectory("${LLAMA_SRC_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/llama-cpp-build")
else()
    include(FetchContent)
    FetchContent_Declare(
        llama_cpp
        # 与 Android 共用 llama.cpp b12076。
        URL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/36ee3caf7aa2dcb0210bedab1b61ee9f269765d3
        URL_HASH SHA256=f10eaf455fff10745f702a78760ea42c00a482db1ad6be16136de9b744653deb
    )
    FetchContent_MakeAvailable(llama_cpp)
    set(LLAMA_SRC_DIR "${llama_cpp_SOURCE_DIR}")
endif()

add_library(infinity_llama SHARED "${INFINITY_NATIVE_LIB_CPP}")
target_compile_definitions(infinity_llama PRIVATE INFINITY_ENABLE_MTMD=$<BOOL:${INFINITY_ENABLE_MTMD}>)
target_link_libraries(infinity_llama PRIVATE
    llama
    $<$<BOOL:${INFINITY_ENABLE_MTMD}>:mtmd>
    "-framework Foundation"
    "-framework Metal"
    "-framework MetalKit"
    "-framework Accelerate"
)
target_include_directories(infinity_llama PRIVATE
    "${JAVA_INCLUDE_DIR}"
    "${JAVA_INCLUDE_DIR2}"
    "${LLAMA_SRC_DIR}/include"
    "${LLAMA_SRC_DIR}/ggml/include"
    "$<$<BOOL:${INFINITY_ENABLE_MTMD}>:${LLAMA_SRC_DIR}/tools/mtmd>"
)
set_target_properties(infinity_llama PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
    OUTPUT_NAME "infinity_llama"
    INSTALL_NAME_DIR "@rpath"
    BUILD_WITH_INSTALL_RPATH ON
    MACOSX_RPATH ON
)
