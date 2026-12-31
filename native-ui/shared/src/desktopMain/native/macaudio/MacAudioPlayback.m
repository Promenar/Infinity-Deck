#import <AVFoundation/AVFoundation.h>
#import <Foundation/Foundation.h>
#import <dispatch/dispatch.h>
#import <jni.h>
#import <math.h>
#import <stdint.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacAudioPlaybackBridge_##name

static const AVAudioFrameCount chunkFrames = 16384;
static const NSUInteger bufferCount = 3;

static NSString *fromJavaString(JNIEnv *env, jstring value) {
    if (value == NULL) return nil;
    const jchar *characters = (*env)->GetStringChars(env, value, NULL);
    if (characters == NULL) return nil;
    @try {
        return [[NSString alloc] initWithCharacters:characters length:(NSUInteger)(*env)->GetStringLength(env, value)];
    } @finally {
        (*env)->ReleaseStringChars(env, value, characters);
    }
}

static void throwIOException(JNIEnv *env, NSString *message) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass exceptionClass = (*env)->FindClass(env, "java/io/IOException");
    if (exceptionClass == NULL) return;
    jmethodID constructor = (*env)->GetMethodID(env, exceptionClass, "<init>", "(Ljava/lang/String;)V");
    if (constructor != NULL) {
        // 使用 UTF-16 构造异常消息，保留路径和系统错误中的全部 Unicode 字符。
        NSData *utf16 = [message dataUsingEncoding:NSUTF16LittleEndianStringEncoding];
        jstring text = (*env)->NewString(env, utf16.bytes, (jsize)(utf16.length / sizeof(jchar)));
        if (text != NULL) {
            jthrowable exception = (*env)->NewObject(env, exceptionClass, constructor, text);
            if (exception != NULL) {
                (*env)->Throw(env, exception);
                (*env)->DeleteLocalRef(env, exception);
            }
            (*env)->DeleteLocalRef(env, text);
        }
    }
    (*env)->DeleteLocalRef(env, exceptionClass);
}

static NSString *errorMessage(NSString *context, NSError *error) {
    return [NSString stringWithFormat:@"%@：%@", context, error.localizedDescription ?: @"未知错误"];
}

static NSString *exceptionMessage(NSException *exception) {
    return [NSString stringWithFormat:@"macOS 音频播放出错：%@", exception.reason ?: exception.name];
}

@interface MacAudioPlaybackSession : NSObject {
    dispatch_queue_t _queue;
    AVAudioFile *_audioFile;
    AVAudioEngine *_engine;
    AVAudioPlayerNode *_playerNode;
    AVAudioUnitTimePitch *_timePitch;
    NSArray<AVAudioPCMBuffer *> *_buffers;
    double _sampleRate;
    AVAudioFramePosition _totalFrames;
    AVAudioFramePosition _pausedFrame;
    AVAudioFramePosition _anchorFrame;
    NSUInteger _scheduledBuffers;
    uint64_t _generation;
    BOOL _playing;
    BOOL _closed;
    NSString *_streamFailure;
}
- (instancetype)initWithPath:(NSString *)path failure:(NSString **)failure;
- (NSString *)perform:(NSString *(^)(MacAudioPlaybackSession *session))action;
- (NSString *)play;
- (void)pause;
- (NSString *)seekTo:(jlong)positionMs;
- (void)stop;
- (NSString *)setRate:(float)rate;
- (jlong)currentPositionMs;
- (jlong)durationMs;
- (BOOL)isPlaying;
- (NSString *)takeStreamFailure;
- (void)completeBufferAtIndex:(NSUInteger)index generation:(uint64_t)generation;
- (NSString *)close;
@end

@implementation MacAudioPlaybackSession

