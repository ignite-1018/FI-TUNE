#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#include <android/log.h>
#include <jni.h>

#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <thread>

namespace {

constexpr char LogTag[] = "FITuneDiscord";

std::mutex clientMutex;
std::shared_ptr<discordpp::Client> client;
std::atomic<bool> callbacksRunning{false};
std::thread callbacksThread;

std::string toString(
    JNIEnv* environment,
    jstring value
) {
    if (value == nullptr) return {};
    const char* chars = environment->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    environment->ReleaseStringUTFChars(value, chars);
    return result;
}

std::optional<std::string> optionalText(std::string value) {
    if (value.empty()) return std::nullopt;
    return value;
}

void runCallbacks() {
    while (callbacksRunning.load()) {
        {
            std::lock_guard<std::mutex> lock(clientMutex);
            if (client != nullptr) {
                discordpp::RunCallbacks();
            }
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_moe_rukamori_archivetune_discord_DiscordSocialSdkBridge_nativeInitialize(
    JNIEnv*,
    jobject,
    jlong applicationId
) {
    if (applicationId <= 0) {
        __android_log_print(ANDROID_LOG_ERROR, LogTag, "Discord Application ID is invalid");
        return JNI_FALSE;
    }

    std::lock_guard<std::mutex> lock(clientMutex);
    if (client != nullptr) return JNI_TRUE;

    try {
        client = std::make_shared<discordpp::Client>();
        client->SetApplicationId(static_cast<uint64_t>(applicationId));
        callbacksRunning.store(true);
        callbacksThread = std::thread(runCallbacks);
        callbacksThread.detach();
        return JNI_TRUE;
    } catch (const std::exception& error) {
        client.reset();
        callbacksRunning.store(false);
        __android_log_print(ANDROID_LOG_ERROR, LogTag, "Discord SDK initialization failed: %s", error.what());
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_moe_rukamori_archivetune_discord_DiscordSocialSdkBridge_nativeUpdatePresence(
    JNIEnv* environment,
    jobject,
    jstring name,
    jint activityType,
    jstring details,
    jstring state,
    jlong startTimeMs,
    jlong endTimeMs,
    jstring largeImage,
    jstring largeText,
    jstring largeUrl,
    jstring smallImage,
    jstring smallText,
    jstring smallUrl,
    jstring button1Label,
    jstring button1Url,
    jstring button2Label,
    jstring button2Url
) {
    std::lock_guard<std::mutex> lock(clientMutex);
    if (client == nullptr) return JNI_FALSE;

    discordpp::Activity activity;
    activity.SetName(optionalText(toString(environment, name)).value_or("FI TUNE"));
    activity.SetType(static_cast<discordpp::ActivityTypes>(activityType));

    activity.SetDetails(optionalText(toString(environment, details)));
    activity.SetState(optionalText(toString(environment, state)));

    if (startTimeMs > 0 || endTimeMs > 0) {
        discordpp::ActivityTimestamps timestamps;
        if (startTimeMs > 0) timestamps.SetStart(static_cast<uint64_t>(startTimeMs));
        if (endTimeMs > 0) timestamps.SetEnd(static_cast<uint64_t>(endTimeMs));
        activity.SetTimestamps(timestamps);
    }

    discordpp::ActivityAssets assets;
    assets.SetLargeImage(optionalText(toString(environment, largeImage)));
    assets.SetLargeText(optionalText(toString(environment, largeText)));
    assets.SetLargeUrl(optionalText(toString(environment, largeUrl)));
    assets.SetSmallImage(optionalText(toString(environment, smallImage)));
    assets.SetSmallText(optionalText(toString(environment, smallText)));
    assets.SetSmallUrl(optionalText(toString(environment, smallUrl)));
    activity.SetAssets(assets);

    const auto addButton = [&](jstring labelValue, jstring urlValue) {
        const auto label = optionalText(toString(environment, labelValue));
        const auto url = optionalText(toString(environment, urlValue));
        if (label && url) {
            discordpp::ActivityButton button;
            button.SetLabel(*label);
            button.SetUrl(*url);
            activity.AddButton(button);
        }
    };
    addButton(button1Label, button1Url);
    addButton(button2Label, button2Url);

    client->UpdateRichPresence(std::move(activity), [](discordpp::ClientResult result) {
        if (!result.Successful()) {
            const std::string error = result.Error();
            __android_log_print(ANDROID_LOG_ERROR, LogTag, "Rich Presence update failed: %s", error.c_str());
        }
    });
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_moe_rukamori_archivetune_discord_DiscordSocialSdkBridge_nativeClearPresence(
    JNIEnv*,
    jobject
) {
    std::lock_guard<std::mutex> lock(clientMutex);
    if (client == nullptr) return JNI_FALSE;
    client->ClearRichPresence();
    return JNI_TRUE;
}
