package com.promenar.infinity.data.rag

import java.io.File

internal expect fun defaultRagCheckpointRoot(directory: String, persistent: Boolean = false): File