- (instancetype)initWithPath:(NSString *)path failure:(NSString **)failure {
    self = [super init];
    if (self == nil) return nil;

    NSError *error = nil;
    _audioFile = [[AVAudioFile alloc] initForReading:[NSURL fileURLWithPath:path] error:&error];
    if (_audioFile == nil) {
        *failure = errorMessage(@"无法打开 macOS 音频文件", error);
        return nil;
    }
    AVAudioFormat *format = _audioFile.processingFormat;
    _sampleRate = format.sampleRate;
    _totalFrames = _audioFile.length;
    if (!isfinite(_sampleRate) || _sampleRate <= 0 || _totalFrames < 0) {
        *failure = @"macOS 音频文件的采样率或帧数无效。";
        return nil;
    }

    _queue = dispatch_queue_create("com.promenar.infinity.audio.playback", DISPATCH_QUEUE_SERIAL);
    _engine = [AVAudioEngine new];
    _playerNode = [AVAudioPlayerNode new];
    _timePitch = [AVAudioUnitTimePitch new];
    _timePitch.rate = 1.0f;
    _timePitch.pitch = 0.0f;
    [_engine attachNode:_playerNode];
    [_engine attachNode:_timePitch];
    [_engine connect:_playerNode to:_timePitch format:format];
    [_engine connect:_timePitch to:_engine.mainMixerNode format:format];

    // 仅准备固定容量的缓冲区；首次播放时才读取数据并启动硬件输出。
    NSMutableArray<AVAudioPCMBuffer *> *buffers = [NSMutableArray arrayWithCapacity:bufferCount];
    for (NSUInteger index = 0; index < bufferCount; index++) {
        AVAudioPCMBuffer *buffer = [[AVAudioPCMBuffer alloc] initWithPCMFormat:format frameCapacity:chunkFrames];
        if (buffer == nil) {
            *failure = @"无法分配 macOS 音频播放缓冲区。";
            return nil;
        }
        [buffers addObject:buffer];
    }
    _buffers = [buffers copy];
    return self;
}

- (AVAudioFramePosition)currentFrame {
    if (!_playing) return _pausedFrame;
    AVAudioTime *renderTime = _playerNode.lastRenderTime;
    AVAudioTime *playerTime = renderTime != nil ? [_playerNode playerTimeForNodeTime:renderTime] : nil;
    if (playerTime == nil || !playerTime.isSampleTimeValid) return _anchorFrame;
    AVAudioFramePosition offset = MAX(-_anchorFrame, MIN(playerTime.sampleTime, _totalFrames - _anchorFrame));
    return _anchorFrame + offset;
}

- (jlong)millisecondsForFrame:(AVAudioFramePosition)frame {
    long double milliseconds = (long double)frame * 1000.0L / _sampleRate;
    return milliseconds >= INT64_MAX ? INT64_MAX : (jlong)milliseconds;
}

- (AVAudioFramePosition)frameForMilliseconds:(jlong)milliseconds {
    if (milliseconds <= 0) return 0;
    // 毫秒时长保留整数精度，定位到返回的总时长时直接到达最后一帧之后。
    if (milliseconds >= [self millisecondsForFrame:_totalFrames]) return _totalFrames;
    long double frame = (long double)milliseconds * _sampleRate / 1000.0L;
    return frame >= _totalFrames ? _totalFrames : (AVAudioFramePosition)frame;
}

- (void)resetAtFrame:(AVAudioFramePosition)frame {
    // 停止节点可能触发旧缓冲区的完成回调，先使该代次失效。
    ++_generation;
    _playing = NO;
    _scheduledBuffers = 0;
    _pausedFrame = frame;
    _anchorFrame = frame;
    [_playerNode stop];
    if (_audioFile.framePosition != frame) _audioFile.framePosition = frame;
}

- (void)haltAfterFailure {
    AVAudioFramePosition frame = _pausedFrame;
    @try {
        frame = [self currentFrame];
    } @catch (NSException *exception) {
        (void)exception;
    }
    @try {
        [self resetAtFrame:frame];
    } @catch (NSException *exception) {
        (void)exception;
    }
    @try {
        [_engine stop];
    } @catch (NSException *exception) {
        (void)exception;
    }
}

