#import <AppKit/AppKit.h>
#import <AudioToolbox/AudioToolbox.h>
#import <AVFoundation/AVFoundation.h>
#import <AvailabilityMacros.h>
#import <CoreMedia/CoreMedia.h>
#import <Foundation/Foundation.h>
#import <dispatch/dispatch.h>
#import <jni.h>
#import <stdatomic.h>
#import <stdint.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacAudioBridge_##name

static const double sampleRate = 16000.0;

static JNIEnv *attachJniEnv(JavaVM *vm, BOOL *didAttach) {
    *didAttach = NO;
    JNIEnv *env = NULL;
    jint status = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_8);
    if (status == JNI_OK) return env;
    if (status == JNI_EDETACHED && (*vm)->AttachCurrentThreadAsDaemon(vm, (void **)&env, NULL) == JNI_OK) {
        *didAttach = YES;
        return env;
    }
    return NULL;
}

static jstring toJavaString(JNIEnv *env, NSString *value) {
    // JNI 的 NewStringUTF 使用修改版 UTF-8。用 UTF-16 保留设备名称中的代理对与空字符。
    NSData *utf16 = [value dataUsingEncoding:NSUTF16LittleEndianStringEncoding];
    if (utf16.length == 0) return (*env)->NewStringUTF(env, "");
    return (*env)->NewString(env, utf16.bytes, (jsize)(utf16.length / sizeof(jchar)));
}

static NSString *fromJavaString(JNIEnv *env, jstring value) {
    if (value == NULL) return nil;
    const jchar *characters = (*env)->GetStringChars(env, value, NULL);
    if (characters == NULL) return nil;
    NSString *result = [[NSString alloc] initWithCharacters:characters length:(NSUInteger)(*env)->GetStringLength(env, value)];
    (*env)->ReleaseStringChars(env, value, characters);
    return result;
}

static void sendJniError(JNIEnv *env, jobject listener, jmethodID onError, NSString *message) {
    jstring text = toJavaString(env, message);
    if (text != NULL) {
        (*env)->CallVoidMethod(env, listener, onError, text);
        (*env)->DeleteLocalRef(env, text);
    }
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
}

static NSArray<AVCaptureDeviceType> *audioDeviceTypes(void) {
#if __MAC_OS_X_VERSION_MAX_ALLOWED >= 140000
    if (@available(macOS 14.0, *)) {
        return @[AVCaptureDeviceTypeMicrophone, AVCaptureDeviceTypeExternal];
    }
    // 以下旧名称只用于 macOS 13 运行时。
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
#endif
    return @[AVCaptureDeviceTypeBuiltInMicrophone, AVCaptureDeviceTypeExternalUnknown];
#if __MAC_OS_X_VERSION_MAX_ALLOWED >= 140000
#pragma clang diagnostic pop
#endif
}

static BOOL isAudioInput(AVCaptureDevice *device) {
    return device.isConnected && [device hasMediaType:AVMediaTypeAudio];
}

static BOOL isPcm16Mono(const AudioStreamBasicDescription *format) {
    const AudioFormatFlags incompatibleFlags =
        kAudioFormatFlagIsFloat | kAudioFormatFlagIsBigEndian | kAudioFormatFlagIsNonInterleaved;
    return format != NULL &&
        format->mFormatID == kAudioFormatLinearPCM &&
        format->mSampleRate == sampleRate &&
        format->mChannelsPerFrame == 1 &&
        format->mBitsPerChannel == 16 &&
        format->mBytesPerFrame == sizeof(jshort) &&
        (format->mFormatFlags & kAudioFormatFlagIsSignedInteger) != 0 &&
        (format->mFormatFlags & incompatibleFlags) == 0;
}

@interface MacAudioCaptureSession : NSObject <AVCaptureAudioDataOutputSampleBufferDelegate> {
    _Atomic BOOL _stopped;
    BOOL _failed;
    AVCaptureSession *_session;
    AVCaptureAudioDataOutput *_output;
    dispatch_queue_t _captureQueue;
    id _runtimeErrorObserver;
    JavaVM *_vm;
    jobject _listener;
    jmethodID _onPcm;
    jmethodID _onError;
}
- (instancetype)initWithVM:(JavaVM *)vm listener:(jobject)listener onPcm:(jmethodID)onPcm onError:(jmethodID)onError;
- (NSString *)startWithDeviceID:(NSString *)deviceID;
- (void)stopWithEnv:(JNIEnv *)env;
- (void)reportCaptureError:(NSString *)message;
@end

@implementation MacAudioCaptureSession

