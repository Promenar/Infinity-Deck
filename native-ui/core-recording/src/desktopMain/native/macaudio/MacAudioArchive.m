#import <AudioToolbox/AudioToolbox.h>
#import <Foundation/Foundation.h>
#import <errno.h>
#import <jni.h>
#import <math.h>
#import <stddef.h>
#import <stdint.h>
#import <stdio.h>
#import <stdlib.h>
#import <string.h>
#import <unistd.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacAudioArchiveBridge_##name

enum { archiveChunkFrames = 4096, archiveMaxChannels = 2, wavHeaderBytes = 44 };
static const uint64_t maxWavDataBytes = UINT32_MAX - 36ULL;

static NSString *fromJavaString(JNIEnv *env, jstring value) {
    if (value == NULL) return nil;
    // 直接使用 UTF-16，保留中文路径和 Unicode 代理对。
    const jchar *characters = (*env)->GetStringChars(env, value, NULL);
    if (characters == NULL) return nil;
    NSString *result = [[NSString alloc] initWithCharacters:characters
                                                     length:(NSUInteger)(*env)->GetStringLength(env, value)];
    (*env)->ReleaseStringChars(env, value, characters);
    return result;
}

static void throwIOException(JNIEnv *env, NSString *operation, OSStatus status) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass exceptionClass = (*env)->FindClass(env, "java/io/IOException");
    if (exceptionClass == NULL) return;
    // 错误说明由固定中文文本及数字组成，可以直接交给修改版 UTF-8 接口。
    NSString *message = [NSString stringWithFormat:@"%@（OSStatus=%d）", operation, (int)status];
    (*env)->ThrowNew(env, exceptionClass, message.UTF8String);
    (*env)->DeleteLocalRef(env, exceptionClass);
}

static BOOL checkStatus(JNIEnv *env, OSStatus status, NSString *operation) {
    if (status == noErr) return YES;
    throwIOException(env, operation, status);
    return NO;
}

static BOOL fileError(JNIEnv *env, NSString *operation) {
    int error = errno;
    throwIOException(env, [NSString stringWithFormat:@"%@（errno=%d）", operation, error], kAudioFileUnspecifiedError);
    return NO;
}

static BOOL validatePath(JNIEnv *env, NSString *path) {
    if (path.length > 0 && path.fileSystemRepresentation != NULL) return YES;
    throwIOException(env, @"录音归档文件路径无效", kAudio_ParamError);
    return NO;
}

static BOOL validPcmFormat(Float64 sampleRate, UInt32 channels) {
    return isfinite(sampleRate) && sampleRate > 0 && sampleRate <= INT32_MAX &&
        floor(sampleRate) == sampleRate && channels >= 1 && channels <= archiveMaxChannels &&
        sampleRate * channels * sizeof(int16_t) <= UINT32_MAX;
}

static AudioStreamBasicDescription pcm16Format(Float64 sampleRate, UInt32 channels) {
    UInt32 bytesPerFrame = channels * sizeof(int16_t);
    return (AudioStreamBasicDescription){
        .mSampleRate = sampleRate,
        .mFormatID = kAudioFormatLinearPCM,
        .mFormatFlags = kAudioFormatFlagIsSignedInteger | kAudioFormatFlagIsPacked,
        .mBytesPerPacket = bytesPerFrame,
        .mFramesPerPacket = 1,
        .mBytesPerFrame = bytesPerFrame,
        .mChannelsPerFrame = channels,
        .mBitsPerChannel = 16,
    };
}

static BOOL setClientFormat(JNIEnv *env, ExtAudioFileRef file, Float64 sampleRate, UInt32 channels) {
    AudioStreamBasicDescription format = pcm16Format(sampleRate, channels);
    return checkStatus(env, ExtAudioFileSetProperty(file, kExtAudioFileProperty_ClientDataFormat, sizeof(format), &format),
                       @"无法设置交错小端 PCM16 客户端格式");
}