- (NSString *)perform:(NSString *(^)(MacAudioPlaybackSession *session))action {
    __block NSString *failure = nil;
    dispatch_sync(_queue, ^{
        @autoreleasepool {
            @try {
                failure = _closed ? @"macOS 音频播放会话已关闭。" : action(self);
            } @catch (NSException *exception) {
                failure = exceptionMessage(exception);
                [self haltAfterFailure];
            }
        }
    });
    return failure;
}

- (NSString *)scheduleBufferAtIndex:(NSUInteger)index {
    AVAudioFramePosition remaining = _totalFrames - _audioFile.framePosition;
    if (remaining <= 0) return nil;

    AVAudioPCMBuffer *buffer = _buffers[index];
    AVAudioFrameCount frames = (AVAudioFrameCount)MIN(remaining, (AVAudioFramePosition)chunkFrames);
    NSError *error = nil;
    if (![_audioFile readIntoBuffer:buffer frameCount:frames error:&error]) {
        return errorMessage(@"读取 macOS 音频分块失败", error);
    }
    if (buffer.frameLength == 0) return @"macOS 音频文件提前结束，无法继续读取分块。";

    uint64_t generation = _generation;
    dispatch_queue_t queue = _queue;
    __weak MacAudioPlaybackSession *weakSession = self;
    [_playerNode scheduleBuffer:buffer
          completionCallbackType:AVAudioPlayerNodeCompletionDataPlayedBack
                completionHandler:^(AVAudioPlayerNodeCompletionCallbackType callbackType) {
        (void)callbackType;
        // 完成回调可能在停止节点时同步触发，始终异步回派，避免阻塞音频线程。
        dispatch_async(queue, ^{
            @autoreleasepool {
                [weakSession completeBufferAtIndex:index generation:generation];
            }
        });
    }];
    ++_scheduledBuffers;
    return nil;
}

- (void)completeBufferAtIndex:(NSUInteger)index generation:(uint64_t)generation {
    if (_closed || !_playing || generation != _generation) return;
    @try {
        --_scheduledBuffers;
        // 只复用已经播放完成的槽位，使待播放的缓冲区始终不超过三个。
        NSString *failure = [self scheduleBufferAtIndex:index];
        if (failure != nil) {
            _streamFailure = failure;
            [self haltAfterFailure];
        } else if (_scheduledBuffers == 0) {
            [self resetAtFrame:_totalFrames];
            [_engine stop];
        }
    } @catch (NSException *exception) {
        _streamFailure = exceptionMessage(exception);
        [self haltAfterFailure];
    }
}

- (NSString *)play {
    if (_playing || _totalFrames == 0) return nil;
    _streamFailure = nil;
    if (_pausedFrame >= _totalFrames) _pausedFrame = 0;
    _anchorFrame = _pausedFrame;
    if (_audioFile.framePosition != _pausedFrame) _audioFile.framePosition = _pausedFrame;

    NSError *error = nil;
    if (!_engine.isRunning && ![_engine startAndReturnError:&error]) {
        [self haltAfterFailure];
        return errorMessage(@"无法启动 macOS 音频输出", error);
    }
    for (NSUInteger index = 0; index < bufferCount; index++) {
        NSString *failure = [self scheduleBufferAtIndex:index];
        if (failure != nil) {
            [self haltAfterFailure];
            return failure;
        }
    }
    if (_scheduledBuffers == 0) {
        [self resetAtFrame:_totalFrames];
        [_engine stop];
        return nil;
    }
    _playing = YES;
    [_playerNode play];
    return nil;
}

- (void)pause {
    [self resetAtFrame:[self currentFrame]];
    _streamFailure = nil;
}

- (NSString *)seekTo:(jlong)positionMs {
    BOOL resume = _playing;
    AVAudioFramePosition frame = [self frameForMilliseconds:positionMs];
    [self resetAtFrame:frame];
    _streamFailure = nil;
    if (resume && frame < _totalFrames) return [self play];
    if (resume) [_engine stop];
    return nil;
}

- (void)stop {
    [self resetAtFrame:0];
    [_engine stop];
    _streamFailure = nil;
}

- (NSString *)setRate:(float)rate {
    if (isnan(rate)) return @"macOS 音频播放倍速无效。";
    _timePitch.rate = fmaxf(0.75f, fminf(2.0f, rate));
    return nil;
}

