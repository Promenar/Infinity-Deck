@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_back
import com.promenar.infinity.voice.resources.voice_p1_pending_status
import org.jetbrains.compose.resources.stringResource

/**
 * P1 子页受控占位页：
 * 在离线模型中心与本地加密备份迁移正式界面接入前，
 * 仅提供单行状态提示与返回按钮，不渲染未定稿表单。
 */
@Composable
internal fun VoiceP1PendingScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    InfinitySettingsPageLayout(
        title = title,
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(Res.string.voice_p1_pending_status),
                    style = InfinityTypography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityButton(
                    text = stringResource(Res.string.voice_common_back),
                    onClick = onBack,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                )
            }
        }
    }
}
