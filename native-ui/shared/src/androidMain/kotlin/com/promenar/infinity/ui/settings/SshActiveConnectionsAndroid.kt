package com.promenar.infinity.ui.settings

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.util.Date

@Composable
internal actual fun formatSshConnectionTime(millis: Long): String =
    DateFormat.getTimeFormat(LocalContext.current).format(Date(millis))
