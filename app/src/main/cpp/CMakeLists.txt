cmake_minimum_required(VERSION 3.22.1)
project(xnn_threads C)

# XnnDelegate.kt: LiteRT's XNNPACK on the threads asked for. LiteRT itself is found at run time (dlopen).
add_library(xnn_threads SHARED xnn_threads.c)
target_link_libraries(xnn_threads dl)
