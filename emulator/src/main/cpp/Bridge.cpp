#include "Player.h"
#include <jni.h>
#include <cstring>

#define JNI_CALL(type, method) extern "C" JNIEXPORT type JNICALL \
    Java_com_vutheanh_gameemuandroid_emulator_NativeGba_##method

JNI_CALL(jboolean, open)(JNIEnv* env, jobject, jint system, jstring path, jstring save, jint screenPort, jint padPort) {
    if (system < 0 || system > player::N64) return false;
    auto file = env->GetStringUTFChars(path, nullptr);
    if (!file) return false;
    auto base = env->GetStringUTFChars(save, nullptr);
    bool ok = base && player::open(static_cast<player::System>(system), file, base, screenPort, padPort);
    if (base) env->ReleaseStringUTFChars(save, base);
    env->ReleaseStringUTFChars(path, file);
    return ok;
}
JNI_CALL(jint, sampleRate)(JNIEnv*, jobject) { return player::frame.rate; }
JNI_CALL(jdouble, fps)(JNIEnv*, jobject) { return player::frame.fps; }
JNI_CALL(jlong, step)(JNIEnv* env, jobject, jint keys, jint touch, jint gamepad, jobject video, jshortArray audio) {
    if (!player::run(keys, touch, gamepad)) return -1;
    auto& frame = player::frame;
    auto pixels = env->GetDirectBufferAddress(video);
    jlong size = frame.width * frame.height * 2;
    if (!pixels || size > sizeof(frame.pixels) || env->GetDirectBufferCapacity(video) < size ||
        env->GetArrayLength(audio) < frame.samples || frame.samples > player::maxSamples) return -1;
    memcpy(pixels, frame.pixels, size);
    env->SetShortArrayRegion(audio, 0, frame.samples, frame.pcm);
    return (jlong(frame.width) << 32) | (jlong(frame.height) << 16) | frame.samples;
}
JNI_CALL(jboolean, state)(JNIEnv*, jobject, jboolean save, jlong slot) { return player::state(save, slot); }
JNI_CALL(jboolean, cheats)(JNIEnv* env, jobject, jobjectArray lines) {
    if (!lines || env->GetArrayLength(lines) > 64) return false;
    player::Codes codes;
    for (jsize i = 0; i < env->GetArrayLength(lines); ++i) {
        auto line = static_cast<jstring>(env->GetObjectArrayElement(lines, i));
        if (!line || env->GetStringUTFLength(line) > 17) return false;
        auto text = env->GetStringUTFChars(line, nullptr);
        if (!text) return false;
        codes.emplace_back(text);
        env->ReleaseStringUTFChars(line, text);
        env->DeleteLocalRef(line);
    }
    return player::cheats(codes);
}
JNI_CALL(jboolean, flush)(JNIEnv*, jobject) { return player::flush(); }
JNI_CALL(void, close)(JNIEnv*, jobject) { player::close(); }
