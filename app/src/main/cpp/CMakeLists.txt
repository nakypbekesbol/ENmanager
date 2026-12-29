cmake_minimum_required(VERSION 3.22.1)
project(enaudio LANGUAGES CXX)

add_library(enaudio SHARED enaudio.cpp)

target_link_libraries(enaudio PRIVATE ${CMAKE_DL_LIBS} log)
