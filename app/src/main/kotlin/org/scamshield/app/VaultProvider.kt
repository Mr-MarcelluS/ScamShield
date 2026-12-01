package org.scamshield.app

import android.content.Context
import org.scamshield.data.DeviceVault

object VaultProvider {
    @Volatile private var instance: DeviceVault? = null
    fun get(context: Context): DeviceVault = instance ?: synchronized(this) {
        instance ?: DeviceVault(context.applicationContext).also { instance = it }
    }
}
