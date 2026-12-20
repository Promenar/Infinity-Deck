package com.promenar.infinity.recording.contracts

import java.io.File

public enum class RecordingHotwordCandidateCategory { PLACE_PROJECT, PERSON_ORG, TERM_ACRONYM, GENERAL }

public enum class RecordingHotwordCandidateSource { DIRECT_GLOSSARY, DOCUMENT_HEURISTIC, KNOWLEDGE_GRAPH, AI_EXTRACTED }

public data class RecordingHotwordCandidate(
    val text: String,
    val spoken: String = "",
    val category: RecordingHotwordCandidateCategory = RecordingHotwordCandidateCategory.GENERAL,
    val source: RecordingHotwordCandidateSource = RecordingHotwordCandidateSource.DIRECT_GLOSSARY,
    val alreadyExists: Boolean = false,
    val selected: Boolean = !alreadyExists,
)

public data class RecordingHotwordExtractionResult(
    val candidates: List<RecordingHotwordCandidate>,
    val detectedStructuredList: Boolean,
    val detectedLinksOnly: Boolean = false,
    val sourceLabel: String? = null,
    val usedAi: Boolean = false,
    val truncatedInput: Boolean = false,
)

public data class RecordingKnowledgeDocumentSummary(
    val id: String,
    val title: String,
    val subtitle: String,
    val fileTypeLabel: String,
    val kgEntityCount: Int = 0,
)

public interface RecordingHotwordDocumentReader {
    suspend fun readText(file: File, maxChars: Int = 80_000): String
}

public interface RecordingHotwordKnowledgeSource {
    suspend fun listDocuments(): List<RecordingKnowledgeDocumentSummary>
    suspend fun loadGraphEntities(documentIds: List<String>? = null): List<RecordingHotwordCandidate>
    suspend fun readDocumentsText(documentIds: List<String>, maxChars: Int = 80_000): String
}
