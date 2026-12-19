#import <AVFoundation/AVFoundation.h>
#import <AudioToolbox/AudioToolbox.h>
#import <CoreMedia/CoreMedia.h>
#import <Foundation/Foundation.h>
#import <errno.h>
#import <jni.h>
#import <math.h>
#import <stdint.h>
#import <stdio.h>
#import <string.h>
#import <sys/stat.h>
#import <unistd.h>

#define JFN(name) Java_com_promenar_infinity_voice_mediaimport_MacAudioImportBridge_##name

enum {
    targetSampleRateHz = 16000,
    targetChannels = 1,
    wavHeaderBytes = 44,
    copyChunkBytes = 16384
};

static const uint64_t maxWavDataBytes = UINT32_MAX - 36ULL;

static NSString *fromJavaString(JNIEnv *env, jstring value) {
    if (value == NULL) return nil;
    // 直接使用 UTF-16，完整保留中文路径及 Unicode 代理对。
    const jchar *characters = (*env)->GetStringChars(env, value, NULL);
    if (characters == NULL) return nil;
    @try {
        return [[NSString alloc] initWithCharacters:characters
                                             length:(NSUInteger)(*env)->GetStringLength(env, value)];
    } @finally {
        (*env)->ReleaseStringChars(env, value, characters);
    }
}

static void throwEncodedIOException(JNIEnv *env, NSString *code, NSString *message) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass exceptionClass = (*env)->FindClass(env, "java/io/IOException");
    if (exceptionClass == NULL) return;
    jmethodID constructor = (*env)->GetMethodID(env, exceptionClass, "<init>", "(Ljava/lang/String;)V");
    if (constructor != NULL) {
        NSString *payload = [NSString stringWithFormat:@"ERR:%@:%@", code, message ?: @"未知错误"];
        NSData *utf16 = [payload dataUsingEncoding:NSUTF16LittleEndianStringEncoding];
        jstring text = (*env)->NewString(env, (const jchar *)utf16.bytes, (jsize)(utf16.length / sizeof(jchar)));
        if (text != NULL) {
            jthrowable exception = (jthrowable)(*env)->NewObject(env, exceptionClass, constructor, text);
            if (exception != NULL) {
                (*env)->Throw(env, exception);
                (*env)->DeleteLocalRef(env, exception);
            }
            (*env)->DeleteLocalRef(env, text);
        }
    }
    (*env)->DeleteLocalRef(env, exceptionClass);
}

static void throwFileErrno(JNIEnv *env, NSString *operation) {
    int err = errno;
    NSString *detail = [NSString stringWithFormat:@"%@（errno=%d）", operation, err];
    throwEncodedIOException(env, @"IO_ERROR", detail);
}

static NSString *formatNSError(NSString *operation, NSError *error) {
    if (error == nil) return operation;
    return [NSString stringWithFormat:@"%@：%@（code=%ld）",
            operation,
            error.localizedDescription ?: error.domain,
            (long)error.code];
}

static BOOL validateSourceFile(JNIEnv *env, NSString *path, off_t *outSize) {
    if (path.length == 0 || path.fileSystemRepresentation == NULL) {
        throwEncodedIOException(env, @"IO_ERROR", @"外部媒体文件路径无效");
        return NO;
    }
    struct stat st;
    if (stat(path.fileSystemRepresentation, &st) != 0) {
        throwFileErrno(env, @"外部媒体文件不存在或不可访问");
        return NO;
    }
    if (!S_ISREG(st.st_mode)) {
        throwEncodedIOException(env, @"IO_ERROR", @"外部媒体路径不是常规文件");
        return NO;
    }
    if (access(path.fileSystemRepresentation, R_OK) != 0) {
        throwFileErrno(env, @"外部媒体文件缺少读取权限");
        return NO;
    }
    if (st.st_size <= 0) {
        throwEncodedIOException(env, @"CORRUPT_MEDIA", @"外部媒体文件为空");
        return NO;
    }
    if (outSize != NULL) *outSize = st.st_size;
    return YES;
}

