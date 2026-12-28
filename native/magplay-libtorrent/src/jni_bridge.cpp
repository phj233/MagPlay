#include "magplay_libtorrent.h"

#include <jni.h>
#include <string>

namespace {

std::string from_jstring(JNIEnv* env, jstring js) {
    if (!js) return "";
    const char* raw = env->GetStringUTFChars(js, nullptr);
    if (!raw) return "";
    std::string out(raw);
    env->ReleaseStringUTFChars(js, raw);
    return out;
}

jstring to_jstring_and_free(JNIEnv* env, char* ptr) {
    jstring res = env->NewStringUTF(ptr ? ptr : "{}");
    magplay_free_string(ptr);
    return res;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeStart(
    JNIEnv* env, jclass, jstring download_dir, jstring trackers_json, jstring config_json
) {
    const auto dir = from_jstring(env, download_dir);
    const auto trackers = from_jstring(env, trackers_json);
    const auto cfg = from_jstring(env, config_json);
    return to_jstring_and_free(env, magplay_engine_start(dir.c_str(), trackers.c_str(), cfg.c_str()));
}

JNIEXPORT void JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeUpdateLimits(JNIEnv* env, jclass, jstring limits_json) {
    const auto limits = from_jstring(env, limits_json);
    magplay_engine_update_limits(limits.c_str());
}

JNIEXPORT void JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeStop(JNIEnv*, jclass) {
    magplay_engine_stop();
}

JNIEXPORT jint JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativePort(JNIEnv*, jclass) {
    return static_cast<jint>(magplay_engine_port());
}

JNIEXPORT jstring JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeProbeTrackers(JNIEnv* env, jclass, jstring request_json) {
    const auto req = from_jstring(env, request_json);
    return to_jstring_and_free(env, magplay_probe_trackers(req.c_str()));
}

JNIEXPORT jstring JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeReannounce(JNIEnv* env, jclass, jstring request_json) {
    const auto req = from_jstring(env, request_json);
    return to_jstring_and_free(env, magplay_reannounce(req.c_str()));
}

JNIEXPORT void JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeNotifyNetworkChanged(JNIEnv*, jclass) {
    (void)magplay_notify_network_changed();
}

JNIEXPORT jstring JNICALL
Java_top_phj233_magplay_engine_NativeLibtorrent_nativeDiagnoseNetwork(JNIEnv* env, jclass) {
    return to_jstring_and_free(env, magplay_diagnose_network());
}

} // extern "C"
