cmake_minimum_required(VERSION 3.22.1)

project(fitune_discord LANGUAGES CXX)

if(NOT DEFINED DISCORD_SDK_INCLUDE_DIR OR NOT DEFINED DISCORD_SDK_JNI_DIR)
    message(FATAL_ERROR "Discord Social SDK paths were not configured")
endif()

set(DISCORD_SDK_LIBRARY "${DISCORD_SDK_JNI_DIR}/${ANDROID_ABI}/libdiscord_partner_sdk.so")
if(NOT EXISTS "${DISCORD_SDK_LIBRARY}")
    message(FATAL_ERROR "Discord Social SDK library missing for ABI ${ANDROID_ABI}")
endif()

add_library(discord_partner_sdk SHARED IMPORTED)
set_target_properties(discord_partner_sdk PROPERTIES IMPORTED_LOCATION "${DISCORD_SDK_LIBRARY}")

add_library(fitune_discord SHARED DiscordSocialSdkBridge.cpp)
target_include_directories(fitune_discord PRIVATE "${DISCORD_SDK_INCLUDE_DIR}")
target_compile_features(fitune_discord PRIVATE cxx_std_20)

find_library(android-log log)
target_link_libraries(fitune_discord PRIVATE discord_partner_sdk "${android-log}")