static BOOL validateTargetPath(JNIEnv *env, NSString *path) {
    if (path.length == 0 || path.fileSystemRepresentation == NULL) {
        throwEncodedIOException(env, @"IO_ERROR", @"目标暂存 WAV 文件路径无效");
        return NO;
    }
    return YES;
}

static void putLe16(uint8_t *destination, uint16_t value) {
    destination[0] = (uint8_t)value;
    destination[1] = (uint8_t)(value >> 8);
}

static void putLe32(uint8_t *destination, uint32_t value) {
    putLe16(destination, (uint16_t)value);
    putLe16(destination + 2, (uint16_t)(value >> 16));
}

static BOOL write16kMonoWavHeader(JNIEnv *env, FILE *wav, uint64_t dataBytes) {
    uint8_t header[wavHeaderBytes] = {0};
    UInt32 bytesPerFrame = targetChannels * sizeof(int16_t);
    memcpy(header, "RIFF", 4);
    putLe32(header + 4, (uint32_t)(dataBytes + 36ULL));
    memcpy(header + 8, "WAVEfmt ", 8);
    putLe32(header + 16, 16);
    putLe16(header + 20, 1);
    putLe16(header + 22, (uint16_t)targetChannels);
    putLe32(header + 24, (uint32_t)targetSampleRateHz);
    putLe32(header + 28, (uint32_t)(targetSampleRateHz * bytesPerFrame));
    putLe16(header + 32, (uint16_t)bytesPerFrame);
    putLe16(header + 34, 16);
    memcpy(header + 36, "data", 4);
    putLe32(header + 40, (uint32_t)dataBytes);
    if (fseeko(wav, 0, SEEK_SET) != 0 || fwrite(header, 1, sizeof(header), wav) != sizeof(header)) {
        throwFileErrno(env, @"无法写入 16kHz Mono PCM16 WAV 文件头");
        return NO;
    }
    return YES;
}

static BOOL extractAudioTrackMetadata(
    JNIEnv *env,
    AVURLAsset *asset,
    AVAssetTrack **outAudioTrack,
    jlong *outDurationMs,
    jlong *outSampleRateHz,
    jlong *outChannels,
    BOOL *outHasVideo
) {
    if (!asset.readable) {
        throwEncodedIOException(env, @"CORRUPT_MEDIA", @"无法读取或解析媒体容器格式");
        return NO;
    }

    NSArray<AVAssetTrack *> *videoTracks = [asset tracksWithMediaType:AVMediaTypeVideo];
    NSArray<AVAssetTrack *> *audioTracks = [asset tracksWithMediaType:AVMediaTypeAudio];
    BOOL hasVideo = videoTracks.count > 0;
    if (outHasVideo != NULL) *outHasVideo = hasVideo;

    if (audioTracks.count == 0) {
        if (hasVideo || asset.tracks.count > 0) {
            throwEncodedIOException(env, @"NO_AUDIO_TRACK", @"媒体文件不包含音频轨道");
        } else {
            throwEncodedIOException(env, @"CORRUPT_MEDIA", @"无法从媒体文件中识别有效音视频轨道");
        }
        return NO;
    }

    AVAssetTrack *audioTrack = audioTracks.firstObject;
    Float64 sampleRate = 0.0;
    UInt32 channels = 0;

    for (id descObject in audioTrack.formatDescriptions) {
        CMAudioFormatDescriptionRef fmtDesc = (__bridge CMAudioFormatDescriptionRef)descObject;
        if (fmtDesc != NULL && CMFormatDescriptionGetMediaType(fmtDesc) == kCMMediaType_Audio) {
            const AudioStreamBasicDescription *asbd = CMAudioFormatDescriptionGetStreamBasicDescription(fmtDesc);
            if (asbd != NULL) {
                if (isfinite(asbd->mSampleRate) && asbd->mSampleRate > 0.0) {
                    sampleRate = asbd->mSampleRate;
                }
                if (asbd->mChannelsPerFrame > 0) {
                    channels = asbd->mChannelsPerFrame;
                }
                if (channels == 0) {
                    size_t layoutSize = 0;
                    const AudioChannelLayout *layout = CMAudioFormatDescriptionGetChannelLayout(fmtDesc, &layoutSize);
                    if (layout != NULL) {
                        channels = AudioChannelLayoutTag_GetNumberOfChannels(layout->mChannelLayoutTag);
                        if (channels == 0 && layout->mChannelLayoutTag == kAudioChannelLayoutTag_UseChannelDescriptions) {
                            channels = layout->mNumberChannelDescriptions;
                        }
                    }
                }
                if (sampleRate > 0.0 && channels > 0) break;
            }
        }
    }

    if (sampleRate <= 0.0 || channels == 0) {
        throwEncodedIOException(env, @"CORRUPT_MEDIA", @"音频轨道缺少有效的采样率或声道数信息");
        return NO;
    }

    CMTime trackDuration = audioTrack.timeRange.duration;
    CMTime assetDuration = asset.duration;
    Float64 durationSeconds = 0.0;
    if (CMTIME_IS_NUMERIC(trackDuration) && CMTimeGetSeconds(trackDuration) > 0.0) {
        durationSeconds = CMTimeGetSeconds(trackDuration);
    } else if (CMTIME_IS_NUMERIC(assetDuration) && CMTimeGetSeconds(assetDuration) > 0.0) {
        durationSeconds = CMTimeGetSeconds(assetDuration);
    }

    jlong durationMs = (isfinite(durationSeconds) && durationSeconds > 0.0)
        ? (jlong)llround(durationSeconds * 1000.0)
        : 0;

    if (outAudioTrack != NULL) *outAudioTrack = audioTrack;
    if (outDurationMs != NULL) *outDurationMs = durationMs;
    if (outSampleRateHz != NULL) *outSampleRateHz = (jlong)llround(sampleRate);
    if (outChannels != NULL) *outChannels = (jlong)channels;
    return YES;
}