static OSStatus setEncoderBitrate(AudioConverterRef converter, UInt32 bitrate) {
    OSStatus rejected = AudioConverterSetProperty(converter, kAudioConverterEncodeBitRate, sizeof(bitrate), &bitrate);
    if (rejected == noErr) return noErr;

    UInt32 size = 0;
    OSStatus status = AudioConverterGetPropertyInfo(converter, kAudioConverterApplicableEncodeBitRates, &size, NULL);
    if (status != noErr) return status;
    if (size == 0 || size % sizeof(AudioValueRange) != 0) return rejected;

    // 支持码率表的大小由编码器决定，与录音时长无关。
    AudioValueRange *ranges = malloc(size);
    if (ranges == NULL) return kAudio_MemFullError;
    UInt32 capacity = size;
    status = AudioConverterGetProperty(converter, kAudioConverterApplicableEncodeBitRates, &size, ranges);
    UInt32 closest = 0;
    double closestDistance = INFINITY;
    if (status == noErr && size <= capacity && size % sizeof(AudioValueRange) == 0) {
        for (UInt32 i = 0; i < size / sizeof(AudioValueRange); i++) {
            if (!isfinite(ranges[i].mMinimum) || !isfinite(ranges[i].mMaximum)) continue;
            double minimum = ceil(fmax(1.0, ranges[i].mMinimum));
            double maximum = floor(fmin(UINT32_MAX, ranges[i].mMaximum));
            if (minimum > maximum) continue;
            double candidate = fmin(fmax(bitrate, minimum), maximum);
            double distance = fabs(candidate - bitrate);
            if (distance < closestDistance) {
                closest = (UInt32)candidate;
                closestDistance = distance;
            }
        }
    }
    free(ranges);
    if (status != noErr) return status;
    if (closest == 0) return rejected;
    return AudioConverterSetProperty(converter, kAudioConverterEncodeBitRate, sizeof(closest), &closest);
}

static BOOL openM4a(JNIEnv *env, NSString *path, ExtAudioFileRef *file, AudioStreamBasicDescription *format) {
    NSURL *url = [NSURL fileURLWithPath:path];
    if (!checkStatus(env, ExtAudioFileOpenURL((__bridge CFURLRef)url, file), @"无法打开 M4A 归档")) return NO;
    UInt32 size = sizeof(*format);
    if (!checkStatus(env, ExtAudioFileGetProperty(*file, kExtAudioFileProperty_FileDataFormat, &size, format),
                     @"无法读取 M4A 音频格式")) return NO;
    if (size != sizeof(*format) || format->mFormatID != kAudioFormatMPEG4AAC ||
        !validPcmFormat(format->mSampleRate, format->mChannelsPerFrame)) {
        throwIOException(env, @"M4A 归档必须包含有效采样率的单声道或立体声 AAC 音频", kAudioFileUnsupportedDataFormatError);
        return NO;
    }
    return YES;
}

static void closeAudioFile(JNIEnv *env, ExtAudioFileRef file, NSString *operation) {
    if (file != NULL) checkStatus(env, ExtAudioFileDispose(file), operation);
}

static void closeStream(JNIEnv *env, FILE *stream, NSString *operation) {
    if (stream != NULL && fclose(stream) != 0) fileError(env, operation);
}

static void putLe16(uint8_t *destination, uint16_t value) {
    destination[0] = (uint8_t)value;
    destination[1] = (uint8_t)(value >> 8);
}

static void putLe32(uint8_t *destination, uint32_t value) {
    putLe16(destination, (uint16_t)value);
    putLe16(destination + 2, (uint16_t)(value >> 16));
}

