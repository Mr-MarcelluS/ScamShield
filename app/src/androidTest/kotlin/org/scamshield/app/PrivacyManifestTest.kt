package org.scamshield.app

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivacyManifestTest {
    @Test fun packagedBackupRulesExcludeCredentialAndDeviceProtectedStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP == 0)
        val expected = setOf("root", "file", "database", "sharedpref", "external", "device_root", "device_file", "device_database", "device_sharedpref")
        for (resource in listOf(R.xml.backup_rules, R.xml.data_extraction_rules)) {
            val groups = mutableMapOf<String, MutableSet<String>>()
            var group = ""
            context.resources.getXml(resource).use { parser ->
                while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
                        if (parser.name in setOf("full-backup-content", "cloud-backup", "device-transfer")) group = parser.name
                        if (parser.name == "exclude") {
                            assertTrue(parser.getAttributeValue(null, "path") == ".")
                            groups.getOrPut(group) { mutableSetOf() }.add(parser.getAttributeValue(null, "domain"))
                        }
                    }
                    parser.next()
                }
            }
            assertTrue(groups.isNotEmpty() && groups.values.all { it == expected })
            if (resource == R.xml.data_extraction_rules) assertTrue(groups.keys == setOf("cloud-backup", "device-transfer"))
        }
    }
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
