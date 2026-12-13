package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.labelResource
import org.jetbrains.compose.resources.stringResource

/** 协议在界面上的名称，随系统语言切换；存储与迁移匹配另用冻结的历史显示名。 */
@Composable
fun ProtocolType.label(): String = stringResource(labelResource)
