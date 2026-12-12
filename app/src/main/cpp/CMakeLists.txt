cmake_minimum_required(VERSION 3.22.1)
project(bitstreamguard LANGUAGES CXX)

add_library(bitstreamguard SHARED guard.cpp)

find_library(log-lib log)
target_link_libraries(bitstreamguard ${log-lib})
target_compile_features(bitstreamguard PRIVATE cxx_std_17)

# The build script passes the per-build, XOR-obfuscated digest of classes*.dex
# here. When it is absent the native side skips the digest comparison (the
# header self-consistency check still runs).
if(DEFINED GUARD_DEX_REF AND NOT "${GUARD_DEX_REF}" STREQUAL "")
    target_compile_definitions(bitstreamguard PRIVATE GUARD_DEX_REF="${GUARD_DEX_REF}")
endif()