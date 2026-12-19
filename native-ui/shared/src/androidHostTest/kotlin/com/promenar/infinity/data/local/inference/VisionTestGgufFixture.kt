package com.promenar.infinity.data.local.inference

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun writeVisionTestGguf(
    file: File,
    architecture: String = "qwen2",
    vision: Boolean = false,
    projectorType: String = "",
): File {
    val buffer = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN)
    fun string(value: String) {
        val bytes = value.encodeToByteArray()
        buffer.putLong(bytes.size.toLong()).put(bytes)
    }
    buffer.put("GGUF".encodeToByteArray()).putInt(3).putLong(0).putLong(3)
    string("general.architecture")
    buffer.putInt(8)
    string(architecture)
    string("clip.has_vision_encoder")
    buffer.putInt(7).put(if (vision) 1.toByte() else 0.toByte())
    string("clip.projector_type")
    buffer.putInt(8)
    string(projectorType)
    file.writeBytes(buffer.array().copyOf(buffer.position()))
    return file
}
