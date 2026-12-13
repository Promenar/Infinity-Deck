package com.promenar.infinity.ui.common

import android.content.res.Resources
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.labelRes

/** Android 非组合调用方的资源解析重载。 */
fun ProtocolType.label(resources: Resources): String = resources.getString(labelRes)
