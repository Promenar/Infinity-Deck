// macOS 原生前置摄像头实时扫码 + Apple Vision 二维码识别桥接（支持 PNG/JPG/WebP/HEIC 与实时视频流）
#import <AVFoundation/AVFoundation.h>
#import <CoreMedia/CoreMedia.h>
#import <CoreVideo/CoreVideo.h>
#import <Foundation/Foundation.h>
#import <Vision/Vision.h>
#import <jni.h>
#import <stdatomic.h>
#import <string.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacQrCameraBridge_##name

static JNIEnv *attachJniEnv(JavaVM *vm, BOOL *didAttach) {
    *didAttach = NO;
    if (!vm) return NULL;
    JNIEnv *env = NULL;
    jint status = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_8);
    if (status == JNI_OK) return env;
    if (status == JNI_EDETACHED) {
        if ((*vm)->AttachCurrentThreadAsDaemon(vm, (void **)&env, NULL) == JNI_OK) {
            *didAttach = YES;
            return env;
        }
    }
    return NULL;
}

static void detachJniEnvIfNeeded(JavaVM *vm, BOOL didAttach) {
    if (didAttach && vm) {
        (*vm)->DetachCurrentThread(vm);
    }
}

static NSString *detectQrFromHandler(VNImageRequestHandler *handler) {
    if (!handler) return nil;
    __block NSString *found = nil;
    VNDetectBarcodesRequest *request = [[VNDetectBarcodesRequest alloc] initWithCompletionHandler:^(VNRequest *req, NSError *err) {
        if (err || !req.results) return;
        for (id obj in req.results) {
            if (![obj isKindOfClass:[VNBarcodeObservation class]]) continue;
            VNBarcodeObservation *obs = (VNBarcodeObservation *)obj;
            NSString *payload = obs.payloadStringValue;
            if (payload.length > 0) {
                if ([payload hasPrefix:@"infinitydeck://sync/"]) {
                    found = payload;
                    return;
                }
                if (!found) found = payload;
            }
        }
    }];
    request.symbologies = @[VNBarcodeSymbologyQR];
    NSError *performError = nil;
    [handler performRequests:@[request] error:&performError];
    return found;
}

@interface MacQrCaptureSession : NSObject <AVCaptureVideoDataOutputSampleBufferDelegate> {
@public
    _Atomic BOOL _stopped;
}
@property(nonatomic, strong) AVCaptureSession *session;
@property(nonatomic, strong) dispatch_queue_t queue;
@property(nonatomic, assign) JavaVM *vm;
@property(nonatomic, assign) jobject listenerRef;
@property(nonatomic, assign) jmethodID onFrameMethod;
@property(nonatomic, assign) jmethodID onQrMethod;
@property(nonatomic, assign) jmethodID onErrorMethod;
@property(nonatomic, assign) uint64_t frameCount;
@property(nonatomic, assign) CFAbsoluteTime lastFrameSentAt;
@end

@implementation MacQrCaptureSession

- (void)captureOutput:(AVCaptureOutput *)output
didOutputSampleBuffer:(CMSampleBufferRef)sampleBuffer
       fromConnection:(AVCaptureConnection *)connection {
    if (atomic_load(&_stopped)) return;
    CVImageBufferRef pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer);
    if (!pixelBuffer) return;

    CFAbsoluteTime now = CFAbsoluteTimeGetCurrent();
    BOOL shouldEmitPreview = (now - self.lastFrameSentAt) >= 0.065; // ~15 FPS 平衡流畅度与低内存
    uint64_t count = ++self.frameCount;
    BOOL shouldScanQr = (count % 3 == 0);
    if (!shouldEmitPreview && !shouldScanQr) return;

    NSString *detectedQr = nil;
    if (shouldScanQr) {
        @autoreleasepool {
            VNImageRequestHandler *handler = [[VNImageRequestHandler alloc] initWithCVPixelBuffer:pixelBuffer options:@{}];
            detectedQr = detectQrFromHandler(handler);
        }
    }

    if (atomic_load(&_stopped)) return;

    BOOL didAttach = NO;
    JNIEnv *env = attachJniEnv(self.vm, &didAttach);
    if (!env) return;

    if (shouldEmitPreview && self.onFrameMethod && self.listenerRef) {
        if (CVPixelBufferLockBaseAddress(pixelBuffer, kCVPixelBufferLock_ReadOnly) == kCVReturnSuccess) {
            size_t width = CVPixelBufferGetWidth(pixelBuffer);
            size_t height = CVPixelBufferGetHeight(pixelBuffer);
            size_t bytesPerRow = CVPixelBufferGetBytesPerRow(pixelBuffer);
            const uint8_t *base = (const uint8_t *)CVPixelBufferGetBaseAddress(pixelBuffer);
            if (base && width > 0 && height > 0 && width <= 1920 && height <= 1080) {
                size_t tightRow = width * 4;
                size_t totalBytes = tightRow * height;
                jbyteArray frameArray = (*env)->NewByteArray(env, (jsize)totalBytes);
                if (frameArray) {
                    if (bytesPerRow == tightRow) {
                        (*env)->SetByteArrayRegion(env, frameArray, 0, (jsize)totalBytes, (const jbyte *)base);
                    } else {
                        for (size_t row = 0; row < height; row++) {
                            (*env)->SetByteArrayRegion(
                                env,
                                frameArray,
                                (jsize)(row * tightRow),
                                (jsize)tightRow,
                                (const jbyte *)(base + row * bytesPerRow)
                            );
                        }
                    }
                    (*env)->CallVoidMethod(env, self.listenerRef, self.onFrameMethod, frameArray, (jint)width, (jint)height);
                    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
                    (*env)->DeleteLocalRef(env, frameArray);
                    self.lastFrameSentAt = now;
                }
            }
            CVPixelBufferUnlockBaseAddress(pixelBuffer, kCVPixelBufferLock_ReadOnly);
        }
    }

    if (detectedQr.length > 0 && self.onQrMethod && self.listenerRef && !atomic_load(&_stopped)) {
        jstring jPayload = (*env)->NewStringUTF(env, detectedQr.UTF8String);
        if (jPayload) {
            (*env)->CallVoidMethod(env, self.listenerRef, self.onQrMethod, jPayload);
            if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
            (*env)->DeleteLocalRef(env, jPayload);
        }
    }

    detachJniEnvIfNeeded(self.vm, didAttach);
}

