cmake_minimum_required(VERSION 3.22.1)
project(exambrodx_policy_bridge LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(RUST_POLICY_LIBRARY
    "${CMAKE_CURRENT_LIST_DIR}/../../../build/generated/rustJniLibs/${ANDROID_ABI}/libexambrodx_policy_core.so"
)

add_library(exambrodx_policy_core SHARED IMPORTED GLOBAL)
set_target_properties(exambrodx_policy_core PROPERTIES
    IMPORTED_LOCATION "${RUST_POLICY_LIBRARY}"
)

add_library(exambrodx_policy_bridge SHARED native_policy_bridge.cpp)
target_link_libraries(exambrodx_policy_bridge PRIVATE exambrodx_policy_core log)
