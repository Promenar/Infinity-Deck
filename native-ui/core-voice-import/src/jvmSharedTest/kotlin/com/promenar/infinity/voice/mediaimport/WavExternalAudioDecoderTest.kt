package com.promenar.infinity.voice.mediaimport

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class WavExternalAudioDecoderTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun decodesPcm16StereoWavWithExtraRiffChunksTo16kMonoPcm16() = runTest {
        val source = File(tempDir, "meeting_44k_stereo.wav")
        val target = File(tempDir, "decoded_16k.wav")
        writeSyntheticPcm16WavWithJunkChunk(
            file = source,
            sampleRateHz = 44_100,
            channels = 2,
            frames = 44_100,
            frequencyHz = 440.0,
        )

        val meta = WavExternalAudioDecoder.probe(source)
        assertEquals("meeting_44k_stereo.wav", meta.fileName)
        assertEquals(1_000L, meta.durationMs)
        assertEquals(source.length(), meta.fileSizeBytes)
        assertEquals(44_100, meta.sampleRateHz)
        assertEquals(2, meta.channelCount)
        assertFalse(meta.hasVideoTrack)

        val progressEvents = mutableListOf<ExternalAudioDecodeProgress>()
        val result = WavExternalAudioDecoder.decodeTo16kMonoWav(source, target) { progress ->
            progressEvents += progress
        }

        assertEquals(target, result.outputWavFile)
        assertEquals(16_000L, result.pcmFrames)
        assertEquals(1_000L, result.durationMs)
        assertTrue(progressEvents.size >= 2)
        assertEquals(0.0f, progressEvents.first().fraction, 1e-6f)
        assertEquals(1.0f, progressEvents.last().fraction, 1e-6f)
        for (i in 1 until progressEvents.size) {
            assertTrue(progressEvents[i].fraction >= progressEvents[i - 1].fraction)
        }

        val samples = readDecoded16kMonoWavSamples(target)
        assertEquals(16_000, samples.size)
        assertTrue(normalizedToneEnergyRatio(samples, 16_000, 440.0) > 0.995)
    }

    @Test
    fun decodesPcm24PackedAndExtensibleWavTo16kMonoPcm16() = runTest {
        val standard24 = File(tempDir, "studio_48k_24bit.wav")
        val targetStandard = File(tempDir, "studio_standard_out.wav")
        writeSyntheticPcm24Wav(
            file = standard24,
            sampleRateHz = 48_000,
            channels = 2,
            frames = 24_000, // 0.5 秒
            frequencyHz = 880.0,
            useExtensibleHeader = false,
        )

        val resultStandard = WavExternalAudioDecoder.decodeTo16kMonoWav(standard24, targetStandard)
        assertEquals(8_000L, resultStandard.pcmFrames)
        assertEquals(500L, resultStandard.durationMs)
        val samplesStandard = readDecoded16kMonoWavSamples(targetStandard)
        assertTrue(normalizedToneEnergyRatio(samplesStandard, 16_000, 880.0) > 0.998)

        val extensible24 = File(tempDir, "studio_extensible_24bit.wav")
        val targetExtensible = File(tempDir, "studio_extensible_out.wav")
        writeSyntheticPcm24Wav(
            file = extensible24,
            sampleRateHz = 48_000,
            channels = 2,
            frames = 24_000,
            frequencyHz = 880.0,
            useExtensibleHeader = true,
        )
        val resultExtensible = WavExternalAudioDecoder.decodeTo16kMonoWav(extensible24, targetExtensible)
        assertEquals(8_000L, resultExtensible.pcmFrames)
        assertArrayEquals(samplesStandard, readDecoded16kMonoWavSamples(targetExtensible))
    }

    @Test
    fun decodesIeeeFloat32AndUnsignedPcm8WithSafeClamping() = runTest {
        val floatWav = File(tempDir, "float32_48k.wav")
        val floatOut = File(tempDir, "float32_out.wav")
        writeSyntheticFloat32Wav(
            file = floatWav,
            sampleRateHz = 48_000,
            frames = 48_000,
            frequencyHz = 500.0,
            injectOutOfRangeAndNaN = false,
        )
        val floatResult = WavExternalAudioDecoder.decodeTo16kMonoWav(floatWav, floatOut)
        assertEquals(16_000L, floatResult.pcmFrames)
        val floatSamples = readDecoded16kMonoWavSamples(floatOut)
        assertTrue(normalizedToneEnergyRatio(floatSamples, 16_000, 500.0) > 0.999)

        // 验证 ±1.8f 越界与 NaN 被安全限幅/归零，不发生整数溢出翻转
        val hotFloatWav = File(tempDir, "float32_hot_16k.wav")
        val hotFloatOut = File(tempDir, "float32_hot_out.wav")
        writeRawFloat32Mono16kWav(hotFloatWav, floatArrayOf(1.8f, -1.8f, Float.NaN, 0.5f, -0.5f))
        WavExternalAudioDecoder.decodeTo16kMonoWav(hotFloatWav, hotFloatOut)
        val clampedSamples = readDecoded16kMonoWavSamples(hotFloatOut)
        assertArrayEquals(
            shortArrayOf(Short.MAX_VALUE, Short.MIN_VALUE, 0, 16384, -16384),
            clampedSamples,
        )

        // 验证 PCM8 (unsigned 8-bit, 128 为静音零点)
        val pcm8Wav = File(tempDir, "legacy_pcm8.wav")
        val pcm8Out = File(tempDir, "legacy_pcm8_out.wav")
        writeSyntheticPcm8Wav(pcm8Wav, sampleRateHz = 16_000, samplesU8 = byteArrayOf(128.toByte(), 255.toByte(), 0))
        WavExternalAudioDecoder.decodeTo16kMonoWav(pcm8Wav, pcm8Out)
        val pcm8Decoded = readDecoded16kMonoWavSamples(pcm8Out)
        assertArrayEquals(shortArrayOf(0, 32512, Short.MIN_VALUE), pcm8Decoded)
    }

    @Test
    fun cancellationDuringDecodeCleansStagingAndPreservesExistingTarget() {
        val source = File(tempDir, "long_cancel_source.wav")
        val freshTarget = File(tempDir, "cancelled_target.wav")
        // 48kHz 立体声 4 秒 = 192,000 帧（跨越 46+ 个 4096 帧读取块）
        writeSyntheticPcm16WavWithJunkChunk(
            file = source,
            sampleRateHz = 48_000,
            channels = 2,
            frames = 192_000,
            frequencyHz = 440.0,
        )

        var caughtCancellation: CancellationException? = null
        runBlocking {
            var callbacks = 0
            val job: Job = launch {
                try {
                    WavExternalAudioDecoder.decodeTo16kMonoWav(source, freshTarget) {
                        callbacks++
                        if (callbacks >= 3) {
                            this.cancel("测试中途取消解码")
                        }
                    }
                } catch (ce: CancellationException) {
                    caughtCancellation = ce
                    throw ce
                }
            }
            job.join()
        }

        assertNotNull(caughtCancellation, "协程取消应抛出 CancellationException")
        assertEquals(ExternalAudioImportError.CANCELLED, caughtCancellation!!.toExternalAudioImportError())
        assertFalse(freshTarget.exists(), "中途取消解码不得生成半截目标 WAV 文件")
        assertNoTempLeftovers()

        // 当目标路径原本已存在旧文件时，中途取消不得破坏原有文件
        val existingTarget = File(tempDir, "existing_valid.wav")
        val sentinelBytes = "ORIGINAL_SAFE_CONTENT".encodeToByteArray()
        existingTarget.writeBytes(sentinelBytes)

        runBlocking {
            var callbacks = 0
            val job = launch {
                WavExternalAudioDecoder.decodeTo16kMonoWav(source, existingTarget) {
                    callbacks++
                    if (callbacks >= 2) {
                        this.cancel("保护既有目标文件")
                    }
                }
            }
            job.join()
        }

        assertArrayEquals(sentinelBytes, existingTarget.readBytes())
        assertNoTempLeftovers()
    }

    @Test
    fun rejectsCorruptHeadersTruncatedDataAndUnsupportedFormatsCleanly() = runTest {
        val target = File(tempDir, "should_never_exist.wav")

        // 1. 不存在的文件 -> IO_ERROR
        val missing = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.probe(File(tempDir, "missing.wav"))
        }
        assertEquals(ExternalAudioImportError.IO_ERROR, missing.error)

        // 2. 不支持的扩展名 -> UNSUPPORTED_FORMAT
        val badExtFile = File(tempDir, "clip.ogg").apply { writeBytes(ByteArray(64) { 1 }) }
        val badExt = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.probe(badExtFile)
        }
        assertEquals(ExternalAudioImportError.UNSUPPORTED_FORMAT, badExt.error)

        // 3. 空文件 -> CORRUPT_MEDIA
        val emptyWav = File(tempDir, "empty.wav").apply { writeBytes(ByteArray(0)) }
        val emptyErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(emptyWav, target)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, emptyErr.error)

        // 4. 小于 44 字节的残缺头 -> CORRUPT_MEDIA
        val shortWav = File(tempDir, "short.wav").apply { writeBytes("RIFF1234WAVE".encodeToByteArray()) }
        val shortErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(shortWav, target)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, shortErr.error)

        // 5. 错误魔数（非 RIFF/WAVE） -> CORRUPT_MEDIA
        val fakeMagic = File(tempDir, "fake.wav").apply {
            writeBytes(ByteArray(128) { idx -> if (idx < 4) "OggS"[idx].code.toByte() else 0 })
        }
        val fakeErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(fakeMagic, target)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, fakeErr.error)

        // 6. 非法采样率 / 非法声道数 / 错误 blockAlign -> CORRUPT_MEDIA
        val badRateWav = File(tempDir, "bad_rate.wav")
        writeCustomRawWavHeader(
            file = badRateWav,
            formatTag = 1,
            channels = 1,
            sampleRate = 0,
            bitsPerSample = 16,
            blockAlign = 2,
            declaredDataSize = 32,
            actualPayloadBytes = 32,
        )
        val badRateErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.probe(badRateWav)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, badRateErr.error)

        val badBlockAlignWav = File(tempDir, "bad_align.wav")
        writeCustomRawWavHeader(
            file = badBlockAlignWav,
            formatTag = 1,
            channels = 2,
            sampleRate = 16_000,
            bitsPerSample = 16,
            blockAlign = 2, // 2ch * 16bit 应为 4，故意写错为 2
            declaredDataSize = 64,
            actualPayloadBytes = 64,
        )
        val badAlignErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(badBlockAlignWav, target)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, badAlignErr.error)

        // 7. 截断的 data 块（声明 32,000 字节实际仅 40 字节） -> CORRUPT_MEDIA
        val truncatedWav = File(tempDir, "truncated.wav")
        writeCustomRawWavHeader(
            file = truncatedWav,
            formatTag = 1,
            channels = 1,
            sampleRate = 16_000,
            bitsPerSample = 16,
            blockAlign = 2,
            declaredDataSize = 32_000,
            actualPayloadBytes = 40,
        )
        val truncatedErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(truncatedWav, target)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, truncatedErr.error)

        // 8. 压缩 ADPCM formatTag (0x0002) -> UNSUPPORTED_FORMAT
        val adpcmWav = File(tempDir, "adpcm.wav")
        writeCustomRawWavHeader(
            file = adpcmWav,
            formatTag = 0x0002,
            channels = 1,
            sampleRate = 16_000,
            bitsPerSample = 4,
            blockAlign = 256,
            declaredDataSize = 512,
            actualPayloadBytes = 512,
        )
        val adpcmErr = assertThrows<ExternalAudioImportException> {
            WavExternalAudioDecoder.decodeTo16kMonoWav(adpcmWav, target)
        }
        assertEquals(ExternalAudioImportError.UNSUPPORTED_FORMAT, adpcmErr.error)

        assertFalse(target.exists())
        assertNoTempLeftovers()
    }

    private fun assertNoTempLeftovers() {
        val leftovers = tempDir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue(leftovers.isEmpty(), "不应残留任何暂存 .tmp 文件：$leftovers")
    }
}

