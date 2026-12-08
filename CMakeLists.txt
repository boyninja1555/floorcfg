cmake_minimum_required(VERSION 3.3...4.2)
project(floorcfg LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Library
add_library(floorcfg STATIC floorcfg.cpp)
target_include_directories(floorcfg PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}")
if(MSVC)
	target_compile_options(floorcfg PRIVATE /O2 /W4)
else()
	target_compile_options(floorcfg PRIVATE -O2 -Wall -Wextra)
endif()