# Builds the sc68 decoder library: the decoding part of sc68 (third_party/sc68), the decoder API
# (native/include/sc68_decoder.h) and, unless SC68_JNI is OFF, its JNI binding for com.b3dgs.sc68.Sc68.
#
# Outputs one shared library: libsc68.so (Linux, Android), libsc68.dylib (macOS), sc68.dll (Windows).
# Its only dependencies are the C library, the math library, the threads library and zlib.

cmake_minimum_required(VERSION 3.16)

file(READ "${CMAKE_CURRENT_SOURCE_DIR}/third_party/sc68/REVISION" SC68_REVISION)
string(STRIP "${SC68_REVISION}" SC68_REVISION)
file(READ "${CMAKE_CURRENT_SOURCE_DIR}/VERSION" SC68_DECODER_VERSION)
string(STRIP "${SC68_DECODER_VERSION}" SC68_DECODER_VERSION)

project(sc68 VERSION ${SC68_DECODER_VERSION} LANGUAGES C)

option(SC68_JNI "Build the JNI binding of com.b3dgs.sc68.Sc68" ON)
option(SC68_ZLIB "Read gzip compressed sc68 files (needs zlib)" ON)
option(SC68_STATIC_ZLIB "Link zlib statically" OFF)
option(SC68_TESTS "Build the native tests" ON)

set(CMAKE_C_STANDARD 99)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_VISIBILITY_PRESET hidden)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
if(NOT CMAKE_BUILD_TYPE AND NOT CMAKE_CONFIGURATION_TYPES)
  set(CMAKE_BUILD_TYPE Release)
endif()

# ---------------------------------------------------------------------------------------------------
# Configuration header
# ---------------------------------------------------------------------------------------------------

include(CheckIncludeFile)
include(CheckSymbolExists)

check_include_file(assert.h HAVE_ASSERT_H)
check_include_file(fcntl.h HAVE_FCNTL_H)
check_include_file(libgen.h HAVE_LIBGEN_H)
check_include_file(limits.h HAVE_LIMITS_H)
check_include_file(stdint.h HAVE_STDINT_H)
check_include_file(stdlib.h HAVE_STDLIB_H)
check_include_file(string.h HAVE_STRING_H)
check_include_file(sys/types.h HAVE_SYS_TYPES_H)
check_include_file(unistd.h HAVE_UNISTD_H)
if(HAVE_LIBGEN_H)
  check_symbol_exists(basename libgen.h HAVE_BASENAME)
endif()
check_symbol_exists(getenv stdlib.h HAVE_GETENV)
if(HAVE_UNISTD_H)
  check_symbol_exists(fsync unistd.h HAVE_FSYNC)
  check_symbol_exists(fdatasync unistd.h HAVE_FDATASYNC)
  check_symbol_exists(sleep unistd.h HAVE_SLEEP)
  check_symbol_exists(usleep unistd.h HAVE_USLEEP)
endif()

set(SC68_ZLIB_TARGET "")
if(SC68_ZLIB)
  if(SC68_STATIC_ZLIB)
    set(ZLIB_USE_STATIC_LIBS ON)
  endif()
  find_package(ZLIB REQUIRED)
  set(HAVE_ZLIB_H 1)
  set(FILE68_Z "${ZLIB_VERSION_STRING}")
  if(NOT FILE68_Z)
    set(FILE68_Z "zlib")
  endif()
  set(SC68_ZLIB_TARGET ZLIB::ZLIB)
endif()

configure_file(cmake/config.h.in "${CMAKE_CURRENT_BINARY_DIR}/config/config.h")
configure_file(cmake/file68_features.h.in "${CMAKE_CURRENT_BINARY_DIR}/config/sc68/file68_features.h")

# ---------------------------------------------------------------------------------------------------
# Sources of sc68 (third_party/sc68, copied unchanged by scripts/import-sc68.sh)
# ---------------------------------------------------------------------------------------------------

