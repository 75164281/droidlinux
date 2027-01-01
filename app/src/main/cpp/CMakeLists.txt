cmake_minimum_required(VERSION 3.18.1)
project(pty C)

add_library(pty SHARED pty.c)
target_link_libraries(pty)

# 16KB 页对齐（Android 15+ 要求）
target_link_options(pty PRIVATE "-Wl,-z,max-page-size=16384")
