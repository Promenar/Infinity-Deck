package com.promenar.infinity.data.rag

import androidx.compose.ui.graphics.ImageBitmap
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.PlatformImageCodec
import java.io.File
import java.io.InputStream
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ImageMetadata(
    val title: String? = null,
    val docId: String? = null,
    val sessionId: String? = null,
    val mimeType: String = "image/jpeg"
)

class ImageService(
    private val embeddingClient: EmbeddingClient,
    private val vectorStore: VectorStore,
    private val textSplitter: RecursiveCharacterTextSplitter,
    private val legacySource: ((LegacyImageUri) -> InputStream?)? = null,
) {
    constructor(
        context: LegacyContext,
        embeddingClient: EmbeddingClient,
        vectorStore: VectorStore,
        textSplitter: RecursiveCharacterTextSplitter,
    ) : this(embeddingClient, vectorStore, textSplitter, { openRagImage(context, it) })

    private val descriptionPromptZh = "请详细描述这张图片的内容。描述将被用于语义搜索与知识检索。请包含关键对象、文字、人物、场景和氛围。请使用中文回答。"
    private val descriptionPromptEn = "Please describe this image in detail. The description will be used for searching and retrieval. Include key objects, text, people, setting, and mood."

    suspend fun processImage(
        uri: LegacyImageUri,
        metadata: ImageMetadata,
        language: String = "en",
    ): Result<String> = processImage(metadata, language, "Failed to load image from URI: $uri") {
        legacySource?.invoke(uri)
    }

    suspend fun processImage(
        file: File,
        metadata: ImageMetadata,
        language: String = "en",
    ): Result<String> = processImage(metadata, language, file::inputStream)

    /** 读取并关闭输入流，统一以 JPEG 传递至描述流程。 */
    suspend fun processImage(
        metadata: ImageMetadata,
        language: String = "en",
        openStream: () -> InputStream?,
    ): Result<String> = processImage(metadata, language, "Failed to load image", openStream)

    private suspend fun processImage(
        metadata: ImageMetadata,
        language: String,
        invalidSource: String,
        openStream: () -> InputStream?,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val image = try {
                openStream()?.use { RagImageCodec.decode(it) } ?: error(invalidSource)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                return@withContext Result.failure(IllegalArgumentException(invalidSource, error))
            }
            val encoded = try {
                RagImageCodec.encode(image, "image/jpeg", 85)
            } finally {
                RagImageCodec.release(image)
            }
            processImageBase64(Base64.getEncoder().encodeToString(encoded), metadata, language)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun processImageBase64(
        base64Image: String,
        metadata: ImageMetadata,
        language: String = "en"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val description = describeImageInternal(base64Image, language)

            val chunks = textSplitter.splitText(description)
            val (embeddings, embeddingSpace) = embeddingClient.embedDocumentsForIndex(chunks)

            val vectors = chunks.zip(embeddings.embeddings).map { (chunk, embedding) ->
                VectorStore.NewVectorRecord(
                    docId = metadata.docId ?: UUID.randomUUID().toString(),
                    sessionId = metadata.sessionId,
                    content = chunk,
                    embedding = embedding,
                    metadata = withVectorSpaceMetadata("type=image&mime=${metadata.mimeType}${metadata.title?.let { "&title=$it" } ?: ""}", embeddingSpace)
                )
            }
            vectorStore.addVectorRecords(vectors)

            Result.success(description)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun describeImageInternal(
        base64Image: String,
        language: String
    ): String {
        val prompt = if (language == "zh") descriptionPromptZh else descriptionPromptEn
        return prompt
    }

}

internal expect object RagImageCodec : PlatformImageCodec {
    suspend fun decode(input: InputStream): ImageBitmap
    fun release(image: ImageBitmap)
}

internal expect fun openRagImage(context: LegacyContext, uri: LegacyImageUri): InputStream?
