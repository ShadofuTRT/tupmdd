cmake_minimum_required(VERSION 3.22.1)
project(memorylab_native LANGUAGES CXX)

add_library(memorylab_native SHARED native_mem_lab.cpp)

# Căn chỉnh ELF segment theo 16 KB (2^14) để tương thích cả NDK r27 lẫn r28+
target_link_options(memorylab_native PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,-z,common-page-size=16384"
)

find_library(log-lib log)
target_link_libraries(memorylab_native PRIVATE ${log-lib})