- (instancetype)initWithVM:(JavaVM *)vm listener:(jobject)listener onPcm:(jmethodID)onPcm onError:(jmethodID)onError {
    self = [super init];
    if (self) {
        atomic_init(&_stopped, NO);
        _vm = vm;
        _listener = listener;
        _onPcm = onPcm;
        _onError = onError;
        _captureQueue = dispatch_queue_create("com.promenar.infinity.audio.capture", DISPATCH_QUEUE_SERIAL);
    }
    return self;
}

- (NSString *)startWithDeviceID:(NSString *)deviceID {
    if ([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio] != AVAuthorizationStatusAuthorized) {
        return @"macOS 麦克风尚未授权。";
    }
    AVCaptureDevice *device = deviceID != nil
        ? [AVCaptureDevice deviceWithUniqueID:deviceID]
        : [AVCaptureDevice defaultDeviceWithMediaType:AVMediaTypeAudio];
    if (!isAudioInput(device)) return @"找不到可用的 macOS 麦克风。";

    NSError *inputError = nil;
    AVCaptureDeviceInput *input = [AVCaptureDeviceInput deviceInputWithDevice:device error:&inputError];
    if (input == nil) {
        return [NSString stringWithFormat:@"无法打开 macOS 麦克风：%@", inputError.localizedDescription ?: @"未知错误"];
    }

    _session = [AVCaptureSession new];
    _output = [AVCaptureAudioDataOutput new];
    _output.audioSettings = @{
        AVFormatIDKey: @(kAudioFormatLinearPCM),
        AVSampleRateKey: @(sampleRate),
        AVNumberOfChannelsKey: @1,
        AVLinearPCMBitDepthKey: @16,
        AVLinearPCMIsFloatKey: @(NO),
        AVLinearPCMIsBigEndianKey: @(NO),
        AVLinearPCMIsNonInterleaved: @(NO),
    };
    if (![_session canAddInput:input]) return @"无法将麦克风接入 macOS 录音会话。";
    [_session addInput:input];
    if (![_session canAddOutput:_output]) return @"无法配置 macOS 麦克风的 PCM 输出。";
    [_session addOutput:_output];
    [_output setSampleBufferDelegate:self queue:_captureQueue];

    __weak MacAudioCaptureSession *weakSession = self;
    _runtimeErrorObserver = [NSNotificationCenter.defaultCenter
        addObserverForName:AVCaptureSessionRuntimeErrorNotification
                    object:_session
                     queue:nil
                usingBlock:^(NSNotification *notification) {
        MacAudioCaptureSession *capture = weakSession;
        if (capture == nil) return;
        NSError *error = notification.userInfo[AVCaptureSessionErrorKey];
        NSString *message = [NSString stringWithFormat:@"macOS 麦克风采集出错：%@", error.localizedDescription ?: @"未知错误"];
        dispatch_async(capture->_captureQueue, ^{
            [capture reportCaptureError:message];
        });
    }];

    [_session startRunning];
    return _session.isRunning ? nil : @"无法启动 macOS 麦克风采集会话。";
}

- (void)stopWithEnv:(JNIEnv *)env {
    atomic_store(&_stopped, YES);
    if (_runtimeErrorObserver != nil) {
        [NSNotificationCenter.defaultCenter removeObserver:_runtimeErrorObserver];
        _runtimeErrorObserver = nil;
    }
    [_session stopRunning];
    [_output setSampleBufferDelegate:nil queue:nil];
    // 迟到的通知即使在排空后才入队也会先检查 _stopped。
    dispatch_sync(_captureQueue, ^{});
    (*env)->DeleteGlobalRef(env, _listener);
    _listener = NULL;
}

- (void)reportCaptureError:(NSString *)message {
    if (atomic_load(&_stopped) || _failed) return;
    _failed = YES;

    BOOL didAttach = NO;
    JNIEnv *env = attachJniEnv(_vm, &didAttach);
    if (env != NULL) {
        sendJniError(env, _listener, _onError, message);
        if (didAttach) (*_vm)->DetachCurrentThread(_vm);
    }
}

- (void)sendSamples:(const jshort *)samples count:(jsize)count {
    if (atomic_load(&_stopped)) return;
    BOOL didAttach = NO;
    JNIEnv *env = attachJniEnv(_vm, &didAttach);
    if (env == NULL) return;
    jshortArray array = (*env)->NewShortArray(env, count);
    if (array != NULL) {
        (*env)->SetShortArrayRegion(env, array, 0, count, samples);
        if (!(*env)->ExceptionCheck(env)) (*env)->CallVoidMethod(env, _listener, _onPcm, array);
        (*env)->DeleteLocalRef(env, array);
    }
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionClear(env);
        _failed = YES;
        sendJniError(env, _listener, _onError, @"无法将 macOS 麦克风样本交给录音读取线程。");
    }
    if (didAttach) (*_vm)->DetachCurrentThread(_vm);
}