internal fun readDecoded16kMonoWavSamples(wavFile: File): ShortArray {
    RandomAccessFile(wavFile, "r").use { raf ->
        val header = ByteArray(44)
        raf.readFully(header)
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", header.decodeToString(0, 4))
        assertEquals("WAVEfmt ", header.decodeToString(8, 16))
        assertEquals(1, buf.getShort(20).toInt())
        assertEquals(1, buf.getShort(22).toInt())
        assertEquals(16_000, buf.getInt(24))
        assertEquals(16, buf.getShort(34).toInt())
        assertEquals("data", header.decodeToString(36, 40))
        val dataBytes = buf.getInt(40)
        assertEquals(44L + dataBytes.toLong(), wavFile.length())

        val payload = ByteArray(dataBytes)
        raf.readFully(payload)
        val shorts = ShortArray(dataBytes / 2)
        ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        return shorts
    }
}

internal fun writeSyntheticPcm16WavWithJunkChunk(
    file: File,
    sampleRateHz: Int,
    channels: Int,
    frames: Int,
    frequencyHz: Double,
) {
    val junkPayload = byteArrayOf(1, 2, 3, 4, 5) // 奇数长度 5，验证 RIFF 偶数对齐 pad byte 跳过逻辑
    val dataBytes = frames * channels * 2
    val out = ByteArrayOutputStream(128 + dataBytes)

    fun putAscii(tag: String) = out.write(tag.encodeToByteArray())
    fun putLe16(v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
    }
    fun putLe32(v: Int) {
        putLe16(v)
        putLe16(v ushr 16)
    }

    val junkTotal = 8 + junkPayload.size + (junkPayload.size % 2)
    val fmtTotal = 8 + 16
    val dataTotal = 8 + dataBytes
    val riffSize = 4 + junkTotal + fmtTotal + dataTotal

    putAscii("RIFF")
    putLe32(riffSize)
    putAscii("WAVE")

    putAscii("JUNK")
    putLe32(junkPayload.size)
    out.write(junkPayload)
    if (junkPayload.size % 2 == 1) out.write(0)

    putAscii("fmt ")
    putLe32(16)
    putLe16(1)
    putLe16(channels)
    putLe32(sampleRateHz)
    putLe32(sampleRateHz * channels * 2)
    putLe16(channels * 2)
    putLe16(16)

    putAscii("data")
    putLe32(dataBytes)
    for (f in 0 until frames) {
        val sample = (18_000.0 * sin(2.0 * PI * frequencyHz * f.toDouble() / sampleRateHz)).roundToInt()
        repeat(channels) {
            putLe16(sample)
        }
    }
    file.writeBytes(out.toByteArray())
}

