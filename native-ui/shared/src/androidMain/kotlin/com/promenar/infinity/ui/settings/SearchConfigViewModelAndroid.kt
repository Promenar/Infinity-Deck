package com.promenar.infinity.ui.settings

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacySearchSecretStore(application: LegacyApplication): SecretStore =
    (application as? InfinityApplication)?.secretStore ?: AndroidKeystoreSecretStore(application)