static BOOL writeWavHeader(JNIEnv *env, FILE *wav, UInt32 sampleRate, UInt32 channels, uint64_t dataBytes) {
    uint8_t header[wavHeaderBytes] = {0};
    UInt32 bytesPerFrame = channels * sizeof(int16_t);
    memcpy(header, "RIFF", 4);
    putLe32(header + 4, (uint32_t)(dataBytes + 36));
    memcpy(header + 8, "WAVEfmt ", 8);
    putLe32(header + 16, 16);
    putLe16(header + 20, 1);
    putLe16(header + 22, (uint16_t)channels);
    putLe32(header + 24, sampleRate);
    putLe32(header + 28, sampleRate * bytesPerFrame);
    putLe16(header + 32, (uint16_t)bytesPerFrame);
    putLe16(header + 34, 16);
    memcpy(header + 36, "data", 4);
    putLe32(header + 40, (uint32_t)dataBytes);
    if (fseeko(wav, 0, SEEK_SET) != 0 || fwrite(header, 1, sizeof(header), wav) != sizeof(header)) {
        return fileError(env, @"无法写入 WAV 文件头");
    }
    return YES;
}

static BOOL readPcmFrames(JNIEnv *env, ExtAudioFileRef file, UInt32 channels, FILE *wav, jlong *totalFrames) {
    int16_t samples[archiveChunkFrames * archiveMaxChannels];
    UInt32 bytesPerFrame = channels * sizeof(int16_t);
    *totalFrames = 0;
    for (;;) {
        UInt32 frames = archiveChunkFrames;
        // 每次读取前恢复完整缓冲容量，直到解码器明确返回零帧。
        AudioBufferList buffers = {
            .mNumberBuffers = 1,
            .mBuffers = {{ channels, archiveChunkFrames * bytesPerFrame, samples }},
        };
        if (!checkStatus(env, ExtAudioFileRead(file, &frames, &buffers), @"无法解码 M4A 音频帧")) return NO;
        if (frames == 0) return YES;
        if (frames > archiveChunkFrames || buffers.mBuffers[0].mDataByteSize < frames * bytesPerFrame ||
            *totalFrames > INT64_MAX - frames) {
            throwIOException(env, @"M4A 解码返回无效的 PCM16 帧数", kAudioFileInvalidFileError);
            return NO;
        }
        if (wav != NULL) {
            if ((uint64_t)(*totalFrames + frames) > maxWavDataBytes / bytesPerFrame) {
                throwIOException(env, @"解码后的 PCM 数据超出 WAV 容量", kAudioFileInvalidFileError);
                return NO;
            }
            size_t bytes = frames * bytesPerFrame;
            if (fwrite(samples, 1, bytes, wav) != bytes) return fileError(env, @"无法写入 WAV 音频帧");
        }
        *totalFrames += frames;
    }
}

