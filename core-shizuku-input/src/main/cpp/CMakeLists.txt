cmake_minimum_required(VERSION 3.22.1)
project(uhid_bridge CXX)

add_library(uhid_bridge SHARED uhid_bridge.cpp)
target_compile_options(uhid_bridge PRIVATE -Wall -Wextra)
target_link_libraries(uhid_bridge log)
