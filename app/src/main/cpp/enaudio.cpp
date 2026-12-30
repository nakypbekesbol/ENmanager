#include <jni.h>
#include <dlfcn.h>
#include <cstdint>

// AAudio загружается динамически: minSdk 24, а библиотека есть только с Android 8.
namespace {
struct Builder;
struct Stream;

constexpr int32_t kOk = 0, kExclusive = 0, kShared = 1, kModeNone = 10, kLowLatency = 12;
constexpr int32_t kPausing = 5, kFlushing = 7;

struct Api {
    int32_t (*createBuilder)(Builder **);
    void (*setSharing)(Builder *, int32_t);
    void (*setRate)(Builder *, int32_t);
    void (*setChannels)(Builder *, int32_t);
    void (*setFormat)(Builder *, int32_t);
    void (*setPerformance)(Builder *, int32_t);
    void (*setCapacity)(Builder *, int32_t);
    void (*setUsage)(Builder *, int32_t);          // Android 9
    void (*setContent)(Builder *, int32_t);        // Android 9
    void (*setSpatial)(Builder *, int32_t);        // Android 12L
    int32_t (*open)(Builder *, Stream **);
    int32_t (*deleteBuilder)(Builder *);
    int32_t (*close)(Stream *);
    int32_t (*start)(Stream *);
    int32_t (*pause)(Stream *);
    int32_t (*flush)(Stream *);
    int32_t (*waitChange)(Stream *, int32_t, int32_t *, int64_t);
    int32_t (*write)(Stream *, const void *, int32_t, int64_t);
    int32_t (*getRate)(Stream *);
    int32_t (*getChannels)(Stream *);
    int32_t (*getFormat)(Stream *);
    int32_t (*getSharing)(Stream *);
    int32_t (*getCapacity)(Stream *);
    int32_t (*setBufferSize)(Stream *, int32_t);
    int64_t (*framesRead)(Stream *);
    int64_t (*framesWritten)(Stream *);
    bool ready;
};

template <typename T>
bool bind(void *lib, T &target, const char *name) {
    target = reinterpret_cast<T>(dlsym(lib, name));
    return target != nullptr;
}

const Api &api() {
    static const Api loaded = [] {
        Api a{};
        void *l = dlopen("libaaudio.so", RTLD_NOW);
        if (l == nullptr) return a;
        bool ok = bind(l, a.createBuilder, "AAudio_createStreamBuilder");
        ok &= bind(l, a.setSharing, "AAudioStreamBuilder_setSharingMode");
        ok &= bind(l, a.setRate, "AAudioStreamBuilder_setSampleRate");
        ok &= bind(l, a.setChannels, "AAudioStreamBuilder_setChannelCount");
        ok &= bind(l, a.setFormat, "AAudioStreamBuilder_setFormat");
        ok &= bind(l, a.setPerformance, "AAudioStreamBuilder_setPerformanceMode");
        ok &= bind(l, a.setCapacity, "AAudioStreamBuilder_setBufferCapacityInFrames");
        ok &= bind(l, a.open, "AAudioStreamBuilder_openStream");
        ok &= bind(l, a.deleteBuilder, "AAudioStreamBuilder_delete");
        ok &= bind(l, a.close, "AAudioStream_close");
        ok &= bind(l, a.start, "AAudioStream_requestStart");
        ok &= bind(l, a.pause, "AAudioStream_requestPause");
        ok &= bind(l, a.flush, "AAudioStream_requestFlush");
        ok &= bind(l, a.waitChange, "AAudioStream_waitForStateChange");
        ok &= bind(l, a.write, "AAudioStream_write");
        ok &= bind(l, a.getRate, "AAudioStream_getSampleRate");
        ok &= bind(l, a.getChannels, "AAudioStream_getChannelCount");
        ok &= bind(l, a.getFormat, "AAudioStream_getFormat");
        ok &= bind(l, a.getSharing, "AAudioStream_getSharingMode");
        ok &= bind(l, a.getCapacity, "AAudioStream_getBufferCapacityInFrames");
        ok &= bind(l, a.setBufferSize, "AAudioStream_setBufferSizeInFrames");
        ok &= bind(l, a.framesRead, "AAudioStream_getFramesRead");
        ok &= bind(l, a.framesWritten, "AAudioStream_getFramesWritten");
        bind(l, a.setUsage, "AAudioStreamBuilder_setUsage");
        bind(l, a.setContent, "AAudioStreamBuilder_setContentType");
        bind(l, a.setSpatial, "AAudioStreamBuilder_setSpatializationBehavior");
        a.ready = ok;
        return a;
    }();
    return loaded;
}

struct Output {
    Stream *stream;
    int64_t base;
    bool started;
};

Output *cast(jlong handle) { return reinterpret_cast<Output *>(handle); }

Stream *openStream(int rate, int channels, int format, bool lockDolby, int sharing, int mode) {
    const Api &a = api();
    Builder *b = nullptr;
    if (a.createBuilder(&b) != kOk) return nullptr;
    a.setSharing(b, sharing);
    a.setPerformance(b, mode);
    a.setRate(b, rate);
    a.setChannels(b, channels);
    a.setFormat(b, format);
    a.setCapacity(b, rate / 5);
    if (a.setUsage) a.setUsage(b, 1);
    if (a.setContent) a.setContent(b, 2);
    if (a.setSpatial) a.setSpatial(b, lockDolby ? 2 : 1);
    Stream *s = nullptr;
    if (a.open(b, &s) != kOk) s = nullptr;
    a.deleteBuilder(b);
    return s;
}
}  // namespace

