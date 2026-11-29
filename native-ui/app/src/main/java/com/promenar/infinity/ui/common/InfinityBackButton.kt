package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R

@Composable
fun InfinityBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfinityIconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        variant = InfinityIconButtonVariant.Ghost,
        size = InfinityIconButtonSize.Standard,
        contentDescription = stringResource(R.string.common_cd_back),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}
