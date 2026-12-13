package com.promenar.infinity.ui.chat.manager.skills

internal actual fun platformWorkspaceErrno(failure: Exception): Int? = (failure as? android.system.ErrnoException)?.errno
