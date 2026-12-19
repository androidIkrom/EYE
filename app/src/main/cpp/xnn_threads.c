// XNNPACK on the threads asked for (XnnDelegate.kt). LiteRT's Java API makes its own XNNPACK with the default
// options and drops the thread count; this makes one with LiteRT's own exported C functions, found at run time in
// libtensorflowlite_jni.so, so nothing is linked against LiteRT and no LiteRT header is needed.

#include <dlfcn.h>
#include <jni.h>
#include <stdint.h>
#include <string.h>

// TfLiteXNNPackDelegateOptions begins with the thread count (tflite/delegates/xnnpack/xnnpack_delegate.h; 64 bytes
// in LiteRT 1.4.2). Room is kept for later versions: the options are only filled by LiteRT and handed back to it.
typedef union {
    int32_t num_threads;
    uint8_t room[512];
} XnnOptions;

typedef XnnOptions (*OptionsDefaultFn)(void);
typedef void *(*CreateFn)(const XnnOptions *);
typedef void (*DeleteFn)(void *);

static void *litert(void) {
    // Already loaded by TensorFlowLite.init(): this only finds it.
    return dlopen("libtensorflowlite_jni.so", RTLD_NOW);
}

JNIEXPORT jlong JNICALL Java_com_nungil_scan_XnnNative_create(JNIEnv *env, jobject self, jint threads) {
    void *lib = litert();
    if (lib == NULL) return 0;
    OptionsDefaultFn options_default = (OptionsDefaultFn) dlsym(lib, "TfLiteXNNPackDelegateOptionsDefault");
    CreateFn create = (CreateFn) dlsym(lib, "TfLiteXNNPackDelegateCreate");
    if (options_default == NULL || create == NULL) return 0;
    XnnOptions options;
    memset(&options, 0, sizeof(options));
    options = options_default();
    options.num_threads = threads;
    return (jlong) (intptr_t) create(&options);
}

JNIEXPORT void JNICALL Java_com_nungil_scan_XnnNative_delete(JNIEnv *env, jobject self, jlong handle) {
    void *lib = litert();
    if (lib == NULL) return;
    DeleteFn delete_fn = (DeleteFn) dlsym(lib, "TfLiteXNNPackDelegateDelete");
    if (delete_fn != NULL) delete_fn((void *) (intptr_t) handle);
}