@end

static AVCaptureDevice *findPreferredCamera(void) {
    AVCaptureDeviceDiscoverySession *frontDiscovery = [AVCaptureDeviceDiscoverySession
        discoverySessionWithDeviceTypes:@[AVCaptureDeviceTypeBuiltInWideAngleCamera]
                              mediaType:AVMediaTypeVideo
                               position:AVCaptureDevicePositionFront];
    if (frontDiscovery.devices.count > 0) {
        return frontDiscovery.devices.firstObject;
    }
    return [AVCaptureDevice defaultDeviceWithMediaType:AVMediaTypeVideo];
}

JNIEXPORT jint JNICALL JFN(authorizationStatus)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        AVAuthorizationStatus st = [AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeVideo];
        switch (st) {
            case AVAuthorizationStatusNotDetermined: return 0;
            case AVAuthorizationStatusRestricted: return 1;
            case AVAuthorizationStatusDenied: return 2;
            case AVAuthorizationStatusAuthorized: return 3;
            default: return 2;
        }
    }
}

JNIEXPORT jboolean JNICALL JFN(hasCamera)(JNIEnv *env, jclass cls) {
    @autoreleasepool {
        return findPreferredCamera() != nil ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT void JNICALL JFN(requestPermission)(JNIEnv *env, jclass cls, jobject callback) {
    if (!callback) return;
    JavaVM *vm = NULL;
    if ((*env)->GetJavaVM(env, &vm) != JNI_OK || !vm) return;
    jobject globalCb = (*env)->NewGlobalRef(env, callback);
    if (!globalCb) return;
    jclass cbCls = (*env)->GetObjectClass(env, callback);
    jmethodID method = (*env)->GetMethodID(env, cbCls, "onPermissionResult", "(Z)V");
    (*env)->DeleteLocalRef(env, cbCls);
    if (!method) {
        (*env)->DeleteGlobalRef(env, globalCb);
        return;
    }
    [AVCaptureDevice requestAccessForMediaType:AVMediaTypeVideo completionHandler:^(BOOL granted) {
        BOOL didAttach = NO;
        JNIEnv *cbEnv = attachJniEnv(vm, &didAttach);
        if (cbEnv) {
            (*cbEnv)->CallVoidMethod(cbEnv, globalCb, method, granted ? JNI_TRUE : JNI_FALSE);
            if ((*cbEnv)->ExceptionCheck(cbEnv)) (*cbEnv)->ExceptionClear(cbEnv);
            (*cbEnv)->DeleteGlobalRef(cbEnv, globalCb);
        }
        detachJniEnvIfNeeded(vm, didAttach);
    }];
}

JNIEXPORT jlong JNICALL JFN(startSession)(JNIEnv *env, jclass cls, jobject listener) {
    @autoreleasepool {
        if (!listener) return 0;
        AVCaptureDevice *device = findPreferredCamera();
        if (!device) return 0;

        NSError *inputError = nil;
        AVCaptureDeviceInput *input = [AVCaptureDeviceInput deviceInputWithDevice:device error:&inputError];
        if (!input || inputError) return 0;

        JavaVM *vm = NULL;
        if ((*env)->GetJavaVM(env, &vm) != JNI_OK || !vm) return 0;
        jobject globalListener = (*env)->NewGlobalRef(env, listener);
        if (!globalListener) return 0;

        jclass listenerCls = (*env)->GetObjectClass(env, listener);
        jmethodID onFrame = (*env)->GetMethodID(env, listenerCls, "onFrame", "([BII)V");
        jmethodID onQr = (*env)->GetMethodID(env, listenerCls, "onQrDetected", "(Ljava/lang/String;)V");
        jmethodID onError = (*env)->GetMethodID(env, listenerCls, "onError", "(Ljava/lang/String;)V");
        (*env)->DeleteLocalRef(env, listenerCls);
        if (!onFrame || !onQr) {
            (*env)->DeleteGlobalRef(env, globalListener);
            return 0;
        }

        MacQrCaptureSession *holder = [MacQrCaptureSession new];
        holder.vm = vm;
        holder.listenerRef = globalListener;
        holder.onFrameMethod = onFrame;
        holder.onQrMethod = onQr;
        holder.onErrorMethod = onError;
        atomic_store(&holder->_stopped, NO);
        holder.queue = dispatch_queue_create("com.promenar.infinity.qr.camera", DISPATCH_QUEUE_SERIAL);

        AVCaptureSession *session = [AVCaptureSession new];
        [session beginConfiguration];
        if ([session canSetSessionPreset:AVCaptureSessionPreset640x480]) {
            session.sessionPreset = AVCaptureSessionPreset640x480;
        }
        if (![session canAddInput:input]) {
            [session commitConfiguration];
            (*env)->DeleteGlobalRef(env, globalListener);
            return 0;
        }
        [session addInput:input];

        AVCaptureVideoDataOutput *output = [AVCaptureVideoDataOutput new];
        output.alwaysDiscardsLateVideoFrames = YES;
        output.videoSettings = @{
            (NSString *)kCVPixelBufferPixelFormatTypeKey: @(kCVPixelFormatType_32BGRA)
        };
        [output setSampleBufferDelegate:holder queue:holder.queue];
        if (![session canAddOutput:output]) {
            [session commitConfiguration];
            (*env)->DeleteGlobalRef(env, globalListener);
            return 0;
        }
        [session addOutput:output];
        [session commitConfiguration];

        holder.session = session;
        dispatch_async(holder.queue, ^{
            if (!atomic_load(&holder->_stopped)) {
                [session startRunning];
            }
        });

        return (jlong)(intptr_t)CFBridgingRetain(holder);
    }
}

JNIEXPORT void JNICALL JFN(stopSession)(JNIEnv *env, jclass cls, jlong handle) {
    if (handle == 0) return;
    @autoreleasepool {
        MacQrCaptureSession *holder = (__bridge_transfer MacQrCaptureSession *)(void *)(intptr_t)handle;
        atomic_store(&holder->_stopped, YES);
        if (holder.session) {
            [holder.session stopRunning];
        }
        if (holder.queue) {
            // 等待串行队列中正在进行的回调彻底退出后再释放 GlobalRef，防止悬空引用。
            dispatch_sync(holder.queue, ^{});
        }
        if (holder.listenerRef) {
            (*env)->DeleteGlobalRef(env, holder.listenerRef);
            holder.listenerRef = NULL;
        }
        holder.session = nil;
    }
}

JNIEXPORT jstring JNICALL JFN(decodeQrFromImageFile)(JNIEnv *env, jclass cls, jstring path) {
    if (!path) return NULL;
    @autoreleasepool {
        const char *utf = (*env)->GetStringUTFChars(env, path, NULL);
        if (!utf) return NULL;
        NSString *nsPath = [NSString stringWithUTF8String:utf];
        (*env)->ReleaseStringUTFChars(env, path, utf);
        if (!nsPath.length) return NULL;

        NSURL *url = [NSURL fileURLWithPath:nsPath];
        VNImageRequestHandler *handler = [[VNImageRequestHandler alloc] initWithURL:url options:@{}];
        NSString *found = detectQrFromHandler(handler);
        return found.length > 0 ? (*env)->NewStringUTF(env, found.UTF8String) : NULL;
    }
}

JNIEXPORT jstring JNICALL JFN(decodeQrFromImageBytes)(JNIEnv *env, jclass cls, jbyteArray encodedBytes) {
    if (!encodedBytes) return NULL;
    @autoreleasepool {
        jsize len = (*env)->GetArrayLength(env, encodedBytes);
        if (len <= 0) return NULL;
        jbyte *raw = (*env)->GetByteArrayElements(env, encodedBytes, NULL);
        if (!raw) return NULL;
        NSData *data = [NSData dataWithBytes:raw length:(NSUInteger)len];
        (*env)->ReleaseByteArrayElements(env, encodedBytes, raw, JNI_ABORT);

        VNImageRequestHandler *handler = [[VNImageRequestHandler alloc] initWithData:data options:@{}];
        NSString *found = detectQrFromHandler(handler);
        return found.length > 0 ? (*env)->NewStringUTF(env, found.UTF8String) : NULL;
    }
}
