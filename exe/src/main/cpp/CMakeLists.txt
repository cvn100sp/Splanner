
cmake_minimum_required(VERSION 3.24)

project(windowshello LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(MSVC)
    add_compile_options(/utf-8)
endif()

find_package(JNI REQUIRED)

add_library(windowshello SHARED
    winHello.cpp
)

target_include_directories(windowshello PRIVATE
    ${JNI_INCLUDE_DIRS}
)

target_link_libraries(windowshello PRIVATE
    windowsapp
    shell32
    propsys
    ole32
    uuid
)

set_target_properties(windowshello PROPERTIES
    PREFIX ""
    OUTPUT_NAME "windowshello"
    # Visual Studio appends the active configuration (for example, Release).
    # Gradle packages this DLL from build/Release/windowshello.dll.
    RUNTIME_OUTPUT_DIRECTORY "${CMAKE_BINARY_DIR}"
)

# Windows Search protocol handler
add_subdirectory(winrtSearchProvider)
