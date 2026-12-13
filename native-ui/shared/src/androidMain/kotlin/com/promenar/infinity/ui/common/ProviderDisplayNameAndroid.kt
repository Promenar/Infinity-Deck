package com.promenar.infinity.ui.common

import android.content.res.Resources
import com.promenar.infinity.R
import com.promenar.infinity.data.remote.protocol.ProtocolType

/** Android 非组合调用方兼容重载。 */
fun providerDisplayName(name: String, protocol: ProtocolType?, resources: Resources): String =
    providerDisplayName(
        name = name,
        protocol = protocol,
        protocolLabel = { it.label(resources) },
        defaultLabel = resources.getString(R.string.provider_models_default_provider),
    )
