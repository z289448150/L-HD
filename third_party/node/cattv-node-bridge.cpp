#include <jni.h>
#include <node.h>
#include <unistd.h>
#include <string>
#include <vector>

extern "C" JNIEXPORT jint JNICALL
Java_com_github_avbox_osc_runtime_node_NodeNativeBridge_start(JNIEnv* env, jclass, jobjectArray arguments, jstring directory) {
    if (!arguments || !directory) return -1;
    const jsize count = env->GetArrayLength(arguments);
    if (count < 2 || count > 64) return -2;
    std::vector<std::string> storage;
    storage.reserve(count);
    for (jsize i = 0; i < count; ++i) {
        auto value = static_cast<jstring>(env->GetObjectArrayElement(arguments, i));
        if (!value || env->GetStringUTFLength(value) > 16384) return -3;
        const char* text = env->GetStringUTFChars(value, nullptr);
        if (!text) return -4;
        storage.emplace_back(text);
        env->ReleaseStringUTFChars(value, text);
        env->DeleteLocalRef(value);
    }
    const char* work = env->GetStringUTFChars(directory, nullptr);
    if (!work) return -5;
    const int result = chdir(work);
    env->ReleaseStringUTFChars(directory, work);
    if (result != 0) return -6;
    std::vector<char*> argv;
    argv.reserve(count + 1);
    for (auto& value : storage) argv.push_back(value.data());
    argv.push_back(nullptr);
    return node::Start(count, argv.data());
}
