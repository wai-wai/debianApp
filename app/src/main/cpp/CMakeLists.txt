cmake_minimum_required(VERSION 3.22)
project(vmprobe C)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)

add_library(probe SHARED probe.c)
target_link_libraries(probe log)