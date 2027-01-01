package com.promenar.infinity.ui.runtime

import androidx.compose.runtime.compositionLocalOf

data class RuntimeEntryState(
    val active: Int,
    val attention: Int,
    val failure: Boolean,
    val open: Boolean,
    val onClick: () -> Unit,
    val foreground: Boolean = true,
    val hover: ((Boolean) -> Unit)? = null,
)

val LocalRuntimeEntry = compositionLocalOf<RuntimeEntryState?> { null }
