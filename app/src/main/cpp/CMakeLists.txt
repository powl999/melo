# Native code for AutoMix.
#
# melo_analysis: whole-track DSP analysis (tempo/key/energy/structure), the log-mel front end the
# Beat This! beat/downbeat model reads, and the linear-frequency STFT the open-unmix vocal model
# reads. Both models run through ONNX Runtime on the Kotlin side, not here.
# melo_loopmix: the loop mix, two Signalsmith Stretch decks looping whole bars on a ramping tempo,
# rendered inside the outgoing player's audio sink.
# The shared sources live under the repository's root native/ tree.

cmake_minimum_required(VERSION 3.22.1)
project(melo_native LANGUAGES C CXX)

get_filename_component(MELO_NATIVE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../native" ABSOLUTE)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(melo_analysis SHARED
    ${MELO_NATIVE_DIR}/analyzer/audio_analysis.cpp
    ${MELO_NATIVE_DIR}/analyzer/tempo_analysis.cpp
    ${MELO_NATIVE_DIR}/analyzer/resampler.cpp
    ${MELO_NATIVE_DIR}/analyzer/mel_spectrogram.cpp
    ${MELO_NATIVE_DIR}/analyzer/vocal_spectrogram.cpp
    jni/analysis_jni.cpp
    jni/mel_jni.cpp
    jni/vocal_jni.cpp
)
target_include_directories(melo_analysis PRIVATE ${CMAKE_CURRENT_SOURCE_DIR} ${MELO_NATIVE_DIR})
# No -ffast-math: the analyser's log/mel arithmetic is tuned against exact IEEE behaviour.
target_compile_options(melo_analysis PRIVATE -O3 -fvisibility=hidden)
find_library(log-lib log)
target_link_libraries(melo_analysis ${log-lib})
# 16 KB page-size support (Android 15+ kernels, a Play requirement); a superset of 4 KB alignment.
target_link_options(melo_analysis PRIVATE "-Wl,-z,max-page-size=16384")

# Signalsmith Stretch and signalsmith-linear are MIT and header-only, vendored under native/third_party.
add_library(melo_loopmix SHARED
    ${MELO_NATIVE_DIR}/loopmix/loop_mix_renderer.cpp
    jni/loopmix_jni.cpp
)
target_include_directories(melo_loopmix PRIVATE ${MELO_NATIVE_DIR} ${MELO_NATIVE_DIR}/third_party)
target_compile_options(melo_loopmix PRIVATE -O3 -ffast-math -fvisibility=hidden -Wno-unused-parameter)
target_link_options(melo_loopmix PRIVATE "-Wl,-z,max-page-size=16384")

# Bit-perfect output (see playback/audio/bitperfect). AAudio exclusive streams through Oboe, built
# from a pinned release with its format/rate conversion compiled out: a stream that needed
# converting is one this library rejects. Oboe is Apache-2.0; exclusive_output.cpp is adapted from
# Mornye (LGPL-3.0).
include(FetchContent)
set(OBOE_DISABLE_CONVERSION ON CACHE BOOL "" FORCE)
FetchContent_Declare(oboe
    URL https://github.com/google/oboe/archive/refs/tags/1.11.0.tar.gz
    URL_HASH SHA256=0ccf2110640a2b4489f1c93a404f2978656b434d8c5dc9cb6258f9cc95c79b15)
FetchContent_MakeAvailable(oboe)

add_library(melo_exclusive SHARED bitperfect/exclusive_output.cpp)
target_compile_options(melo_exclusive PRIVATE -O2 -Wall -Wextra -fvisibility=hidden)
target_link_libraries(melo_exclusive PRIVATE oboe ${log-lib})
# Only JNI is public: Oboe is static, and its symbols must not keep otherwise unused code alive or
# be exported from this library.
target_link_options(melo_exclusive PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET melo_exclusive APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")

# Direct USB output: a userspace USB Audio Class driver on libusb, so a DAC can be streamed to
# without Android's mixer on any Android version. libusb (LGPL-2.1) is built from its pinned
# release using the source list and config.h it ships for Android (android/jni/libusb.mk). The
# transport is adapted from Mornye's Rust driver (LGPL-3.0).
FetchContent_Declare(libusb
    URL https://github.com/libusb/libusb/releases/download/v1.0.27/libusb-1.0.27.tar.bz2
    URL_HASH SHA256=ffaa41d741a8a3bee244ac8e54a72ea05bf2879663c098c82fc5757853441575)
FetchContent_MakeAvailable(libusb)
add_library(melo_libusb STATIC
    ${libusb_SOURCE_DIR}/libusb/core.c
    ${libusb_SOURCE_DIR}/libusb/descriptor.c
    ${libusb_SOURCE_DIR}/libusb/hotplug.c
    ${libusb_SOURCE_DIR}/libusb/io.c
    ${libusb_SOURCE_DIR}/libusb/sync.c
    ${libusb_SOURCE_DIR}/libusb/strerror.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_usbfs.c
    ${libusb_SOURCE_DIR}/libusb/os/events_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/threads_posix.c
    ${libusb_SOURCE_DIR}/libusb/os/linux_netlink.c)
target_include_directories(melo_libusb
    PRIVATE ${libusb_SOURCE_DIR}/android ${libusb_SOURCE_DIR}/libusb/os
    PUBLIC ${libusb_SOURCE_DIR}/libusb)
target_compile_options(melo_libusb PRIVATE -O2 -fvisibility=hidden -pthread -w)
set_target_properties(melo_libusb PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(melo_usb SHARED bitperfect/usb_transport.cpp)
target_compile_options(melo_usb PRIVATE -O2 -Wall -Wextra -fvisibility=hidden)
target_link_libraries(melo_usb PRIVATE melo_libusb ${log-lib})
target_link_options(melo_usb PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
    "-Wl,--version-script,${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")
set_property(TARGET melo_usb APPEND PROPERTY LINK_DEPENDS
    "${CMAKE_CURRENT_SOURCE_DIR}/bitperfect/exports.map")

# Host/emulator native tests are opt-in so ordinary app builds do not grow a second test
# executable. The policy header has no libusb dependency.
option(MELO_BUILD_NATIVE_TESTS "Build Melo native regression tests" OFF)
if(MELO_BUILD_NATIVE_TESTS)
    enable_testing()
    add_executable(iso_packet_policy_test tests/iso_packet_policy_test.cpp)
    target_include_directories(iso_packet_policy_test PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
    target_compile_options(iso_packet_policy_test PRIVATE -std=c++17 -Wall -Wextra)
    add_test(NAME iso_packet_policy_test COMMAND iso_packet_policy_test)

    add_executable(usb_stream_test bitperfect/tests/usb_stream_test.cpp)
    target_include_directories(usb_stream_test PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/bitperfect)
    target_compile_options(usb_stream_test PRIVATE -std=c++17 -Wall -Wextra)
    add_test(NAME usb_stream_test COMMAND usb_stream_test)
endif()
