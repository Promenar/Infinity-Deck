package com.promenar.infinity.data.session

import com.promenar.infinity.data.repository.SecureWorkspaceFileOps
import java.nio.file.Path

internal actual fun verifyPlatformSessionWorkspaceIdentity(path: Path, identity: String) {
    SecureWorkspaceFileOps().ensureRoot(path, initializeIdentity = false, expectedIdentity = identity)
}
