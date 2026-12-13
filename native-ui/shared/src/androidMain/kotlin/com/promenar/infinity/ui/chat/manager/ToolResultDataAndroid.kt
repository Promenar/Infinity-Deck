package com.promenar.infinity.ui.chat.manager

internal actual fun sanitizeKnowledgeAccessResult(trimmed: String): String? = runCatching {
                com.promenar.infinity.data.model.json.encodeToString(
                    com.promenar.infinity.data.model.json.decodeFromString<com.promenar.infinity.data.knowledge.KnowledgeAccessPreview>(trimmed))
            }.getOrNull()