#define JNI(type, name) extern "C" JNIEXPORT type JNICALL Java_com_enmanager_app_ui_NativeAudio_##name

JNI(jlong, open)(JNIEnv *env, jobject, jint rate, jint channels, jint format, jboolean lockDolby, jintArray info) {
    const Api &a = api();
    if (!a.ready) return 0;
    // Сначала пробуем прямой режим; если телефон его не даёт, открываем общий с большим буфером.
    Stream *s = openStream(rate, channels, format, lockDolby, kExclusive, kLowLatency);
    // Прямой режим с буфером меньше 100 мс не переживает паузы декодера и даёт треск.
    if (s != nullptr && (a.getSharing(s) != kExclusive || a.getCapacity(s) < a.getRate(s) / 10)) {
        a.close(s);
        s = nullptr;
    }
    if (s == nullptr) s = openStream(rate, channels, format, lockDolby, kShared, kModeNone);
    if (s == nullptr) return 0;
    a.setBufferSize(s, a.getCapacity(s));
    const jint values[4] = {a.getRate(s), a.getFormat(s), a.getSharing(s), a.getChannels(s)};
    env->SetIntArrayRegion(info, 0, 4, values);
    return reinterpret_cast<jlong>(new Output{s, 0, false});
}

JNI(void, start)(JNIEnv *, jobject, jlong h) {
    Output *o = cast(h);
    if (!o->started) o->started = api().start(o->stream) == kOk;
}

JNI(void, pause)(JNIEnv *, jobject, jlong h) {
    Output *o = cast(h);
    if (!o->started) return;
    api().pause(o->stream);
    int32_t next = kPausing;
    api().waitChange(o->stream, kPausing, &next, 200000000LL);
    o->started = false;
}

JNI(void, flush)(JNIEnv *, jobject, jlong h) {
    Output *o = cast(h);
    api().flush(o->stream);
    int32_t next = kFlushing;
    api().waitChange(o->stream, kFlushing, &next, 200000000LL);
    o->base = api().framesWritten(o->stream);
}

JNI(jlong, played)(JNIEnv *, jobject, jlong h) {
    Output *o = cast(h);
    const int64_t frames = api().framesRead(o->stream) - o->base;
    return frames > 0 ? frames : 0;
}

JNI(jint, writeBytes)(JNIEnv *env, jobject, jlong h, jobject buffer, jint frames) {
    void *data = env->GetDirectBufferAddress(buffer);
    if (data == nullptr) return -1;
    return api().write(cast(h)->stream, data, frames, 100000000LL);
}

JNI(jint, writeFloats)(JNIEnv *env, jobject, jlong h, jfloatArray samples, jint frames) {
    jfloat *data = env->GetFloatArrayElements(samples, nullptr);
    if (data == nullptr) return -1;
    const int32_t written = api().write(cast(h)->stream, data, frames, 100000000LL);
    env->ReleaseFloatArrayElements(samples, data, JNI_ABORT);
    return written;
}

JNI(void, close)(JNIEnv *, jobject, jlong h) {
    Output *o = cast(h);
    // Сначала пауза: закрытие играющего потока обрывает звук со щелчком.
    if (o->started) {
        api().pause(o->stream);
        int32_t next = kPausing;
        api().waitChange(o->stream, kPausing, &next, 200000000LL);
    }
    api().close(o->stream);
    delete o;
}
