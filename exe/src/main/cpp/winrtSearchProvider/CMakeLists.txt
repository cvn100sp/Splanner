cmake_minimum_required(VERSION 3.24)

# This directory is normally added from exe/src/main/cpp. Keep it
# independently configurable for native-provider-only diagnostics.
if(CMAKE_CURRENT_SOURCE_DIR STREQUAL CMAKE_SOURCE_DIR)
    project(SplannerSearchProvider LANGUAGES CXX)
endif()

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
    # With the Visual Studio generator used by Gradle, this becomes
    # build/winrtSearchProvider/Release/SplannerSearchProvider.dll.
    RUNTIME_OUTPUT_DIRECTORY "${CMAKE_BINARY_DIR}/winrtSearchProvider"
)
