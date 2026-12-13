package com.promenar.infinity.data.knowledge

import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess

internal actual suspend fun grantPlatformKnowledgeBaseAccess(
    access: ExternalWorkspaceAccess,
    approved: KnowledgeAccessPreview,
): List<ExternalMount>? =
    (access as? ExternalFolderManager)?.grantKnowledgeBaseAccess(approved.sessionId, approved.knowledgeBases)
