package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.legacySecrets

internal actual fun legacySearchSecretStore(application: LegacyApplication): SecretStore =
    legacySecrets(application)
