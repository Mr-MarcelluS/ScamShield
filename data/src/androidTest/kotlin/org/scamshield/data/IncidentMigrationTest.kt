package org.scamshield.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class IncidentMigrationTest {
    @Suppress("DEPRECATION")
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(),
        IncidentDatabase::class.java.canonicalName!!, FrameworkSQLiteOpenHelperFactory())
    @Test fun additiveMigrationPreservesEncryptedBytes() {
        val name = "synthetic-migration"
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO incidents (id,createdAt,updatedAt,status,payload,wrappedKey,deleting) VALUES ('00000000-0000-0000-0000-000000000001',1,2,'OPEN',X'010203',X'040506',0)")
            close()
        }
        helper.runMigrationsAndValidate(name, 3, true, IncidentDatabase.MIGRATION_1_2, IncidentDatabase.MIGRATION_2_3).use { db ->
            db.query("SELECT payload, wrappedKey, payloadVersion, updatedAt FROM incidents").use { row ->
                assertTrue(row.moveToFirst())
                assertArrayEquals(byteArrayOf(1,2,3), row.getBlob(0))
                assertArrayEquals(byteArrayOf(4,5,6), row.getBlob(1))
                assertEquals(1, row.getInt(2)); assertEquals(2L, row.getLong(3))
                assertFalse(row.moveToNext())
            }
        }
    }
}
