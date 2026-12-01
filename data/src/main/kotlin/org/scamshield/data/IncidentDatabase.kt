package org.scamshield.data

import android.content.Context
import androidx.room.*

@Entity(tableName = "incidents")
data class IncidentRow(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val status: String,
    val payload: ByteArray,
    val wrappedKey: ByteArray?,
    val deleting: Boolean = false,
    @ColumnInfo(defaultValue = "1") val payloadVersion: Int = 1
)

@Dao
interface IncidentDao {
    @Query("SELECT * FROM incidents WHERE id = :id") fun find(id: String): IncidentRow?
    @Query("SELECT * FROM incidents WHERE deleting = 0 AND (createdAt > :time OR (createdAt = :time AND id > :afterId)) ORDER BY createdAt, id LIMIT :limit")
    fun page(time: Long, afterId: String, limit: Int): List<IncidentRow>
    @Insert(onConflict = OnConflictStrategy.ABORT) fun insert(row: IncidentRow)
    @Update fun update(row: IncidentRow): Int
    @Query("UPDATE incidents SET deleting = 1, wrappedKey = NULL, payload = X'' WHERE id = :id") fun revoke(id: String)
    @Query("SELECT id FROM incidents WHERE deleting = 1") fun pendingDeletion(): List<String>
    @Query("DELETE FROM incidents WHERE id = :id AND deleting = 1") fun finishDeletion(id: String)
    @Query("DELETE FROM incidents") fun deleteAll()
}

@Database(entities = [IncidentRow::class, EvidenceRow::class], version = 3, exportSchema = true)
abstract class IncidentDatabase : RoomDatabase() {
    abstract fun incidents(): IncidentDao
    abstract fun evidence(): EvidenceDao
    companion object {
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS evidence (id TEXT NOT NULL, incidentId TEXT NOT NULL, storedBytes INTEGER NOT NULL, state TEXT NOT NULL, metadata BLOB NOT NULL, PRIMARY KEY(id), FOREIGN KEY(incidentId) REFERENCES incidents(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_evidence_incidentId ON evidence(incidentId)")
            }
        }
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE incidents ADD COLUMN payloadVersion INTEGER NOT NULL DEFAULT 1")
            }
        }
        fun open(context: Context): IncidentDatabase = Room.databaseBuilder(context.applicationContext,
            IncidentDatabase::class.java, "incidents.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    }
}
