package com.promenar.infinity.data.knowledge

import com.promenar.infinity.desktop.DesktopS2Mounts
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess

internal actual suspend fun grantPlatformKnowledgeBaseAccess(
    access: ExternalWorkspaceAccess,
    approved: KnowledgeAccessPreview,
): List<ExternalMount>? = (access as? DesktopS2Mounts)
    ?.grantKnowledgeBaseAccess(approved.sessionId, approved.knowledgeBases)
