package com.promenar.infinity.doctext

import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 文本编码识别：先看 BOM（UTF-8 / UTF-16LE / UTF-16BE），否则依次严格校验 UTF-8 与 GB18030。
 *
 * 每个候选编码都会逐流完整解码一遍，不缓存整份文件；含 NUL 或控制字符过多的内容判为二进制。
 */
internal object DocumentTextEncoding {
    data class Encoding(val charset: Charset, val skip: Int)

    private val GB18030: Charset = Charset.forName("GB18030")

    fun open(file: File): Reader {
        val encoding = detect { check -> file.inputStream().use(check) }
        val input = file.inputStream()
        return try {
            reader(input, encoding)
        } catch (error: Throwable) {
            input.close()
            throw error
        }
    }

    /** 通过可重新打开的受控输入逐次校验完整流。 */
    fun detect(withStream: ((InputStream) -> Boolean) -> Boolean): Encoding {
        var prefix = ByteArray(0)
        withStream { input ->
            val bytes = ByteArray(3)
            var count = 0
            while (count < bytes.size) {
                val n = input.read(bytes, count, bytes.size - count)
                if (n < 0) break
                if (n > 0) {
                    count += n
                } else {
                    val single = input.read()
                    if (single < 0) break
                    bytes[count++] = single.toByte()
                }
            }
            prefix = bytes.copyOf(count)
            true
        }
        return candidates(prefix).firstOrNull { encoding -> withStream { valid(it, encoding) } }
            ?: throw DocumentTextException(
                DocumentTextError.TEXT_ENCODING_UNRECOGNIZED,
                "无法识别文本编码或文件不是纯文本，请转换为 UTF-8 后重试",
            )
    }

    fun reader(input: InputStream, encoding: Encoding): Reader {
        val buffered = input.buffered()
        repeat(encoding.skip) {
            if (buffered.read() < 0) {
                throw DocumentTextException(DocumentTextError.TEXT_ENCODING_UNRECOGNIZED, "文本编码标记不完整")
            }
        }
        val decoder = encoding.charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return InputStreamReader(buffered, decoder)
    }

    private fun candidates(prefix: ByteArray): List<Encoding> {
        val bom = when {
            prefix.size >= 3 && prefix[0] == 0xef.toByte() && prefix[1] == 0xbb.toByte() && prefix[2] == 0xbf.toByte() ->
                Encoding(Charsets.UTF_8, 3)
            prefix.size >= 2 && prefix[0] == 0xff.toByte() && prefix[1] == 0xfe.toByte() -> Encoding(Charsets.UTF_16LE, 2)
            prefix.size >= 2 && prefix[0] == 0xfe.toByte() && prefix[1] == 0xff.toByte() -> Encoding(Charsets.UTF_16BE, 2)
            else -> null
        }
        return bom?.let { listOf(it) } ?: listOf(Encoding(Charsets.UTF_8, 0), Encoding(GB18030, 0))
    }

    private fun valid(input: InputStream, encoding: Encoding): Boolean = try {
        val reader = reader(input, encoding)
        val buffer = CharArray(8192)
        var total = 0L
        var controls = 0L
        var binary = false
        while (!binary) {
            val count = reader.read(buffer)
            if (count < 0) break
            for (index in 0 until count) {
                val char = buffer[index]
                if (char == '\u0000') {
                    binary = true
                    break
                }
                if (Character.isISOControl(char) && char !in "\t\n\r\u000c") controls++
            }
            total += count
        }
        // GB18030 几乎能解码任意字节，需额外限制控制字符比例以排除二进制内容。
        !binary && (encoding.charset != GB18030 || controls * 100 <= total)
    } catch (_: CharacterCodingException) {
        false
    }
}
