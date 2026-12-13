package com.promenar.infinity.data.session

import java.nio.file.Path

internal expect fun verifyPlatformSessionWorkspaceIdentity(path: Path, identity: String)
