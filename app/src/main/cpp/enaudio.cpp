#include <jni.h>
#include <dlfcn.h>

// AAudio загружается динамически: minSdk 24, а библиотека есть только с Android 8.
extern "C" JNIEXPORT jboolean JNICALL
Java_com_enmanager_app_ui_NativeAudio_isAAudioPresent(JNIEnv *, jobject) {
    void *library = dlopen("libaaudio.so", RTLD_NOW);
    if (library == nullptr) return JNI_FALSE;
    const bool present = dlsym(library, "AAudio_createStreamBuilder") != nullptr;
    dlclose(library);
    return present ? JNI_TRUE : JNI_FALSE;
}