- (jlong)currentPositionMs {
    return [self millisecondsForFrame:[self currentFrame]];
}

- (jlong)durationMs {
    return [self millisecondsForFrame:_totalFrames];
}

- (BOOL)isPlaying {
    return _playing;
}

- (NSString *)takeStreamFailure {
    // 补流发生在原生队列，下一次 JNI 状态查询负责传递异步错误。
    NSString *failure = _streamFailure;
    _streamFailure = nil;
    return failure;
}

- (NSString *)close {
    __block NSString *failure = nil;
    dispatch_sync(_queue, ^{
        @autoreleasepool {
            _closed = YES;
            ++_generation;
            _playing = NO;
            _scheduledBuffers = 0;
            @try {
                [_playerNode stop];
                [_engine stop];
                [_engine disconnectNodeOutput:_playerNode];
                [_engine disconnectNodeOutput:_timePitch];
                [_engine detachNode:_playerNode];
                [_engine detachNode:_timePitch];
            } @catch (NSException *exception) {
                failure = exceptionMessage(exception);
            } @finally {
                _engine = nil;
                _playerNode = nil;
                _timePitch = nil;
                _audioFile = nil;
                _buffers = nil;
                _streamFailure = nil;
            }
        }
    });
    return failure;
}

@end

// 在查找和释放句柄时持有会话的强引用，避免 JNI 调用与 close 并发时访问已释放对象。
static NSMutableSet<NSNumber *> *liveHandles;

static jlong retainSession(MacAudioPlaybackSession *session) {
    @synchronized (MacAudioPlaybackSession.class) {
        if (liveHandles == nil) liveHandles = [NSMutableSet new];
        jlong handle = (jlong)(intptr_t)CFBridgingRetain(session);
        [liveHandles addObject:@(handle)];
        return handle;
    }
}

static MacAudioPlaybackSession *sessionForHandle(jlong handle) {
    MacAudioPlaybackSession *session = nil;
    @synchronized (MacAudioPlaybackSession.class) {
        if ([liveHandles containsObject:@(handle)]) {
            session = (__bridge MacAudioPlaybackSession *)(void *)(intptr_t)handle;
        }
    }
    return session;
}

static MacAudioPlaybackSession *releaseSession(jlong handle) {
    @synchronized (MacAudioPlaybackSession.class) {
        if (![liveHandles containsObject:@(handle)]) return nil;
        [liveHandles removeObject:@(handle)];
        return CFBridgingRelease((void *)(intptr_t)handle);
    }
}

static void withSession(JNIEnv *env, jlong handle, NSString *(^action)(MacAudioPlaybackSession *session)) {
    @autoreleasepool {
        MacAudioPlaybackSession *session = sessionForHandle(handle);
        NSString *failure = session != nil ? [session perform:action] : @"无效或已关闭的 macOS 音频播放句柄。";
        if (failure != nil) throwIOException(env, failure);
    }
}

JNIEXPORT jlong JNICALL JFN(nativeOpen)(JNIEnv *env, jclass cls, jstring path) {
    (void)cls;
    @autoreleasepool {
        @try {
            NSString *filePath = fromJavaString(env, path);
            if ((*env)->ExceptionCheck(env)) return 0;
            if (filePath.length == 0) {
                throwIOException(env, @"macOS 音频文件路径为空。");
                return 0;
            }
            NSString *failure = nil;
            MacAudioPlaybackSession *session = [[MacAudioPlaybackSession alloc] initWithPath:filePath failure:&failure];
            if (session == nil) {
                throwIOException(env, failure ?: @"无法创建 macOS 音频播放会话。");
                return 0;
            }
            return retainSession(session);
        } @catch (NSException *exception) {
            throwIOException(env, exceptionMessage(exception));
            return 0;
        }
    }
}

JNIEXPORT void JNICALL JFN(nativePlay)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        return [session play];
    });
}

JNIEXPORT void JNICALL JFN(nativePause)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        [session pause];
        return nil;
    });
}

