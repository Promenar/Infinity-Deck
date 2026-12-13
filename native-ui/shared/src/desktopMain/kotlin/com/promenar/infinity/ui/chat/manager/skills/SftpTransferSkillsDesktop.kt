package com.promenar.infinity.ui.chat.manager.skills

internal actual fun isPlatformNoSpaceError(error: Throwable): Boolean =
    error.message?.contains("No space left", ignoreCase = true) == true