JNIEXPORT jlong JNICALL JFN(nativeEncodeWavToM4a)(JNIEnv *env, jclass cls, jstring wavPath, jstring m4aPath,
                                                  jint sampleRate, jint channels, jint bitrate) {
    (void)cls;
    @autoreleasepool {
        NSString *source = fromJavaString(env, wavPath);
        if (!validatePath(env, source)) return 0;
        NSString *target = fromJavaString(env, m4aPath);
        if (!validatePath(env, target)) return 0;
        if (!validPcmFormat(sampleRate, channels) || bitrate <= 0) {
            throwIOException(env, @"AAC 编码的采样率、声道数或码率无效", kAudio_ParamError);
            return 0;
        }

        FILE *wav = NULL;
        ExtAudioFileRef outFile = NULL;
        @try {
            wav = fopen(source.fileSystemRepresentation, "rb");
            if (wav == NULL || fseeko(wav, wavHeaderBytes, SEEK_SET) != 0) {
                fileError(env, @"无法打开 WAV 或定位 PCM16 数据");
                return 0;
            }
            AudioStreamBasicDescription outputAsbd = {
                .mSampleRate = sampleRate,
                .mFormatID = kAudioFormatMPEG4AAC,
                .mChannelsPerFrame = (UInt32)channels,
            };
            UInt32 formatSize = sizeof(outputAsbd);
            if (!checkStatus(env, AudioFormatGetProperty(kAudioFormatProperty_FormatInfo, 0, NULL, &formatSize, &outputAsbd),
                             @"无法初始化 AAC 编码格式")) return 0;
            NSURL *url = [NSURL fileURLWithPath:target];
            if (!checkStatus(env, ExtAudioFileCreateWithURL((__bridge CFURLRef)url, kAudioFileM4AType, &outputAsbd,
                                                           NULL, kAudioFileFlags_EraseFile, &outFile),
                             @"无法创建 M4A 归档")) return 0;
            // 取消默认 24 KiB 头部预留空白块，保持短录音 M4A 归档紧凑且仍为快速起播优化布局。
            AudioFileID underlyingAudioFile = NULL;
            UInt32 audioFileSize = sizeof(underlyingAudioFile);
            if (ExtAudioFileGetProperty(outFile, kExtAudioFileProperty_AudioFile, &audioFileSize, &underlyingAudioFile) == noErr &&
                underlyingAudioFile != NULL) {
                Float64 reserveDuration = 0.0;
                AudioFileSetProperty(underlyingAudioFile, kAudioFilePropertyReserveDuration,
                                     sizeof(reserveDuration), &reserveDuration);
            }
            if (!setClientFormat(env, outFile, sampleRate, channels)) return 0;

            AudioConverterRef converter = NULL;
            UInt32 converterSize = sizeof(converter);
            if (!checkStatus(env, ExtAudioFileGetProperty(outFile, kExtAudioFileProperty_AudioConverter,
                                                          &converterSize, &converter), @"无法获取 AAC 编码器")) return 0;
            if (converterSize != sizeof(converter) || converter == NULL) {
                throwIOException(env, @"AAC 编码器不可用", kAudioFileUnsupportedDataFormatError);
                return 0;
            }
            if (!checkStatus(env, setEncoderBitrate(converter, (UInt32)bitrate), @"无法设置 AAC 编码码率")) return 0;
            // 修改底层编码器属性后同步文件数据格式。编码器由 ExtAudioFile 持有。
            CFPropertyListRef config = NULL;
            if (!checkStatus(env, ExtAudioFileSetProperty(outFile, kExtAudioFileProperty_ConverterConfig,
                                                          sizeof(config), &config), @"无法同步 AAC 编码器配置")) return 0;

            int16_t samples[archiveChunkFrames * archiveMaxChannels];
            UInt32 bytesPerFrame = (UInt32)channels * sizeof(int16_t);
            jlong encodedFrames = 0;
            for (;;) {
                size_t bytes = fread(samples, 1, archiveChunkFrames * bytesPerFrame, wav);
                if (ferror(wav)) {
                    fileError(env, @"无法读取 WAV 音频帧");
                    return 0;
                }
                if (bytes == 0) break;
                if (bytes % bytesPerFrame != 0) {
                    throwIOException(env, @"WAV 包含不完整的 PCM16 帧", kAudioFileInvalidFileError);
                    return 0;
                }
                UInt32 frames = (UInt32)(bytes / bytesPerFrame);
                if ((uint64_t)encodedFrames + frames > maxWavDataBytes / bytesPerFrame) {
                    throwIOException(env, @"源 PCM 数据超出 WAV 容量", kAudioFileInvalidFileError);
                    return 0;
                }
                AudioBufferList buffers = {
                    .mNumberBuffers = 1,
                    .mBuffers = {{ (UInt32)channels, (UInt32)bytes, samples }},
                };
                if (!checkStatus(env, ExtAudioFileWrite(outFile, frames, &buffers), @"无法写入 AAC 音频帧")) return 0;
                encodedFrames += frames;
            }
            if (encodedFrames == 0) {
                throwIOException(env, @"空录音无法编码为 M4A", kAudioFileInvalidFileError);
                return 0;
            }
            return encodedFrames;
        } @finally {
            // 关闭输出时完成 AAC 编码与 M4A 封装，关闭失败同样向调用方抛出异常。
            closeAudioFile(env, outFile, @"无法完成 M4A 归档封装");
            closeStream(env, wav, @"无法关闭源 WAV 文件");
        }
    }
}

