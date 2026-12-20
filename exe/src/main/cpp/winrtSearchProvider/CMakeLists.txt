cmake_minimum_required(VERSION 3.24)

project(SplannerSearchProvider LANGUAGES CXX)

if(NOT WIN32)
    message(FATAL_ERROR "SplannerSearchProvider is a Windows-only COM component.")
endif()

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(SplannerSearchProvider SHARED
    SearchProvider.cpp
    SearchProvider.def
)

target_compile_definitions(SplannerSearchProvider PRIVATE
    UNICODE
    _UNICODE
    WIN32_LEAN_AND_MEAN
    NOMINMAX
)

target_link_libraries(SplannerSearchProvider PRIVATE
    ole32
    advapi32
    propsys
)

if(MSVC)
    target_compile_options(SplannerSearchProvider PRIVATE
        /W4
        /permissive-
    )
endif()

set_target_properties(SplannerSearchProvider PROPERTIES
    PREFIX ""
    OUTPUT_NAME "SplannerSearchProvider"
    RUNTIME_OUTPUT_DIRECTORY "${CMAKE_BINARY_DIR}/winrtSearchProvider"
)
