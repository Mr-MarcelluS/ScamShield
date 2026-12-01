package org.scamshield.data

import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteException
import kotlinx.serialization.Serializable
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Callable
import org.scamshield.core.*

@Serializable
private data class StoredIncident(val schemaVersion: Int = 1, val originalDigest: String, val snapshot: IncidentSnapshot) {
    init { require(schemaVersion == 1 && originalDigest.matches(Regex("[0-9a-f]{64}"))) }
}

/** Blocking repository: invoke on Dispatchers.IO. Sensitive fields exist only inside encrypted payloads. */
class EncryptedIncidentRepository(
    private val database: IncidentDatabase,
    private val vault: VaultCipher,
    private val removeIncidentFiles: (String) -> Unit = {},
    private val removeAllFiles: () -> Unit = {}
) : IncidentRepository {
    private val dao get() = database.incidents()
    private class Rejected(val failure: Failure) : RuntimeException()
    private fun <T> Outcome<T>.value(): T = when (this) {
        is Outcome.Success -> value
        is Outcome.Error -> throw Rejected(failure)
    }
    private fun digest(snapshot: IncidentSnapshot): String = MessageDigest.getInstance("SHA-256")
        .digest(ContractJson.format.encodeToString(IncidentSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    private fun encode(stored: StoredIncident, wrappedKey: ByteArray): ByteArray {
        val bytes = ContractJson.format.encodeToString(StoredIncident.serializer(), stored).toByteArray(Charsets.UTF_8)
        return try {
            if (bytes.size > 2_000_000) throw Rejected(Failure.TOO_LARGE)
            vault.encrypt(stored.snapshot.id, wrappedKey, bytes).value()
        } finally { bytes.fill(0) }
    }
    private fun decode(row: IncidentRow): StoredIncident {
        if (row.payloadVersion != 1) throw Rejected(Failure.UNSUPPORTED_VERSION)
        if (row.deleting) throw Rejected(Failure.NOT_FOUND)
        val key = row.wrappedKey ?: throw Rejected(Failure.KEY_UNAVAILABLE)
        val bytes = vault.decrypt(row.id, key, row.payload).value()
        return try {
            if (bytes.size > 2_000_000) throw Rejected(Failure.CORRUPT_DATA)
            val stored = ContractJson.format.decodeFromString(StoredIncident.serializer(), bytes.toString(Charsets.UTF_8))
            val s = stored.snapshot
            if (s.id != row.id || s.createdAt != row.createdAt || s.updatedAt != row.updatedAt || s.status.name != row.status)
                throw Rejected(Failure.CORRUPT_DATA)
            stored
        } finally { bytes.fill(0) }
    }
    @Synchronized override fun create(command: CreateIncidentCommand): Outcome<IncidentSnapshot> = access {
        database.runInTransaction(Callable {
            val snapshot = command.snapshot
            val fingerprint = digest(snapshot)
            val existing = dao.find(snapshot.id)
            if (existing != null) {
                if (existing.deleting) throw Rejected(Failure.CONFLICT)
                val stored = decode(existing)
                if (stored.originalDigest != fingerprint) throw Rejected(Failure.CONFLICT)
                stored.snapshot
            } else {
                val key = vault.createIncidentKey(snapshot.id).value()
                val payload = encode(StoredIncident(originalDigest = fingerprint, snapshot = snapshot), key)
                dao.insert(IncidentRow(snapshot.id, snapshot.createdAt, snapshot.updatedAt, snapshot.status.name, payload, key))
                snapshot
            }
        })
    }
    @Synchronized override fun get(id: String): Outcome<IncidentSnapshot> = access {
        requireId(id)
        decode(dao.find(id) ?: throw Rejected(Failure.NOT_FOUND)).snapshot
    }
    @Synchronized override fun list(cursor: String?, limit: Int): Outcome<IncidentPage> = access {
        if (limit !in 1..100) throw Rejected(Failure.INVALID_INPUT)
        var time = -1L
        var after = ""
        if (cursor != null) {
            if (cursor.length > 60) throw Rejected(Failure.INVALID_INPUT)
            val pieces = cursor.split(':')
            if (pieces.size != 2) throw Rejected(Failure.INVALID_INPUT)
            time = pieces[0].toLongOrNull() ?: throw Rejected(Failure.INVALID_INPUT)
            after = pieces[1]; requireId(after)
            if (time < 0) throw Rejected(Failure.INVALID_INPUT)
        }
        val rows = dao.page(time, after, limit + 1)
        val selected = rows.take(limit)
        val next = if (rows.size > limit) selected.last().let { "${it.createdAt}:${it.id}" } else null
        IncidentPage(selected.map { decode(it).snapshot }, next)
    }
    @Synchronized override fun update(snapshot: IncidentSnapshot): Outcome<IncidentSnapshot> = access {
        database.runInTransaction(Callable {
            val row = dao.find(snapshot.id) ?: throw Rejected(Failure.NOT_FOUND)
            val previous = decode(row)
            if (snapshot.text != previous.snapshot.text || snapshot.assessment != previous.snapshot.assessment || snapshot.contentSource != previous.snapshot.contentSource)
                throw Rejected(Failure.CONFLICT)
            if (snapshot.createdAt != previous.snapshot.createdAt || snapshot.updatedAt <= previous.snapshot.updatedAt)
                throw Rejected(Failure.CONFLICT)
            if (snapshot.events.take(previous.snapshot.events.size) != previous.snapshot.events) throw Rejected(Failure.CONFLICT)
            val next = if (snapshot.exposure != previous.snapshot.exposure) {
                if (snapshot.events.size >= 1000) throw Rejected(Failure.TOO_LARGE)
                snapshot.copy(events = snapshot.events + TimelineEvent(java.util.UUID.randomUUID().toString(), EventType.EXPOSURE_CHANGED, snapshot.updatedAt))
            } else snapshot
            val key = row.wrappedKey ?: throw Rejected(Failure.KEY_UNAVAILABLE)
            dao.update(row.copy(updatedAt = snapshot.updatedAt, status = next.status.name,
                payload = encode(previous.copy(snapshot = next), key)))
            next
        })
    }
    @Synchronized override fun delete(id: String): Outcome<Unit> = access {
        requireId(id)
        // Commit key revocation first. Cleanup failure leaves an invisible, retryable tombstone.
        database.runInTransaction { dao.revoke(id) }
        removeIncidentFiles(id)
        dao.finishDeletion(id)
    }
    @Synchronized fun reconcileDeletions(): Outcome<Unit> = guarded {
        dao.pendingDeletion().forEach { id -> requireId(id); removeIncidentFiles(id); dao.finishDeletion(id) }
    }
    /** Caller must obtain explicit destructive confirmation; key loss is not a reason to reset automatically. */
    @Synchronized fun deleteAllConfirmed(): Outcome<Unit> = guarded {
        vault.destroyKey().value()
        removeAllFiles()
        database.runInTransaction { dao.deleteAll() }
        vault.finishResetAfterDataDeletion().value()
    }
    private fun requireId(id: String) { if (!isIncidentId(id)) throw Rejected(Failure.INVALID_INPUT) }
    private fun <T> access(block: () -> T): Outcome<T> = guarded {
        if (!vault.isUnlocked()) throw Rejected(Failure.VAULT_LOCKED)
        block()
    }
    private fun <T> guarded(block: () -> T): Outcome<T> = try { Outcome.Success(block()) }
    catch (error: Rejected) { Outcome.Error(error.failure) }
    catch (_: SQLiteFullException) { Outcome.Error(Failure.STORAGE_FULL) }
    catch (_: SQLiteException) { Outcome.Error(Failure.IO_FAILURE) }
    catch (_: IOException) { Outcome.Error(Failure.IO_FAILURE) }
    catch (_: IllegalArgumentException) { Outcome.Error(Failure.CORRUPT_DATA) }
}
