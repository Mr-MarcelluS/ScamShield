package org.scamshield.data

import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.scamshield.core.*
import java.io.*
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

class EvidenceStoreTest {
    private lateinit var db: IncidentDatabase
    private lateinit var root: File
    private lateinit var vault: EvidenceCipher
    private lateinit var repo: EncryptedIncidentRepository
    private lateinit var store: EvidenceStore
    private lateinit var incident: IncidentSnapshot
    private fun <T> Outcome<T>.ok(): T { assertTrue(toString(), this is Outcome.Success); return (this as Outcome.Success).value }
    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.CYAN)
        return ByteArrayOutputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out); bitmap.recycle(); out.toByteArray() }
    }
    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, IncidentDatabase::class.java).build()
        root = File(context.noBackupFilesDir, "synthetic-evidence-${UUID.randomUUID()}")
        vault = EvidenceCipher()
        repo = EncryptedIncidentRepository(db, vault, { EvidenceStore.removeIncident(root, it) }, { EvidenceStore.removeAll(root) })
        store = EvidenceStore(db, vault, repo, root)
        incident = IncidentSnapshot(UUID.randomUUID().toString(), "PRIVATE_TITLE", 1, 1, text = "PRIVATE_MESSAGE", notes = "PRIVATE_NOTES", officialReference = "PRIVATE_REFERENCE")
        repo.create(CreateIncidentCommand(incident)).ok()
    }
    @After fun cleanup() { db.close(); root.deleteRecursively() }
    @Test fun immutableOriginalRoundTripDigestAndOwnership() {
        val bytes = png(); val image = ImageInput.validate(bytes, "image/png").ok(); val id = UUID.randomUUID().toString()
        val descriptor = store.save(incident.id, id, image, 2).ok()
        assertEquals(ImageInput.digest(bytes), descriptor.originalSha256)
        assertArrayEquals(bytes, store.original(incident.id, id).ok())
        assertFalse(File(root, "${incident.id}/$id.bin").readBytes().contentEquals(bytes))
        assertEquals(descriptor, store.save(incident.id, id, image, 3).ok())
        assertEquals(1, store.list(incident.id).ok().size)
        val other = incident.copy(id = UUID.randomUUID().toString()); repo.create(CreateIncidentCommand(other)).ok()
        assertEquals(Outcome.Error(Failure.NOT_FOUND), store.original(other.id, id))
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), store.original(incident.id, "../../other"))
        assertEquals(EventType.EVIDENCE_ADDED, repo.get(incident.id).ok().events.single().type)
        image.close()
    }
    @Test fun interruptedImportsAreHiddenAndReconciledAtEveryStage() {
        for (point in listOf("reserved", "written", "renamed")) {
            val broken = EvidenceStore(db, vault, repo, root) { if (it == point) throw IOException("synthetic interruption") }
            val image = ImageInput.validate(png()).ok()
            assertEquals(Outcome.Error(Failure.IO_FAILURE), broken.save(incident.id, UUID.randomUUID().toString(), image, 2))
            assertTrue(store.list(incident.id).ok().isEmpty())
            store.reconcileStaging().ok(); store.reconcileStaging().ok()
            assertTrue(db.evidence().staged().isEmpty())
            assertTrue(root.walkTopDown().filter { it.isFile }.none())
            image.close()
        }
    }
    @Test fun itemAndTotalBudgetsRefuseWithoutChangingExistingEvidence() {
        val image = ImageInput.validate(png()).ok()
        repeat(25) { store.save(incident.id, UUID.randomUUID().toString(), image, it + 2L).ok() }
        assertEquals(Outcome.Error(Failure.TOO_LARGE), store.save(incident.id, UUID.randomUUID().toString(), image, 30))
        assertEquals(25, store.list(incident.id).ok().size)
        val other = incident.copy(id = UUID.randomUUID().toString()); repo.create(CreateIncidentCommand(other)).ok()
        db.evidence().insert(EvidenceRow(UUID.randomUUID().toString(), other.id, 250L*1024*1024, "STAGING", byteArrayOf()))
        assertEquals(Outcome.Error(Failure.TOO_LARGE), store.save(other.id, UUID.randomUUID().toString(), image, 31))
        image.close()
    }
    @Test fun tamperingLockedAccessAndIncidentDeletionFailClosed() {
        val image = ImageInput.validate(png()).ok(); val id = UUID.randomUUID().toString()
        store.save(incident.id, id, image, 2).ok()
        val file = File(root, "${incident.id}/$id.bin"); val bytes = file.readBytes(); bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte(); file.writeBytes(bytes)
        assertEquals(Outcome.Error(Failure.CORRUPT_DATA), store.original(incident.id, id))
        vault.open = false; assertEquals(Outcome.Error(Failure.VAULT_LOCKED), store.list(incident.id)); vault.open = true
        repo.delete(incident.id).ok()
        assertFalse(file.exists()); assertTrue(db.evidence().ready(incident.id).isEmpty())
        image.close()
    }
    @Test fun decompressionBoundsForeignKeysAndStorageFullFailClosed() {
        val bomb = png()
        java.nio.ByteBuffer.wrap(bomb, 16, 8).putInt(10000).putInt(10000)
        val crc = java.util.zip.CRC32().apply { update(bomb, 12, 17) }
        java.nio.ByteBuffer.wrap(bomb, 29, 4).putInt(crc.value.toInt())
        assertEquals(Outcome.Error(Failure.TOO_LARGE), ImageInput.validate(bomb))
        assertThrows(android.database.sqlite.SQLiteConstraintException::class.java) {
            db.evidence().insert(EvidenceRow(UUID.randomUUID().toString(), UUID.randomUUID().toString(), 1, "STAGING", byteArrayOf()))
        }
        val broken = EvidenceStore(db, vault, repo, root) {
            throw IOException(android.system.ErrnoException("synthetic", android.system.OsConstants.ENOSPC))
        }
        val image = ImageInput.validate(png()).ok()
        assertEquals(Outcome.Error(Failure.STORAGE_FULL), broken.save(incident.id, UUID.randomUUID().toString(), image, 2))
        assertTrue(store.list(incident.id).ok().isEmpty())
        store.reconcileStaging().ok(); image.close()
    }
    @Test fun reviewedExportContainsOnlyRedactedSummaryAndSelectedOriginal() {
        val image = ImageInput.validate(png()).ok()
        val selected = UUID.randomUUID().toString(); val omitted = UUID.randomUUID().toString()
        store.save(incident.id, selected, image, 2).ok(); store.save(incident.id, omitted, image, 3).ok()
        val defaultText = ReviewedExporter.defaultSummary(repo.get(incident.id).ok())
        listOf("PRIVATE_TITLE", "PRIVATE_MESSAGE", "PRIVATE_NOTES", "PRIVATE_REFERENCE").forEach { assertFalse(defaultText.contains(it)) }
        val exportRoot = File(root.parentFile, "synthetic-exports-${UUID.randomUUID()}")
        try {
            val exporter = ReviewedExporter(repo, store, vault, exportRoot)
            val prepared = exporter.prepare(incident.id, "Reviewed REDACTED summary", setOf(selected), 4).ok()
            val content = mutableMapOf<String, ByteArray>()
            java.util.zip.ZipInputStream(prepared.archive.inputStream()).use { zip ->
                while (true) { val entry = zip.nextEntry ?: break; content[entry.name] = zip.readBytes(); zip.closeEntry() }
            }
            assertEquals(setOf("summary.txt", "manifest.json", "evidence_$selected.png"), content.keys)
            assertEquals("Reviewed REDACTED summary", content.getValue("summary.txt").toString(Charsets.UTF_8))
            val manifest = ContractJson.format.decodeFromString(ExportManifest.serializer(), content.getValue("manifest.json").toString(Charsets.UTF_8))
            assertEquals(ImageInput.digest(content.getValue("summary.txt")), manifest.summary.sha256)
            assertEquals(ImageInput.digest(content.getValue("evidence_$selected.png")), manifest.evidence.single().sha256)
            assertFalse(content.getValue("manifest.json").toString(Charsets.UTF_8).contains("wrappedKey"))
            assertFalse(content.getValue("manifest.json").toString(Charsets.UTF_8).contains(exportRoot.absolutePath))
            // Dedicated synthetic artifact for host-side JSON Schema/ZIP verification, never a user-data dump.
            prepared.archive.copyTo(File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "synthetic-export.zip"), overwrite = true)
            assertEquals(Outcome.Error(Failure.INVALID_INPUT), exporter.prepare(incident.id, "summary", setOf("../../private"), 4))
            assertEquals(Outcome.Error(Failure.NOT_FOUND), exporter.prepare(incident.id, "summary", setOf(UUID.randomUUID().toString()), 4))
            val count = exportRoot.listFiles()!!.size
            assertEquals(Outcome.Error(Failure.CANCELLED), exporter.prepare(incident.id, "summary", emptySet(), 4) { true })
            assertEquals(count, exportRoot.listFiles()!!.size)
            vault.open = false
            assertEquals(Outcome.Error(Failure.VAULT_LOCKED), exporter.prepare(incident.id, "summary", emptySet(), 4))
        } finally { exportRoot.deleteRecursively(); image.close() }
    }
    @Test fun rejectsWrongMimeMalformedOversizeAndRefusedProvider() {
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), ImageInput.validate(png(), "image/jpeg"))
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), ImageInput.validate(byteArrayOf(1,2,3)))
        assertEquals(Outcome.Error(Failure.TOO_LARGE), ImageInput.read(ByteArrayInputStream(ByteArray(ImageInput.MAX_BYTES + 1))))
        assertEquals(Outcome.Error(Failure.IO_FAILURE), ImageInput.read(object : InputStream() { override fun read(): Int = throw IOException("revoked synthetic provider") }))
        assertEquals(Outcome.Error(Failure.INVALID_INPUT), ImageInput.fromUri(InstrumentationRegistry.getInstrumentation().targetContext, android.net.Uri.parse("file:///private")))
    }
    private class EvidenceCipher : VaultCipher {
        var open = true
        private val master = SecretKeySpec(AesEnvelope.newDataKey(), "AES")
        override fun isUnlocked() = open
        override fun createIncidentKey(id: String): Outcome<ByteArray> = Outcome.Success(AesEnvelope.seal(master, AesEnvelope.newDataKey(), AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY)))
        private fun crypt(id: String, wrapped: ByteArray, bytes: ByteArray, decrypt: Boolean, evidenceId: String?, purpose: EvidencePurpose): Outcome<ByteArray> = try {
            val raw = AesEnvelope.open(master, wrapped, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY))
            val key = SecretKeySpec(raw, "AES"); raw.fill(0)
            val aad = AesEnvelope.aad(id, if (evidenceId == null) AesEnvelope.Purpose.INCIDENT_PAYLOAD else if (purpose == EvidencePurpose.METADATA) AesEnvelope.Purpose.EVIDENCE_METADATA else AesEnvelope.Purpose.EVIDENCE, evidenceId ?: id)
            Outcome.Success(if (decrypt) AesEnvelope.open(key, bytes, aad) else AesEnvelope.seal(key, bytes, aad))
        } catch (_: Exception) { Outcome.Error(Failure.CORRUPT_DATA) }
        override fun encrypt(id: String, wrappedKey: ByteArray, plaintext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose) = crypt(id, wrappedKey, plaintext, false, evidenceId, evidencePurpose)
        override fun decrypt(id: String, wrappedKey: ByteArray, ciphertext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose) = crypt(id, wrappedKey, ciphertext, true, evidenceId, evidencePurpose)
        override fun destroyKey(): Outcome<Unit> { open = false; return Outcome.Success(Unit) }
        override fun finishResetAfterDataDeletion(): Outcome<Unit> = Outcome.Success(Unit)
    }
}
