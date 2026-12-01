package org.scamshield.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.scamshield.core.*
import java.io.IOException
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

class IncidentRepositoryTest {
    private lateinit var db: IncidentDatabase
    private lateinit var vault: TestCipher
    private lateinit var repo: EncryptedIncidentRepository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, IncidentDatabase::class.java).build()
        vault = TestCipher()
        repo = EncryptedIncidentRepository(db, vault)
    }
    @After fun close() { db.close() }
    private fun snapshot() = IncidentSnapshot(UUID.randomUUID().toString(), "synthetic private title", 1, 1,
        text = "synthetic private message", notes = "synthetic private note")
    private fun <T> Outcome<T>.ok(): T { assertTrue(toString(), this is Outcome.Success); return (this as Outcome.Success).value }
    @Test fun encryptedRoundTripAndIdempotentCreate() {
        val s = snapshot()
        assertEquals(s, repo.create(CreateIncidentCommand(s)).ok())
        assertEquals(s, repo.create(CreateIncidentCommand(s)).ok())
        assertEquals(1, repo.list().ok().incidents.size)
        val row = db.incidents().find(s.id)!!
        assertFalse(String(row.payload).contains("synthetic"))
        assertEquals(s, repo.get(s.id).ok())
        assertEquals(Outcome.Error(Failure.CONFLICT), repo.create(CreateIncidentCommand(s.copy(title = "different"))))
    }
    @Test fun updateAddsExposureTimelineAndOriginalCreateRemainsIdempotent() {
        val s = snapshot(); repo.create(CreateIncidentCommand(s)).ok()
        val updated = repo.update(s.copy(updatedAt = 2, exposure = ExposureAnswers(paid = Answer.YES))).ok()
        assertEquals(EventType.EXPOSURE_CHANGED, updated.events.single().type)
        assertEquals(updated, repo.create(CreateIncidentCommand(s)).ok())
        assertEquals(Outcome.Error(Failure.CONFLICT), repo.update(s.copy(updatedAt = 3)))
        assertEquals(Outcome.Error(Failure.CONFLICT), repo.update(updated))
    }
    @Test fun archiveReopenAndReferencePreserveOriginalAssessmentAndHistory() {
        val s = snapshot(); repo.create(CreateIncidentCommand(s)).ok()
        assertEquals(Outcome.Error(Failure.CONFLICT), repo.update(s.copy(text = "rewritten original", updatedAt = 2)))
        val archived = repo.update(s.copy(status = IncidentStatus.ARCHIVED, updatedAt = 2, officialReference = "USER-REPORTED-SYNTHETIC")).ok()
        assertEquals(IncidentStatus.ARCHIVED, repo.get(s.id).ok().status)
        val reopened = repo.update(archived.copy(status = IncidentStatus.OPEN, updatedAt = 3)).ok()
        assertEquals(s.text, reopened.text)
        assertEquals("USER-REPORTED-SYNTHETIC", reopened.officialReference)
        assertEquals(IncidentStatus.OPEN, reopened.status)
    }
    @Test fun lockedAndCrossIncidentReadsFailClosed() {
        val a = snapshot(); val b = snapshot()
        repo.create(CreateIncidentCommand(a)).ok(); repo.create(CreateIncidentCommand(b)).ok()
        val ar = db.incidents().find(a.id)!!; val br = db.incidents().find(b.id)!!
        db.incidents().update(ar.copy(payload = br.payload))
        assertEquals(Outcome.Error(Failure.CORRUPT_DATA), repo.get(a.id))
        vault.open = false
        assertEquals(Outcome.Error(Failure.VAULT_LOCKED), repo.get(b.id))
        assertEquals(Outcome.Error(Failure.VAULT_LOCKED), repo.list())
        assertEquals(Outcome.Error(Failure.VAULT_LOCKED), repo.delete(b.id))
    }
    @Test fun interruptedDeletionRevokesBeforeCleanupAndRecoversIdempotently() {
        val s = snapshot(); repo.create(CreateIncidentCommand(s)).ok()
        val interrupted = EncryptedIncidentRepository(db, vault, removeIncidentFiles = { throw IOException("synthetic") })
        assertEquals(Outcome.Error(Failure.IO_FAILURE), interrupted.delete(s.id))
        assertNull(db.incidents().find(s.id)!!.wrappedKey)
        assertEquals(Outcome.Error(Failure.NOT_FOUND), repo.get(s.id))
        assertTrue(repo.list().ok().incidents.isEmpty())
        repo.reconcileDeletions().ok(); repo.reconcileDeletions().ok(); repo.delete(s.id).ok()
        assertNull(db.incidents().find(s.id))
    }
    @Test fun deleteAllDestroysKeyBeforeFilesAndOnlyResetsAfterSuccessfulCleanup() {
        val s = snapshot(); repo.create(CreateIncidentCommand(s)).ok()
        val interrupted = EncryptedIncidentRepository(db, vault, removeAllFiles = {
            assertTrue(vault.destroyed); throw IOException("synthetic")
        })
        assertEquals(Outcome.Error(Failure.IO_FAILURE), interrupted.deleteAllConfirmed())
        assertFalse(vault.reset)
        repo.deleteAllConfirmed().ok()
        assertTrue(vault.reset)
        assertNull(db.incidents().find(s.id))
    }
    @Test fun paginationValidatesCursorAndVisitsEveryRowOnce() {
        val expected = (1..5).map { snapshot() }.onEach { repo.create(CreateIncidentCommand(it)).ok() }.map { it.id }.toSet()
        val actual = mutableListOf<String>(); var cursor: String? = null
        do { val page = repo.list(cursor, 2).ok(); actual += page.incidents.map { it.id }; cursor = page.nextCursor } while (cursor != null)
        assertEquals(expected, actual.toSet()); assertEquals(5, actual.size)
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), repo.list("not-a-cursor"))
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), repo.list(limit = 0))
    }
    /** Actual AES crypto with a test-only wrapping key; never used by application code. */
    private class TestCipher : VaultCipher {
        var open = true; var destroyed = false; var reset = false
        private val master = SecretKeySpec(AesEnvelope.newDataKey(), "AES")
        override fun isUnlocked() = open
        override fun createIncidentKey(id: String): Outcome<ByteArray> = Outcome.Success(AesEnvelope.seal(master, AesEnvelope.newDataKey(), AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY)))
        private fun crypt(id: String, wrapped: ByteArray, bytes: ByteArray, decrypt: Boolean): Outcome<ByteArray> = try {
            val raw = AesEnvelope.open(master, wrapped, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY))
            val key = SecretKeySpec(raw, "AES"); raw.fill(0)
            val aad = AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_PAYLOAD)
            Outcome.Success(if (decrypt) AesEnvelope.open(key, bytes, aad) else AesEnvelope.seal(key, bytes, aad))
        } catch (_: Exception) { Outcome.Error(Failure.CORRUPT_DATA) }
        override fun encrypt(id: String, wrappedKey: ByteArray, plaintext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose) = crypt(id, wrappedKey, plaintext, false)
        override fun decrypt(id: String, wrappedKey: ByteArray, ciphertext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose) = crypt(id, wrappedKey, ciphertext, true)
        override fun destroyKey(): Outcome<Unit> { destroyed = true; open = false; return Outcome.Success(Unit) }
        override fun finishResetAfterDataDeletion(): Outcome<Unit> { reset = true; return Outcome.Success(Unit) }
    }
}
