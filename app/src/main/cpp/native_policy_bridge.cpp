#include <jni.h>

#include <cstddef>
#include <string>
#include <vector>

extern "C" bool edx_allows_main_frame_navigation(
    const char* raw_url,
    const char* const* allowed_hosts,
    std::size_t host_count
);

extern "C" bool edx_blocks_main_frame_navigation(
    const char* raw_url,
    const char* const* blocked_hosts,
    std::size_t host_count
);

extern "C" bool edx_allows_session_origin(
    const char* raw_url,
    const char* pinned_host
);

extern "C" JNIEXPORT jboolean JNICALL
Java_org_exambrodx_security_NativeExamUrlPolicy_nativeAllowsMainFrameNavigation(
    JNIEnv* env,
    jobject /* instance */,
    jstring raw_url,
    jobjectArray allowed_hosts
) {
    if (raw_url == nullptr || allowed_hosts == nullptr) {
        return JNI_FALSE;
    }

    const char* raw_chars = env->GetStringUTFChars(raw_url, nullptr);
    if (raw_chars == nullptr) {
        return JNI_FALSE;
    }

    const jsize count = env->GetArrayLength(allowed_hosts);
    std::vector<std::string> host_values;
    host_values.reserve(static_cast<size_t>(count));

    for (jsize index = 0; index < count; ++index) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(allowed_hosts, index));
        if (item == nullptr) {
            continue;
        }

        const char* item_chars = env->GetStringUTFChars(item, nullptr);
        if (item_chars != nullptr) {
            host_values.emplace_back(item_chars);
            env->ReleaseStringUTFChars(item, item_chars);
        }
        env->DeleteLocalRef(item);
    }

    std::vector<const char*> host_pointers;
    host_pointers.reserve(host_values.size());
    for (const auto& host : host_values) {
        host_pointers.push_back(host.c_str());
    }

    const bool allowed = edx_allows_main_frame_navigation(
        raw_chars,
        host_pointers.data(),
        host_pointers.size()
    );

    env->ReleaseStringUTFChars(raw_url, raw_chars);
    return allowed ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_org_exambrodx_security_NativeExamUrlPolicy_nativeBlocksMainFrameNavigation(
    JNIEnv* env,
    jobject /* instance */,
    jstring raw_url,
    jobjectArray blocked_hosts
) {
    if (raw_url == nullptr || blocked_hosts == nullptr) {
        return JNI_FALSE;
    }

    const char* raw_chars = env->GetStringUTFChars(raw_url, nullptr);
    if (raw_chars == nullptr) {
        return JNI_FALSE;
    }

    const jsize count = env->GetArrayLength(blocked_hosts);
    std::vector<std::string> host_values;
    host_values.reserve(static_cast<size_t>(count));

    for (jsize index = 0; index < count; ++index) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(blocked_hosts, index));
        if (item == nullptr) {
            continue;
        }

        const char* item_chars = env->GetStringUTFChars(item, nullptr);
        if (item_chars != nullptr) {
            host_values.emplace_back(item_chars);
            env->ReleaseStringUTFChars(item, item_chars);
        }
        env->DeleteLocalRef(item);
    }

    std::vector<const char*> host_pointers;
    host_pointers.reserve(host_values.size());
    for (const auto& host : host_values) {
        host_pointers.push_back(host.c_str());
    }

    const bool blocked = edx_blocks_main_frame_navigation(
        raw_chars,
        host_pointers.data(),
        host_pointers.size()
    );

    env->ReleaseStringUTFChars(raw_url, raw_chars);
    return blocked ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_org_exambrodx_security_NativeExamUrlPolicy_nativeAllowsSessionOrigin(
    JNIEnv* env,
    jobject /* instance */,
    jstring raw_url,
    jstring pinned_host
) {
    if (raw_url == nullptr || pinned_host == nullptr) {
        return JNI_FALSE;
    }

    const char* raw_chars = env->GetStringUTFChars(raw_url, nullptr);
    if (raw_chars == nullptr) {
        return JNI_FALSE;
    }

    const char* pinned_chars = env->GetStringUTFChars(pinned_host, nullptr);
    if (pinned_chars == nullptr) {
        env->ReleaseStringUTFChars(raw_url, raw_chars);
        return JNI_FALSE;
    }

    const bool allowed = edx_allows_session_origin(raw_chars, pinned_chars);

    env->ReleaseStringUTFChars(pinned_host, pinned_chars);
    env->ReleaseStringUTFChars(raw_url, raw_chars);
    return allowed ? JNI_TRUE : JNI_FALSE;
}
