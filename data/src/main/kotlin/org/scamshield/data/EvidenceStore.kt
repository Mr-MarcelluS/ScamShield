package org.scamshield.data

import androidx.room.*
import kotlinx.serialization.Serializable
import org.scamshield.core.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Callable

@Entity(tableName = "evidence", foreignKeys = [ForeignKey(entity = IncidentRow::class, parentColumns = ["id"], childColumns = ["incidentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("incidentId")])
data class EvidenceRow(@PrimaryKey val id: String, val incidentId: String, val storedBytes: Long, val state: String, val metadata: ByteArray)
@Dao
interface EvidenceDao {
    @Query("SELECT * FROM evidence WHERE id = :id AND incidentId = :incidentId") fun find(incidentId: String, id: String): EvidenceRow?
    @Query("SELECT * FROM evidence WHERE incidentId = :incidentId AND state = 'READY' ORDER BY id") fun ready(incidentId: String): List<EvidenceRow>
    @Query("SELECT * FROM evidence WHERE state = 'STAGING'") fun staged(): List<EvidenceRow>
    @Query("SELECT COUNT(*) FROM evidence WHERE incidentId = :incidentId") fun count(incidentId: String): Int
    @Query("SELECT COALESCE(SUM(storedBytes),0) FROM evidence") fun totalBytes(): Long
    @Insert fun insert(row: EvidenceRow)
    @Query("UPDATE evidence SET state = 'READY' WHERE id = :id AND incidentId = :incidentId AND state = 'STAGING'") fun finish(incidentId: String, id: String)
    @Query("DELETE FROM evidence WHERE id = :id AND state = 'STAGING'") fun discardStage(id: String)
}
@Serializable
data class EvidenceDescriptor(val id: String, val incidentId: String, val mime: String, val size: Int, val width: Int, val height: Int, val originalSha256: String, val importedAt: Long) {
    init {
        require(isIncidentId(id) && isIncidentId(incidentId) && mime in listOf("image/png", "image/jpeg"))
        require(size in 1..ImageInput.MAX_BYTES && width > 0 && height > 0 && width.toLong()*height <= ImageInput.MAX_PIXELS)
        require(originalSha256.matches(Regex("[0-9a-f]{64}")) && importedAt >= 0)
    }
}

/** Single process singleton, blocking IO; only encrypted bytes reach disk. */
class EvidenceStore(private val db: IncidentDatabase, private val vault: VaultCipher, private val incidents: EncryptedIncidentRepository,
    private val root: File, private val checkpoint: (String) -> Unit = {}) {
    private val dao get() = db.evidence()
    private class Rejected(val failure: Failure) : RuntimeException()
    private fun <T> Outcome<T>.value(): T = when(this) { is Outcome.Success -> value; is Outcome.Error -> throw Rejected(failure) }
    private fun requireId(id: String) { if (!isIncidentId(id)) throw Rejected(Failure.INVALID_INPUT) }
    private fun incidentKey(id: String): ByteArray {
        requireId(id)
        val row = db.incidents().find(id) ?: throw Rejected(Failure.NOT_FOUND)
        if (row.deleting) throw Rejected(Failure.NOT_FOUND)
        return row.wrappedKey ?: throw Rejected(Failure.KEY_UNAVAILABLE)
    }
    private fun file(incidentId: String, id: String, staging: Boolean = false): File {
        requireId(incidentId); requireId(id)
        val dir = File(root, incidentId)
        if (!dir.exists() && !dir.mkdirs()) throw IOException()
        if (dir.canonicalFile.parentFile != root.canonicalFile) throw IOException()
        return File(dir, "$id.${if (staging) "stage" else "bin"}")
    }
    @Synchronized fun save(incidentId: String, id: String, image: ValidatedImage, importedAt: Long): Outcome<EvidenceDescriptor> = access {
        requireId(id)
        val key = incidentKey(incidentId)
        val bytes = image.copyBytes()
        try {
            if (ImageInput.digest(bytes) != image.sha256) throw Rejected(Failure.CORRUPT_DATA)
            val descriptor = EvidenceDescriptor(id, incidentId, image.mime, bytes.size, image.width, image.height, image.sha256, importedAt)
            val existing = dao.find(incidentId, id)
            if (existing != null) {
                if (existing.state != "READY") throw Rejected(Failure.CONFLICT)
                val prior = metadata(existing, key)
                if (prior.originalSha256 != descriptor.originalSha256) throw Rejected(Failure.CONFLICT)
                return@access prior
            }
            val metadataBytes = ContractJson.format.encodeToString(EvidenceDescriptor.serializer(), descriptor).toByteArray(Charsets.UTF_8)
            val encryptedMetadata = try { vault.encrypt(incidentId, key, metadataBytes, id, EvidencePurpose.METADATA).value() } finally { metadataBytes.fill(0) }
            val ciphertext = vault.encrypt(incidentId, key, bytes, id).value()
            db.runInTransaction {
                incidentKey(incidentId)
                if (dao.count(incidentId) >= 25 || dao.totalBytes() + ciphertext.size > 250L * 1024 * 1024) throw Rejected(Failure.TOO_LARGE)
                dao.insert(EvidenceRow(id, incidentId, ciphertext.size.toLong(), "STAGING", encryptedMetadata))
            }
            checkpoint("reserved")
            val stage = file(incidentId, id, true)
            if (!stage.createNewFile()) throw Rejected(Failure.CONFLICT)
            FileOutputStream(stage).use { it.write(ciphertext); it.fd.sync() }
            checkpoint("written")
            val target = file(incidentId, id)
            if (target.exists() || !stage.renameTo(target)) throw IOException()
            checkpoint("renamed")
            db.runInTransaction {
                val snapshot = incidents.get(incidentId).value()
                if (snapshot.events.size >= 1000) throw Rejected(Failure.TOO_LARGE)
                val now = maxOf(importedAt, snapshot.updatedAt + 1)
                incidents.update(snapshot.copy(updatedAt = now, events = snapshot.events + TimelineEvent(java.util.UUID.randomUUID().toString(), EventType.EVIDENCE_ADDED, now))).value()
                dao.finish(incidentId, id)
            }
            descriptor
        } finally { bytes.fill(0) }
    }
    @Synchronized fun list(incidentId: String): Outcome<List<EvidenceDescriptor>> = access {
        val key = incidentKey(incidentId)
        dao.ready(incidentId).map { metadata(it, key) }
    }
    @Synchronized fun original(incidentId: String, id: String): Outcome<ByteArray> = access {
        requireId(id)
        val key = incidentKey(incidentId)
        val row = dao.find(incidentId, id) ?: throw Rejected(Failure.NOT_FOUND)
        if (row.state != "READY") throw Rejected(Failure.NOT_FOUND)
        val descriptor = metadata(row, key)
        val source = file(incidentId, id)
        if (source.length() != row.storedBytes || row.storedBytes > ImageInput.MAX_BYTES + 29L) throw Rejected(Failure.CORRUPT_DATA)
        val plain = vault.decrypt(incidentId, key, source.readBytes(), id).value()
        if (plain.size != descriptor.size || ImageInput.digest(plain) != descriptor.originalSha256) {
            plain.fill(0); throw Rejected(Failure.CORRUPT_DATA)
        }
        plain
    }
    private fun metadata(row: EvidenceRow, key: ByteArray): EvidenceDescriptor {
        val bytes = vault.decrypt(row.incidentId, key, row.metadata, row.id, EvidencePurpose.METADATA).value()
        return try {
            if (bytes.size > 4096) throw Rejected(Failure.CORRUPT_DATA)
            val descriptor = ContractJson.format.decodeFromString(EvidenceDescriptor.serializer(), bytes.toString(Charsets.UTF_8))
            if (descriptor.id != row.id || descriptor.incidentId != row.incidentId) throw Rejected(Failure.CORRUPT_DATA)
            descriptor
        } finally { bytes.fill(0) }
    }
    /** Run once before accepting imports after process startup, never concurrently with another store instance. */
    @Synchronized fun reconcileStaging(): Outcome<Unit> = guarded {
        synchronized(incidents) {
        dao.staged().forEach { row ->
            for (stage in listOf(true, false)) { val file = file(row.incidentId, row.id, stage); if (file.exists() && !file.delete()) throw IOException() }
            dao.discardStage(row.id)
        }
        if (root.exists()) (root.listFiles() ?: throw IOException()).forEach { dir ->
            requireId(dir.name)
            if (dir.canonicalFile.parentFile != root.canonicalFile) throw IOException()
            (dir.listFiles() ?: throw IOException()).forEach { file ->
                val id = file.name.substringBeforeLast('.')
                requireId(id)
                if (file.extension !in listOf("bin", "stage") || file.canonicalFile.parentFile != dir.canonicalFile) throw IOException()
                if (dao.find(dir.name, id) == null && !file.delete()) throw IOException()
            }
        }
        }
    }
    private fun <T> access(block: () -> T): Outcome<T> = synchronized(incidents) { guarded {
        if (!vault.isUnlocked()) throw Rejected(Failure.VAULT_LOCKED)
        block()
    } }
    private fun <T> guarded(block: () -> T): Outcome<T> = try { Outcome.Success(block()) }
    catch (e: Rejected) { Outcome.Error(e.failure) }
    catch (_: android.database.sqlite.SQLiteFullException) { Outcome.Error(Failure.STORAGE_FULL) }
    catch (_: android.database.sqlite.SQLiteException) { Outcome.Error(Failure.IO_FAILURE) }
    catch (error: IOException) { Outcome.Error(if ((error.cause as? android.system.ErrnoException)?.errno == android.system.OsConstants.ENOSPC) Failure.STORAGE_FULL else Failure.IO_FAILURE) }
    catch (_: SecurityException) { Outcome.Error(Failure.IO_FAILURE) }
    catch (_: IllegalArgumentException) { Outcome.Error(Failure.CORRUPT_DATA) }

    companion object {
        fun removeIncident(root: File, id: String) {
            require(isIncidentId(id))
            val dir = File(root, id)
            if (!dir.exists()) return
            if (dir.canonicalFile.parentFile != root.canonicalFile) throw IOException()
            val files = dir.listFiles() ?: throw IOException()
            files.forEach { file ->
                if (file.canonicalFile.parentFile != dir.canonicalFile || !file.isFile ||
                    !file.name.matches(Regex("[0-9a-fA-F-]{36}\\.(bin|stage)")) || !file.delete()) throw IOException()
            }
            if (!dir.delete()) throw IOException()
        }
        fun removeAll(root: File) {
            if (!root.exists()) return
            (root.listFiles() ?: throw IOException()).forEach { removeIncident(root, it.name) }
            if (!root.delete()) throw IOException()
        }
    }
}