- (void)captureOutput:(AVCaptureOutput *)output
didOutputSampleBuffer:(CMSampleBufferRef)sampleBuffer
       fromConnection:(AVCaptureConnection *)connection {
    (void)output;
    (void)connection;
    if (atomic_load(&_stopped) || _failed) return;
    @autoreleasepool {
        CMItemCount count = CMSampleBufferGetNumSamples(sampleBuffer);
        if (count == 0) return;
        CMAudioFormatDescriptionRef description = CMSampleBufferGetFormatDescription(sampleBuffer);
        const AudioStreamBasicDescription *format = description != NULL
            ? CMAudioFormatDescriptionGetStreamBasicDescription(description)
            : NULL;
        if (count < 0 || count > INT32_MAX || !isPcm16Mono(format)) {
            [self reportCaptureError:@"麦克风输出格式与 16 kHz 单声道 PCM16 不符。"];
            return;
        }

        // 已确认是单声道交错 PCM，固定长度的 AudioBufferList 只需要一个缓冲区。
        AudioBufferList buffers = {0};
        CMBlockBufferRef block = NULL;
        OSStatus status = CMSampleBufferGetAudioBufferListWithRetainedBlockBuffer(
            sampleBuffer, NULL, &buffers, sizeof(buffers), kCFAllocatorDefault, kCFAllocatorDefault,
            kCMSampleBufferFlag_AudioBufferList_Assure16ByteAlignment, &block
        );
        AudioBuffer data = buffers.mBuffers[0];
        if (status == noErr && block != NULL && buffers.mNumberBuffers == 1 &&
            data.mNumberChannels == 1 && data.mData != NULL && data.mDataByteSize >= (size_t)count * sizeof(jshort)) {
            // arm64 与 AVFoundation 的 PCM 设置均为小端。JNI 复制完成后才释放原始数据。
            [self sendSamples:data.mData count:(jsize)count];
        } else {
            [self reportCaptureError:@"无法读取 macOS 麦克风样本缓冲区。"];
        }
        if (block != NULL) CFRelease(block);
    }
}

@end

JNIEXPORT jint JNICALL JFN(nativeAuthorizationStatus)(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    @autoreleasepool {
        switch ([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio]) {
            case AVAuthorizationStatusNotDetermined: return 0;
            case AVAuthorizationStatusRestricted: return 1;
            case AVAuthorizationStatusDenied: return 2;
            case AVAuthorizationStatusAuthorized: return 3;
        }
        return -1;
    }
}