set(SC68_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/sc68")

set(UNICE68_SOURCES
  ${SC68_DIR}/unice68/unice68_unpack.c
  ${SC68_DIR}/unice68/unice68_pack.c
  ${SC68_DIR}/unice68/unice68_version.c)

set(FILE68_SOURCES
  ${SC68_DIR}/file68/src/endian68.c
  ${SC68_DIR}/file68/src/error68.c
  ${SC68_DIR}/file68/src/file68.c
  ${SC68_DIR}/file68/src/gzip68.c
  ${SC68_DIR}/file68/src/ice68.c
  ${SC68_DIR}/file68/src/init68.c
  ${SC68_DIR}/file68/src/msg68.c
  ${SC68_DIR}/file68/src/option68.c
  ${SC68_DIR}/file68/src/registry68.c
  ${SC68_DIR}/file68/src/rsc68.c
  ${SC68_DIR}/file68/src/string68.c
  ${SC68_DIR}/file68/src/timedb68.c
  ${SC68_DIR}/file68/src/uri68.c
  ${SC68_DIR}/file68/src/vfs68.c
  ${SC68_DIR}/file68/src/vfs68_ao.c
  ${SC68_DIR}/file68/src/vfs68_curl.c
  ${SC68_DIR}/file68/src/vfs68_fd.c
  ${SC68_DIR}/file68/src/vfs68_file.c
  ${SC68_DIR}/file68/src/vfs68_mem.c
  ${SC68_DIR}/file68/src/vfs68_null.c
  ${SC68_DIR}/file68/src/vfs68_z.c)

set(LIBSC68_SOURCES
  ${SC68_DIR}/libsc68/src/api68.c
  ${SC68_DIR}/libsc68/src/conf68.c
  ${SC68_DIR}/libsc68/src/libsc68.c
  ${SC68_DIR}/libsc68/src/mixer68.c
  ${SC68_DIR}/libsc68/dial68/dial68.c
  ${SC68_DIR}/libsc68/dial68/dial_conf.c
  ${SC68_DIR}/libsc68/dial68/dial_finf.c
  ${SC68_DIR}/libsc68/dial68/dial_tsel.c
  ${SC68_DIR}/libsc68/io68/io68.c
  ${SC68_DIR}/libsc68/io68/mfp_io.c
  ${SC68_DIR}/libsc68/io68/mfpemul.c
  ${SC68_DIR}/libsc68/io68/mw_io.c
  ${SC68_DIR}/libsc68/io68/mwemul.c
  ${SC68_DIR}/libsc68/io68/paula_io.c
  ${SC68_DIR}/libsc68/io68/paulaemul.c
  ${SC68_DIR}/libsc68/io68/shifter_io.c
  ${SC68_DIR}/libsc68/io68/ym_blep.c
  ${SC68_DIR}/libsc68/io68/ym_dump.c
  ${SC68_DIR}/libsc68/io68/ym_envel.c
  ${SC68_DIR}/libsc68/io68/ym_io.c
  ${SC68_DIR}/libsc68/io68/ym_puls.c
  ${SC68_DIR}/libsc68/io68/ymemul.c
  ${SC68_DIR}/libsc68/emu68/emu68.c
  ${SC68_DIR}/libsc68/emu68/error68.c
  ${SC68_DIR}/libsc68/emu68/getea68.c
  ${SC68_DIR}/libsc68/emu68/inst68.c
  ${SC68_DIR}/libsc68/emu68/ioplug68.c
  ${SC68_DIR}/libsc68/emu68/mem68.c
  ${SC68_DIR}/libsc68/emu68/line0_68.c
  ${SC68_DIR}/libsc68/emu68/line1_68.c
  ${SC68_DIR}/libsc68/emu68/line2_68.c
  ${SC68_DIR}/libsc68/emu68/line3_68.c
  ${SC68_DIR}/libsc68/emu68/line4_68.c
  ${SC68_DIR}/libsc68/emu68/line5_68.c
  ${SC68_DIR}/libsc68/emu68/line6_68.c
  ${SC68_DIR}/libsc68/emu68/line7_68.c
  ${SC68_DIR}/libsc68/emu68/line8_68.c
  ${SC68_DIR}/libsc68/emu68/line9_68.c
  ${SC68_DIR}/libsc68/emu68/lineA_68.c
  ${SC68_DIR}/libsc68/emu68/lineB_68.c
  ${SC68_DIR}/libsc68/emu68/lineC_68.c
  ${SC68_DIR}/libsc68/emu68/lineD_68.c
  ${SC68_DIR}/libsc68/emu68/lineE_68.c
  ${SC68_DIR}/libsc68/emu68/lineF_68.c
  ${SC68_DIR}/libsc68/emu68/table68.c)

# One object library for the sources of sc68, compiled as their Makefiles do. Their warnings are
# theirs: the sources stay unchanged, so they are not compiled with the warnings of the decoder.
add_library(sc68_core OBJECT ${UNICE68_SOURCES} ${FILE68_SOURCES} ${LIBSC68_SOURCES})
target_compile_definitions(sc68_core PRIVATE HAVE_CONFIG_H)
target_include_directories(sc68_core
  PRIVATE
    "${CMAKE_CURRENT_BINARY_DIR}/config"
    "${CMAKE_CURRENT_BINARY_DIR}/config/sc68"
    ${SC68_DIR}/unice68
    ${SC68_DIR}/file68
    ${SC68_DIR}/file68/sc68
    ${SC68_DIR}/file68/src
    ${SC68_DIR}/libsc68
    ${SC68_DIR}/libsc68/sc68
    ${SC68_DIR}/libsc68/emu68
    ${SC68_DIR}/libsc68/io68)
if(SC68_ZLIB)
  target_include_directories(sc68_core PRIVATE ${ZLIB_INCLUDE_DIRS})
endif()
if(CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
  target_compile_options(sc68_core PRIVATE -w)
endif()

# ---------------------------------------------------------------------------------------------------
# Decoder
# ---------------------------------------------------------------------------------------------------

set(DECODER_SOURCES native/src/sc68_decoder.c)

function(sc68_decoder_options target)
  target_compile_definitions(${target} PRIVATE
    SC68_DECODER_VERSION="${SC68_DECODER_VERSION}"
    SC68_REVISION_TEXT="${SC68_REVISION}")
  target_include_directories(${target}
    PUBLIC native/include
    PRIVATE
      "${CMAKE_CURRENT_BINARY_DIR}/config"
      ${SC68_DIR}/libsc68
      ${SC68_DIR}/file68)
  if(CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(${target} PRIVATE -Wall -Wextra)
  endif()
endfunction()

find_package(Threads REQUIRED)
set(SC68_SYSTEM_LIBS Threads::Threads ${SC68_ZLIB_TARGET})
if(NOT WIN32 AND NOT APPLE)
  list(APPEND SC68_SYSTEM_LIBS m)
endif()

# Static library for the native tests and for C users.
add_library(sc68_decoder_static STATIC ${DECODER_SOURCES} $<TARGET_OBJECTS:sc68_core>)
sc68_decoder_options(sc68_decoder_static)
target_link_libraries(sc68_decoder_static PUBLIC ${SC68_SYSTEM_LIBS})

# Shared library: the decoder and, with SC68_JNI, its JNI binding.
set(SHARED_SOURCES ${DECODER_SOURCES})
if(SC68_JNI)
  list(APPEND SHARED_SOURCES native/src/sc68_jni.c)
endif()
add_library(sc68 SHARED ${SHARED_SOURCES} $<TARGET_OBJECTS:sc68_core>)
sc68_decoder_options(sc68)
target_link_libraries(sc68 PRIVATE ${SC68_SYSTEM_LIBS})
if(WIN32)
  # sc68.dll, without the lib prefix of MinGW, and without a dependency on the MinGW runtime DLLs.
  set_target_properties(sc68 PROPERTIES PREFIX "")
  target_link_options(sc68 PRIVATE -static-libgcc -static)
  if(CMAKE_SIZEOF_VOID_P EQUAL 4)
    # 32-bit x86: the JNI functions are __stdcall. Export them without the @<size> suffix of their decorated name,
    # under the plain name the JVM looks for.
    target_link_options(sc68 PRIVATE -Wl,--kill-at)
  endif()
endif()
if(NOT APPLE AND CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
  # No symbol table in release builds: only the exported functions stay visible.
  target_link_options(sc68 PRIVATE $<$<CONFIG:Release>:-s>)
endif()
if(ANDROID)
  # 16 KB pages, required by Android 15 and later on 64-bit devices.
  target_link_options(sc68 PRIVATE "-Wl,-z,max-page-size=16384")
endif()

if(SC68_JNI)
  if(ANDROID)
    # jni.h is part of the NDK sysroot.
  else()
    find_package(JNI REQUIRED COMPONENTS JVM)
    target_include_directories(sc68 PRIVATE ${JNI_INCLUDE_DIRS})
  endif()
endif()

# ---------------------------------------------------------------------------------------------------
# Tests
# ---------------------------------------------------------------------------------------------------

if(SC68_TESTS AND NOT CMAKE_CROSSCOMPILING)
  enable_testing()
  add_executable(sc68_decoder_test native/test/sc68_decoder_test.c)
  target_link_libraries(sc68_decoder_test PRIVATE sc68_decoder_static)
  if(CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(sc68_decoder_test PRIVATE -Wall -Wextra)
  endif()
  add_test(NAME sc68_decoder_test
           COMMAND sc68_decoder_test "${CMAKE_CURRENT_SOURCE_DIR}/src/test/resources/com/b3dgs/sc68/tone.sc68")
endif()