JNIEXPORT jlongArray JNICALL JFN(nativeProbe)(JNIEnv *env, jclass cls, jstring sourcePath) {
    (void)cls;
    @autoreleasepool {
        @try {
            NSString *source = fromJavaString(env, sourcePath);
            if (!validateSourceFile(env, source, NULL)) return NULL;

            NSURL *url = [NSURL fileURLWithPath:source isDirectory:NO];
            NSDictionary *options = @{ AVURLAssetPreferPreciseDurationAndTimingKey : @YES };
            AVURLAsset *asset = [AVURLAsset URLAssetWithURL:url options:options];
            if (asset == nil) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", @"无法打开媒体资源");
                return NULL;
            }

            jlong durationMs = 0;
            jlong sampleRateHz = 0;
            jlong channels = 0;
            BOOL hasVideo = NO;
            if (!extractAudioTrackMetadata(env, asset, NULL, &durationMs, &sampleRateHz, &channels, &hasVideo)) {
                return NULL;
            }

            jlong values[4] = {
                durationMs,
                sampleRateHz,
                channels,
                hasVideo ? 1LL : 0LL
            };
            jlongArray result = (*env)->NewLongArray(env, 4);
            if (result != NULL) {
                (*env)->SetLongArrayRegion(env, result, 0, 4, values);
            }
            return result;
        } @catch (NSException *exception) {
            throwEncodedIOException(
                env,
                @"CORRUPT_MEDIA",
                [NSString stringWithFormat:@"探测媒体元数据时发生异常：%@", exception.reason ?: exception.name]
            );
            return NULL;
        }
    }
}