JNIEXPORT jboolean JNICALL JFN(nativeRequestAuthorization)(JNIEnv *env, jclass cls, jlong timeoutMs) {
    (void)env;
    (void)cls;
    @autoreleasepool {
        AVAuthorizationStatus status = [AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio];
        if (status == AVAuthorizationStatusAuthorized) return JNI_TRUE;
        if (status != AVAuthorizationStatusNotDetermined || NSThread.isMainThread || timeoutMs <= 0) return JNI_FALSE;

        dispatch_semaphore_t completed = dispatch_semaphore_create(0);
        __block BOOL granted = NO;
        const int64_t millisInNanos = (int64_t)NSEC_PER_MSEC;
        int64_t delay = MIN(timeoutMs, INT64_MAX / millisInNanos) * millisInNanos;
        dispatch_time_t deadline = dispatch_time(DISPATCH_TIME_NOW, delay);
        [AVCaptureDevice requestAccessForMediaType:AVMediaTypeAudio completionHandler:^(BOOL allowed) {
            granted = allowed;
            dispatch_semaphore_signal(completed);
        }];
        // 超时后 completion 仍可执行。仅在成功等到信号后访问结果。
        return dispatch_semaphore_wait(completed, deadline) == 0 && granted ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT jboolean JNICALL JFN(nativeOpenMicrophonePrivacySettings)(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    @autoreleasepool {
        NSURL *url = [NSURL URLWithString:@"x-apple.systempreferences:com.apple.preference.security?Privacy_Microphone"];
        return [NSWorkspace.sharedWorkspace openURL:url] ? JNI_TRUE : JNI_FALSE;
    }
}

JNIEXPORT jobjectArray JNICALL JFN(nativeListInputDevices)(JNIEnv *env, jclass cls) {
    (void)cls;
    @autoreleasepool {
        AVCaptureDevice *defaultDevice = [AVCaptureDevice defaultDeviceWithMediaType:AVMediaTypeAudio];
        AVCaptureDeviceDiscoverySession *discovery = [AVCaptureDeviceDiscoverySession
            discoverySessionWithDeviceTypes:audioDeviceTypes()
                                  mediaType:AVMediaTypeAudio
                                   position:AVCaptureDevicePositionUnspecified];
        NSMutableArray<AVCaptureDevice *> *devices = [NSMutableArray array];
        NSMutableSet<NSString *> *deviceIDs = [NSMutableSet set];
        if (isAudioInput(defaultDevice)) {
            [devices addObject:defaultDevice];
            [deviceIDs addObject:defaultDevice.uniqueID];
        }
        for (AVCaptureDevice *device in discovery.devices) {
            if (!isAudioInput(device) || [deviceIDs containsObject:device.uniqueID]) continue;
            [devices addObject:device];
            [deviceIDs addObject:device.uniqueID];
        }

        jclass stringClass = (*env)->FindClass(env, "java/lang/String");
        if (stringClass == NULL) return NULL;
        jobjectArray result = (*env)->NewObjectArray(env, (jsize)(devices.count * 4), stringClass, NULL);
        (*env)->DeleteLocalRef(env, stringClass);
        if (result == NULL) return NULL;
        jsize index = 0;
        for (AVCaptureDevice *device in devices) {
            NSString *isDefault = [device.uniqueID isEqualToString:defaultDevice.uniqueID] ? @"1" : @"0";
            NSArray<NSString *> *fields = @[
                device.uniqueID ?: @"",
                device.localizedName ?: @"",
                device.manufacturer ?: @"",
                isDefault,
            ];
            for (NSString *field in fields) {
                jstring text = toJavaString(env, field);
                if (text == NULL) return NULL;
                (*env)->SetObjectArrayElement(env, result, index++, text);
                (*env)->DeleteLocalRef(env, text);
                if ((*env)->ExceptionCheck(env)) return NULL;
            }
        }
        return result;
    }
}

JNIEXPORT jlong JNICALL JFN(nativeStartCapture)(JNIEnv *env, jclass cls, jstring deviceUniqueId, jobject listener) {
    (void)cls;
    @autoreleasepool {
        JavaVM *vm = NULL;
        if (listener == NULL || (*env)->GetJavaVM(env, &vm) != JNI_OK) return 0;
        NSString *deviceID = fromJavaString(env, deviceUniqueId);
        if ((*env)->ExceptionCheck(env)) return 0;

        jclass listenerClass = (*env)->GetObjectClass(env, listener);
        if (listenerClass == NULL) return 0;
        jmethodID onPcm = (*env)->GetMethodID(env, listenerClass, "onPcm", "([S)V");
        jmethodID onError = onPcm != NULL
            ? (*env)->GetMethodID(env, listenerClass, "onError", "(Ljava/lang/String;)V")
            : NULL;
        (*env)->DeleteLocalRef(env, listenerClass);
        if (onError == NULL) return 0;
        jobject globalListener = (*env)->NewGlobalRef(env, listener);
        if (globalListener == NULL) return 0;

        MacAudioCaptureSession *capture = [[MacAudioCaptureSession alloc]
            initWithVM:vm listener:globalListener onPcm:onPcm onError:onError];
        if (capture == nil) {
            (*env)->DeleteGlobalRef(env, globalListener);
            sendJniError(env, listener, onError, @"无法创建 macOS 麦克风采集会话。");
            return 0;
        }
        NSString *failure = nil;
        @try {
            failure = [capture startWithDeviceID:deviceID];
        } @catch (NSException *exception) {
            failure = [NSString stringWithFormat:@"配置 macOS 麦克风采集失败：%@", exception.reason ?: exception.name];
        }
        if (failure != nil) {
            [capture stopWithEnv:env];
            sendJniError(env, listener, onError, failure);
            return 0;
        }
        return (jlong)(intptr_t)CFBridgingRetain(capture);
    }
}

JNIEXPORT void JNICALL JFN(nativeStopCapture)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    if (handle == 0) return;
    @autoreleasepool {
        MacAudioCaptureSession *capture = (__bridge_transfer MacAudioCaptureSession *)(void *)(intptr_t)handle;
        [capture stopWithEnv:env];
    }
}