internal fun writeSyntheticPcm24Wav(
    file: File,
    sampleRateHz: Int,
    channels: Int,
    frames: Int,
    frequencyHz: Double,
    useExtensibleHeader: Boolean,
) {
    val bytesPerSample = 3
    val blockAlign = channels * bytesPerSample
    val dataBytes = frames * blockAlign
    val fmtSize = if (useExtensibleHeader) 40 else 16
    val riffSize = 4 + (8 + fmtSize) + (8 + dataBytes)

    val buf = ByteBuffer.allocate(12 + 8 + fmtSize + 8 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("RIFF".encodeToByteArray())
    buf.putInt(riffSize)
    buf.put("WAVE".encodeToByteArray())
    buf.put("fmt ".encodeToByteArray())
    buf.putInt(fmtSize)
    buf.putShort((if (useExtensibleHeader) 0xFFFE else 0x0001).toShort())
    buf.putShort(channels.toShort())
    buf.putInt(sampleRateHz)
    buf.putInt(sampleRateHz * blockAlign)
    buf.putShort(blockAlign.toShort())
    buf.putShort(24)
    if (useExtensibleHeader) {
        buf.putShort(22) // cbSize
        buf.putShort(24) // validBitsPerSample
        buf.putInt(0x3) // speaker position mask
        buf.putShort(0x0001) // SubFormat PCM tag
        buf.putShort(0x0000)
        buf.put(
            byteArrayOf(
                0x00, 0x00, 0x10, 0x00,
                0x80.toByte(), 0x00, 0x00, 0xAA.toByte(),
                0x00, 0x38, 0x9B.toByte(), 0x71,
            ),
        )
    }

    buf.put("data".encodeToByteArray())
    buf.putInt(dataBytes)
    val maxAmp24 = 5_000_000.0
    for (f in 0 until frames) {
        val sample24 = (maxAmp24 * sin(2.0 * PI * frequencyHz * f.toDouble() / sampleRateHz)).roundToInt()
        repeat(channels) {
            buf.put((sample24 and 0xFF).toByte())
            buf.put(((sample24 ushr 8) and 0xFF).toByte())
            buf.put(((sample24 ushr 16) and 0xFF).toByte())
        }
    }
    file.writeBytes(buf.array())
}

internal fun writeSyntheticFloat32Wav(
    file: File,
    sampleRateHz: Int,
    frames: Int,
    frequencyHz: Double,
    injectOutOfRangeAndNaN: Boolean,
) {
    val dataBytes = frames * 4
    val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("RIFF".encodeToByteArray())
    buf.putInt(36 + dataBytes)
    buf.put("WAVEfmt ".encodeToByteArray())
    buf.putInt(16)
    buf.putShort(3) // IEEE Float
    buf.putShort(1)
    buf.putInt(sampleRateHz)
    buf.putInt(sampleRateHz * 4)
    buf.putShort(4)
    buf.putShort(32)
    buf.put("data".encodeToByteArray())
    buf.putInt(dataBytes)
    for (f in 0 until frames) {
        val v = if (injectOutOfRangeAndNaN && f == 0) {
            Float.NaN
        } else {
            (0.6 * sin(2.0 * PI * frequencyHz * f.toDouble() / sampleRateHz)).toFloat()
        }
        buf.putFloat(v)
    }
    file.writeBytes(buf.array())
}

internal fun writeRawFloat32Mono16kWav(file: File, samples: FloatArray) {
    val dataBytes = samples.size * 4
    val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("RIFF".encodeToByteArray())
    buf.putInt(36 + dataBytes)
    buf.put("WAVEfmt ".encodeToByteArray())
    buf.putInt(16)
    buf.putShort(3)
    buf.putShort(1)
    buf.putInt(16_000)
    buf.putInt(64_000)
    buf.putShort(4)
    buf.putShort(32)
    buf.put("data".encodeToByteArray())
    buf.putInt(dataBytes)
    for (s in samples) buf.putFloat(s)
    file.writeBytes(buf.array())
}

internal fun writeSyntheticPcm8Wav(file: File, sampleRateHz: Int, samplesU8: ByteArray) {
    val dataBytes = samplesU8.size
    val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("RIFF".encodeToByteArray())
    buf.putInt(36 + dataBytes)
    buf.put("WAVEfmt ".encodeToByteArray())
    buf.putInt(16)
    buf.putShort(1)
    buf.putShort(1)
    buf.putInt(sampleRateHz)
    buf.putInt(sampleRateHz)
    buf.putShort(1)
    buf.putShort(8)
    buf.put("data".encodeToByteArray())
    buf.putInt(dataBytes)
    buf.put(samplesU8)
    file.writeBytes(buf.array())
}

internal fun writeCustomRawWavHeader(
    file: File,
    formatTag: Int,
    channels: Int,
    sampleRate: Int,
    bitsPerSample: Int,
    blockAlign: Int,
    declaredDataSize: Int,
    actualPayloadBytes: Int,
) {
    val buf = ByteBuffer.allocate(44 + actualPayloadBytes).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("RIFF".encodeToByteArray())
    buf.putInt(36 + actualPayloadBytes)
    buf.put("WAVEfmt ".encodeToByteArray())
    buf.putInt(16)
    buf.putShort(formatTag.toShort())
    buf.putShort(channels.toShort())
    buf.putInt(sampleRate)
    buf.putInt(sampleRate * maxOf(1, blockAlign))
    buf.putShort(blockAlign.toShort())
    buf.putShort(bitsPerSample.toShort())
    buf.put("data".encodeToByteArray())
    buf.putInt(declaredDataSize)
    buf.put(ByteArray(actualPayloadBytes))
    file.writeBytes(buf.array())
}
