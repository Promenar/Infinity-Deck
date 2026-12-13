package com.promenar.infinity.data.backup

import com.promenar.infinity.platform.asKeyValueStore
import android.content.Context
import android.content.SharedPreferences
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore
import com.promenar.infinity.data.security.SecretStore

/** 可跨进程重启补偿的 Secret prepared store；事务元数据从不保存 Secret 值。 */
class AndroidTransactionalBackupSecretStore internal constructor(
    private val liveStore: SecretStore,
    private val stagingStore: SecretStore,
    private val metadataPreferences: SharedPreferences,
    private val proxyBackup: BuiltInProxyBackupBridge? = null,
) : TransactionalBackupSecretStore by DurableBackupSecretStore(
    liveStore,
    stagingStore,
    metadataPreferences.asKeyValueStore(METADATA_PREFERENCES),
    proxyBackup?.let { bridge ->
        BackupProxySecretAccess(bridge::snapshot, bridge::apply, { bytes, rollback ->
            BuiltInProxyBackupBridge.validate(bytes, rollback)
        })
    },
) {
    constructor(
        context: Context,
        liveStore: SecretStore = AndroidKeystoreSecretStore(context),
    ) : this(
        liveStore = liveStore,
        stagingStore = AndroidKeystoreSecretStore(context, STAGING_PREFERENCES, STAGING_KEY_ALIAS),
        metadataPreferences = context.applicationContext.getSharedPreferences(
            METADATA_PREFERENCES,
            Context.MODE_PRIVATE,
        ),
        proxyBackup = BuiltInProxyBackupBridge.android(context),
    )

    private companion object {
        const val METADATA_PREFERENCES = "infinity_backup_secret_transactions_v1"
        const val STAGING_PREFERENCES = "infinity_backup_secret_staging_v1"
        const val STAGING_KEY_ALIAS = "infinity.backup.secret.staging.v1"
    }
}