JNIEXPORT jlong JNICALL JFN(nativeDecodeTo16kMonoWav)(
    JNIEnv *env,
    jclass cls,
    jstring sourcePath,
    jstring stagingWavPath,
    jobject callback
) {
    (void)cls;
    @autoreleasepool {
        FILE *wav = NULL;
        AVAssetReader *reader = nil;
        jclass callbackClass = NULL;
        @try {
            NSString *source = fromJavaString(env, sourcePath);
            if (!validateSourceFile(env, source, NULL)) return 0;
            NSString *target = fromJavaString(env, stagingWavPath);
            if (!validateTargetPath(env, target)) return 0;

            jmethodID progressMethod = NULL;
            if (callback != NULL) {
                callbackClass = (*env)->GetObjectClass(env, callback);
                if (callbackClass == NULL) return 0;
                progressMethod = (*env)->GetMethodID(env, callbackClass, "onProgress", "(JJ)Z");
                if (progressMethod == NULL) return 0;
            }

            NSURL *url = [NSURL fileURLWithPath:source isDirectory:NO];
            NSDictionary *assetOptions = @{ AVURLAssetPreferPreciseDurationAndTimingKey : @YES };
            AVURLAsset *asset = [AVURLAsset URLAssetWithURL:url options:assetOptions];
            if (asset == nil) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", @"无法打开媒体资源");
                return 0;
            }

            AVAssetTrack *audioTrack = nil;
            jlong totalMs = 0;
            if (!extractAudioTrackMetadata(env, asset, &audioTrack, &totalMs, NULL, NULL, NULL)) {
                return 0;
            }

            NSError *readerError = nil;
            reader = [[AVAssetReader alloc] initWithAsset:asset error:&readerError];
            if (reader == nil) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", formatNSError(@"无法初始化 AVAssetReader", readerError));
                return 0;
            }

            NSDictionary<NSString *, id> *outputSettings = @{
                AVFormatIDKey : @(kAudioFormatLinearPCM),
                AVSampleRateKey : @(16000.0),
                AVNumberOfChannelsKey : @(1),
                AVLinearPCMBitDepthKey : @(16),
                AVLinearPCMIsFloatKey : @NO,
                AVLinearPCMIsBigEndianKey : @NO,
                AVLinearPCMIsNonInterleaved : @NO,
            };

            AVAssetReaderTrackOutput *trackOutput =
                [[AVAssetReaderTrackOutput alloc] initWithTrack:audioTrack outputSettings:outputSettings];
            trackOutput.alwaysCopiesSampleData = NO;

            if (![reader canAddOutput:trackOutput]) {
                throwEncodedIOException(env, @"UNSUPPORTED_FORMAT", @"系统音频管线不支持将该音轨解码为 16kHz 单声道 PCM16");
                return 0;
            }
            [reader addOutput:trackOutput];

            if (![reader startReading]) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", formatNSError(@"无法启动音频流读取", reader.error));
                return 0;
            }

            wav = fopen(target.fileSystemRepresentation, "wb");
            if (wav == NULL) {
                [reader cancelReading];
                throwFileErrno(env, @"无法创建暂存 WAV 文件");
                return 0;
            }
            if (!write16kMonoWavHeader(env, wav, 0)) {
                [reader cancelReading];
                return 0;
            }

            if (callback != NULL && progressMethod != NULL) {
                jboolean cancelAtStart = (*env)->CallBooleanMethod(env, callback, progressMethod, (jlong)0, totalMs);
                if ((*env)->ExceptionCheck(env)) {
                    [reader cancelReading];
                    return 0;
                }
                if (cancelAtStart) {
                    [reader cancelReading];
                    throwEncodedIOException(env, @"CANCELLED", @"音频导入已取消");
                    return 0;
                }
            }

            jlong decodedFrames = 0;
            uint8_t chunk[copyChunkBytes];

            while (reader.status == AVAssetReaderStatusReading) {
                @autoreleasepool {
                    CMSampleBufferRef sampleBuffer = [trackOutput copyNextSampleBuffer];
                    if (sampleBuffer == NULL) {
                        break;
                    }
                    @try {
                        CMItemCount sampleCount = CMSampleBufferGetNumSamples(sampleBuffer);
                        CMBlockBufferRef blockBuffer = CMSampleBufferGetDataBuffer(sampleBuffer);
                        if (sampleCount > 0 && blockBuffer != NULL) {
                            size_t byteLength = CMBlockBufferGetDataLength(blockBuffer);
                            if (byteLength % sizeof(int16_t) != 0) {
                                [reader cancelReading];
                                throwEncodedIOException(env, @"CORRUPT_MEDIA", @"AVAssetReader 输出了不完整的 PCM16 帧");
                                return 0;
                            }
                            uint64_t addedFrames = byteLength / sizeof(int16_t);
                            if ((uint64_t)decodedFrames + addedFrames > maxWavDataBytes / sizeof(int16_t)) {
                                [reader cancelReading];
                                throwEncodedIOException(env, @"CORRUPT_MEDIA", @"解码后的 PCM 数据超出标准 WAV 容量上限");
                                return 0;
                            }

                            size_t offset = 0;
                            while (offset < byteLength) {
                                size_t toCopy = byteLength - offset;
                                if (toCopy > sizeof(chunk)) toCopy = sizeof(chunk);
                                OSStatus copyStatus = CMBlockBufferCopyDataBytes(blockBuffer, offset, toCopy, chunk);
                                if (copyStatus != kCMBlockBufferNoErr) {
                                    [reader cancelReading];
                                    throwEncodedIOException(
                                        env,
                                        @"CORRUPT_MEDIA",
                                        [NSString stringWithFormat:@"读取解码音频块失败（OSStatus=%d）", (int)copyStatus]
                                    );
                                    return 0;
                                }
                                if (fwrite(chunk, 1, toCopy, wav) != toCopy) {
                                    [reader cancelReading];
                                    throwFileErrno(env, @"写入暂存 WAV 音频帧失败");
                                    return 0;
                                }
                                offset += toCopy;
                            }
                            decodedFrames += (jlong)addedFrames;
                        }

                        if (callback != NULL && progressMethod != NULL) {
                            jlong decodedMs = decodedFrames * 1000LL / (jlong)targetSampleRateHz;
                            jboolean shouldCancel = (*env)->CallBooleanMethod(
                                env,
                                callback,
                                progressMethod,
                                decodedMs,
                                totalMs
                            );
                            if ((*env)->ExceptionCheck(env)) {
                                [reader cancelReading];
                                return 0;
                            }
                            if (shouldCancel) {
                                [reader cancelReading];
                                throwEncodedIOException(env, @"CANCELLED", @"音频导入已取消");
                                return 0;
                            }
                        }
                    } @finally {
                        CFRelease(sampleBuffer);
                    }
                }
            }

            if (reader.status == AVAssetReaderStatusCancelled) {
                throwEncodedIOException(env, @"CANCELLED", @"音频导入已取消");
                return 0;
            }
            if (reader.status != AVAssetReaderStatusCompleted) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", formatNSError(@"音频解码未正常完成", reader.error));
                return 0;
            }
            if (decodedFrames <= 0) {
                throwEncodedIOException(env, @"CORRUPT_MEDIA", @"音频轨道未能解码出任何有效 PCM16 帧");
                return 0;
            }

            uint64_t dataBytes = (uint64_t)decodedFrames * (uint64_t)(targetChannels * sizeof(int16_t));
            if (!write16kMonoWavHeader(env, wav, dataBytes)) {
                return 0;
            }
            if (fflush(wav) != 0 || fsync(fileno(wav)) != 0) {
                throwFileErrno(env, @"无法刷盘同步暂存 WAV 文件");
                return 0;
            }
            return decodedFrames;
        } @catch (NSException *exception) {
            if (reader != nil && reader.status == AVAssetReaderStatusReading) {
                [reader cancelReading];
            }
            throwEncodedIOException(
                env,
                @"CORRUPT_MEDIA",
                [NSString stringWithFormat:@"解码媒体音频时发生异常：%@", exception.reason ?: exception.name]
            );
            return 0;
        } @finally {
            if (callbackClass != NULL) {
                (*env)->DeleteLocalRef(env, callbackClass);
            }
            if (wav != NULL && fclose(wav) != 0) {
                throwFileErrno(env, @"关闭暂存 WAV 文件失败");
            }
        }
    }
}
