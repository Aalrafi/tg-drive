package com.rafi.teledrivenext.auth

import android.app.Application
import com.rafi.teledrivenext.core.telegram.TelegramAuthClient
import com.rafi.teledrivenext.security.SecureTelegramStore

/**
 * TDLib allows only one client per database directory in a process.
 * Keep exactly one auth client for the whole app process so activity or
 * ViewModel recreation can never open the same td.binlog twice.
 */
object TelegramClientProvider {
    @Volatile
    private var instance: TelegramAuthClient? = null

    fun get(application: Application): TelegramAuthClient {
        return instance ?: synchronized(this) {
            instance ?: run {
                val secureStore = SecureTelegramStore(application)
                TelegramAuthClient(
                    context = application,
                    applicationVersion = "0.9.3",
                    credentialsProvider = { secureStore.loadCredentials() },
                    databaseEncryptionKeyProvider = {
                        secureStore.loadOrCreateDatabaseEncryptionKey()
                    },
                ).also { instance = it }
            }
        }
    }
}
