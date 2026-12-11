package com.promenar.infinity.data.backup

import android.content.Context
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.proxy.BuiltInProxyStore
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore

internal class BuiltInProxyBackupBridge(private val store: () -> BuiltInProxyStore) {
    fun snapshot(forRollback: Boolean = false): ByteArray? = store().backupSnapshot(forRollback)
    fun apply(bytes: ByteArray?, restoringBefore: Boolean) = store().applyBackupSnapshot(bytes, restoringBefore)

    companion object {
        fun android(context: Context): BuiltInProxyBackupBridge {
            val app = context.applicationContext
            val proxy by lazy {
                (app as? InfinityApplication)?.builtInProxyStore ?: BuiltInProxyStore(
                    app.getSharedPreferences(BuiltInProxyStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
                    secretStore = { AndroidKeystoreSecretStore(app, "infinity_proxy_secrets", "infinity.proxy.secrets.v1") },
                )
            }
            return BuiltInProxyBackupBridge { proxy }
        }

        fun validate(bytes: ByteArray, forRollback: Boolean = false) = BuiltInProxyStore.validateBackupSnapshot(bytes, forRollback)
    }
}