JNIEXPORT void JNICALL JFN(nativeSeekTo)(JNIEnv *env, jclass cls, jlong handle, jlong positionMs) {
    (void)cls;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        return [session seekTo:positionMs];
    });
}

JNIEXPORT void JNICALL JFN(nativeStop)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        [session stop];
        return nil;
    });
}

JNIEXPORT void JNICALL JFN(nativeSetRate)(JNIEnv *env, jclass cls, jlong handle, jfloat rate) {
    (void)cls;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        return [session setRate:rate];
    });
}

JNIEXPORT jlong JNICALL JFN(nativeCurrentPositionMs)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    __block jlong result = 0;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        result = [session currentPositionMs];
        return [session takeStreamFailure];
    });
    return result;
}

JNIEXPORT jlong JNICALL JFN(nativeDurationMs)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    __block jlong result = 0;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        result = [session durationMs];
        return [session takeStreamFailure];
    });
    return result;
}

JNIEXPORT jboolean JNICALL JFN(nativeIsPlaying)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    __block BOOL result = NO;
    withSession(env, handle, ^NSString *(MacAudioPlaybackSession *session) {
        result = [session isPlaying];
        return [session takeStreamFailure];
    });
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL JFN(nativeClose)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    @autoreleasepool {
        MacAudioPlaybackSession *session = releaseSession(handle);
        if (session == nil) return;
        NSString *failure = [session close];
        if (failure != nil) throwIOException(env, failure);
    }
}

#import <AppKit/AppKit.h>

// 仅为已经解析到本机文件的视频取小图。限制采样次数与输出尺寸，不向磁盘写入媒体。
JNIEXPORT jobjectArray JNICALL JFN(nativeFilmFrames)(JNIEnv *env, jclass type, jstring path) {
    @autoreleasepool {
        NSString *name = fromJavaString(env, path);
        if (!name.length) return NULL;
        AVURLAsset *asset = [AVURLAsset URLAssetWithURL:[NSURL fileURLWithPath:name] options:nil];
        double duration = CMTimeGetSeconds(asset.duration);
        if (!isfinite(duration) || duration < 1 || duration > 86400) return NULL;
        int count = (int)fmin(8, fmax(4, duration / 1.5));
        AVAssetImageGenerator *generator = [[AVAssetImageGenerator alloc] initWithAsset:asset];
        generator.appliesPreferredTrackTransform = YES;
        generator.maximumSize = CGSizeMake(320, 180);
        CMTime tolerance = CMTimeMakeWithSeconds(fmin(.35, duration / (count * 3)), 600);
        generator.requestedTimeToleranceBefore = tolerance;
        generator.requestedTimeToleranceAfter = tolerance;
        jclass bytes = (*env)->FindClass(env, "[B");
        if (!bytes) return NULL;
        jobjectArray result = (*env)->NewObjectArray(env, count, bytes, NULL);
        if (!result) return NULL;
        for (int i = 0; i < count; i++) {
            @autoreleasepool {
                CMTime time = CMTimeMakeWithSeconds(duration * (i + .5) / count, 600);
                CGImageRef image = [generator copyCGImageAtTime:time actualTime:NULL error:NULL];
                if (!image) return NULL;
                NSBitmapImageRep *rep = [[NSBitmapImageRep alloc] initWithCGImage:image];
                CGImageRelease(image);
                NSData *data = [rep representationUsingType:NSBitmapImageFileTypeJPEG
                                                 properties:@{ NSImageCompressionFactor: @.90 }];
                if (!data.length || data.length > 1048576) return NULL;
                jbyteArray item = (*env)->NewByteArray(env, (jsize)data.length);
                if (!item) return NULL;
                (*env)->SetByteArrayRegion(env, item, 0, (jsize)data.length, (const jbyte *)data.bytes);
                if ((*env)->ExceptionCheck(env)) return NULL;
                (*env)->SetObjectArrayElement(env, result, i, item);
                (*env)->DeleteLocalRef(env, item);
                if ((*env)->ExceptionCheck(env)) return NULL;
            }
        }
        return result;
    }
}
