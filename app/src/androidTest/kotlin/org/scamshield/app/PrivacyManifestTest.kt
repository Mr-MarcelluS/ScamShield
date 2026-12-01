package org.scamshield.app

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivacyManifestTest {
    @Test fun installedApplicationCannotReadInboxOrConnectToNetwork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        @Suppress("DEPRECATION")
        val permissions = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toSet().orEmpty()
        val forbidden = setOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.READ_SMS",
            "android.permission.READ_CONTACTS", "android.permission.READ_CALL_LOG", "android.permission.MANAGE_EXTERNAL_STORAGE")
        assertTrue("Forbidden installed permission", permissions.intersect(forbidden).isEmpty())
        @Suppress("DEPRECATION")
        val services = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SERVICES).services.orEmpty()
        assertTrue("Telemetry backend must not be registered", services.none { it.name.contains("TransportBackendDiscovery") })
    }
}