JNIEXPORT jlongArray JNICALL JFN(nativeProbeM4a)(JNIEnv *env, jclass cls, jstring m4aPath) {
    (void)cls;
    @autoreleasepool {
        NSString *source = fromJavaString(env, m4aPath);
        if (!validatePath(env, source)) return NULL;

        ExtAudioFileRef file = NULL;
        AudioStreamBasicDescription format = {0};
        jlong decodedFrames = 0;
        @try {
            if (!openM4a(env, source, &file, &format)) return NULL;
            if (!setClientFormat(env, file, format.mSampleRate, format.mChannelsPerFrame)) return NULL;
            if (!readPcmFrames(env, file, format.mChannelsPerFrame, NULL, &decodedFrames)) return NULL;
        } @finally {
            closeAudioFile(env, file, @"无法关闭 M4A 探测文件");
        }
        if ((*env)->ExceptionCheck(env)) return NULL;
        jlong values[] = { (jlong)format.mSampleRate, (jlong)format.mChannelsPerFrame, decodedFrames };
        jlongArray result = (*env)->NewLongArray(env, 3);
        if (result != NULL) (*env)->SetLongArrayRegion(env, result, 0, 3, values);
        return result;
    }
}

JNIEXPORT jlong JNICALL JFN(nativeDecodeM4aToWav)(JNIEnv *env, jclass cls, jstring m4aPath, jstring wavPath,
                                                  jint targetSampleRate, jint targetChannels) {
    (void)cls;
    @autoreleasepool {
        NSString *source = fromJavaString(env, m4aPath);
        if (!validatePath(env, source)) return 0;
        NSString *target = fromJavaString(env, wavPath);
        if (!validatePath(env, target)) return 0;
        if (!validPcmFormat(targetSampleRate, targetChannels)) {
            throwIOException(env, @"目标 WAV 的采样率或声道数无效", kAudio_ParamError);
            return 0;
        }

        ExtAudioFileRef file = NULL;
        FILE *wav = NULL;
        @try {
            AudioStreamBasicDescription format = {0};
            if (!openM4a(env, source, &file, &format)) return 0;
            // 与 Android 归档恢复契约一致，保持采样率，并允许立体声恢复为单声道。
            if (format.mSampleRate != targetSampleRate ||
                (format.mChannelsPerFrame != (UInt32)targetChannels &&
                 !(format.mChannelsPerFrame == 2 && targetChannels == 1))) {
                throwIOException(env, @"归档音频的采样率或声道数与预期不一致", kAudioFileUnsupportedDataFormatError);
                return 0;
            }
            if (!setClientFormat(env, file, targetSampleRate, targetChannels)) return 0;
            if (format.mChannelsPerFrame == 2 && targetChannels == 1) {
                AudioChannelLayout layout = { .mChannelLayoutTag = kAudioChannelLayoutTag_Mono };
                if (!checkStatus(env, ExtAudioFileSetProperty(file, kExtAudioFileProperty_ClientChannelLayout,
                                                              offsetof(AudioChannelLayout, mChannelDescriptions), &layout),
                                 @"无法配置 AAC 单声道输出")) return 0;
            }
            wav = fopen(target.fileSystemRepresentation, "wb");
            if (wav == NULL) {
                fileError(env, @"无法创建暂存 WAV 文件");
                return 0;
            }
            if (!writeWavHeader(env, wav, targetSampleRate, targetChannels, 0)) return 0;
            jlong decodedFrames = 0;
            if (!readPcmFrames(env, file, targetChannels, wav, &decodedFrames)) return 0;
            if (decodedFrames == 0) {
                throwIOException(env, @"M4A 归档未能完整解码出音频帧", kAudioFileInvalidFileError);
                return 0;
            }
            uint64_t dataBytes = (uint64_t)decodedFrames * targetChannels * sizeof(int16_t);
            if (!writeWavHeader(env, wav, targetSampleRate, targetChannels, dataBytes)) return 0;
            if (fflush(wav) != 0 || fsync(fileno(wav)) != 0) {
                fileError(env, @"无法同步解码后的 WAV 文件");
                return 0;
            }
            return decodedFrames;
        } @finally {
            closeStream(env, wav, @"无法关闭暂存 WAV 文件");
            closeAudioFile(env, file, @"无法关闭 M4A 解码文件");
        }
    }
}
