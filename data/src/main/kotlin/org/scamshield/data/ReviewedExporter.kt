package org.scamshield.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import org.scamshield.core.*

@Serializable
data class ExportFile(val id: String, val filename: String, val sha256: String, val mime: String, val bytes: Int, val kind: String)
@Serializable
data class ExportManifest(val schemaVersion: Int = 1, val incidentId: String, val exportedAt: String, val warning: String,
    val assessmentVersions: List<String>, val summary: ExportFile, val evidence: List<ExportFile>)
data class ExportPreview(val token: String, val summaryText: String, val manifest: ExportManifest, val archive: File)

/** One-way export only. Plaintext exists solely in an explicitly prepared, private temporary archive. */
class ReviewedExporter(private val incidents: EncryptedIncidentRepository, private val evidence: EvidenceStore,
    private val vault: VaultCipher, private val root: File) {
    private class Rejected(val failure: Failure) : RuntimeException()
    private fun <T> Outcome<T>.value(): T = when(this) { is Outcome.Success -> value; is Outcome.Error -> throw Rejected(failure) }
    fun prepare(incidentId: String, summary: String, selected: Set<String>, at: Long, cancelled: () -> Boolean = { false }): Outcome<ExportPreview> = synchronized(incidents) {
        var directory: File? = null
        try {
            if (!vault.isUnlocked()) throw Rejected(Failure.VAULT_LOCKED)
            if (summary.isBlank() || summary.length > 100_000 || selected.size > 25 || selected.any { !isIncidentId(it) } || at < 0)
                throw Rejected(Failure.INVALID_INPUT)
            var index = 0
            while (index < summary.length) {
                val c = summary[index++]
                if (c.isHighSurrogate()) { if (index == summary.length || !summary[index++].isLowSurrogate()) throw Rejected(Failure.INVALID_INPUT) }
                else if (c.isLowSurrogate()) throw Rejected(Failure.INVALID_INPUT)
            }
            val snapshot = incidents.get(incidentId).value()
            val available = evidence.list(incidentId).value().associateBy { it.id }
            if (!available.keys.containsAll(selected)) throw Rejected(Failure.NOT_FOUND)
            val token = UUID.randomUUID().toString()
            directory = File(root, token)
            if (!directory.mkdirs()) throw IOException()
            val partial = File(directory, "bundle.part")
            val summaryBytes = summary.toByteArray(Charsets.UTF_8)
            val summaryFile = ExportFile(token, "summary.txt", ImageInput.digest(summaryBytes), "text/plain", summaryBytes.size, "derived")
            val files = mutableListOf<ExportFile>()
            lateinit var manifest: ExportManifest
            FileOutputStream(partial).use { output ->
                ZipOutputStream(output).use { zip ->
                    fun entry(name: String, bytes: ByteArray) {
                        if (cancelled()) throw Rejected(Failure.CANCELLED)
                        zip.putNextEntry(ZipEntry(name).apply { time = 0 })
                        var offset = 0
                        while (offset < bytes.size) {
                            if (cancelled()) throw Rejected(Failure.CANCELLED)
                            val count = minOf(8192, bytes.size - offset)
                            zip.write(bytes, offset, count); offset += count
                        }
                        zip.closeEntry()
                    }
                    try { entry("summary.txt", summaryBytes) } finally { summaryBytes.fill(0) }
                    selected.sorted().forEach { id ->
                        val descriptor = available.getValue(id)
                        val bytes = evidence.original(incidentId, id).value()
                        try {
                            val filename = "evidence_${id}.${if (descriptor.mime == "image/png") "png" else "jpg"}"
                            files += ExportFile(id, filename, ImageInput.digest(bytes), descriptor.mime, bytes.size, "original")
                            entry(filename, bytes)
                        } finally { bytes.fill(0) }
                    }
                    manifest = ExportManifest(incidentId = incidentId, exportedAt = Instant.ofEpochMilli(at).toString(),
                        warning = WARNING, assessmentVersions = listOfNotNull(snapshot.assessment?.rulesVersion), summary = summaryFile, evidence = files)
                    val manifestBytes = ContractJson.format.encodeToString(ExportManifest.serializer(), manifest).toByteArray(Charsets.UTF_8)
                    try { entry("manifest.json", manifestBytes) } finally { manifestBytes.fill(0) }
                    zip.finish(); zip.flush(); output.fd.sync()
                }
            }
            if (cancelled() || !vault.isUnlocked()) throw Rejected(Failure.CANCELLED)
            val archive = File(directory, "bundle.zip")
            if (!partial.renameTo(archive)) throw IOException()
            Outcome.Success(ExportPreview(token, summary, manifest, archive))
        } catch (error: Rejected) { directory?.deleteRecursively(); Outcome.Error(error.failure) }
        catch (error: IOException) { directory?.deleteRecursively(); Outcome.Error(if ((error.cause as? android.system.ErrnoException)?.errno == android.system.OsConstants.ENOSPC) Failure.STORAGE_FULL else Failure.IO_FAILURE) }
        catch (_: IllegalArgumentException) { directory?.deleteRecursively(); Outcome.Error(Failure.INVALID_INPUT) }
    }
    companion object {
        const val WARNING = "User-prepared one-way export, not a backup or official case record. Original images are unredacted and may contain secrets/metadata. Times are user/app recorded; hashes do not prove authenticity. Recipient copies or already-open files cannot be recalled."
        fun defaultSummary(snapshot: IncidentSnapshot): String = "ScamShield local review summary\nConcern: ${snapshot.assessment?.band ?: Band.UNASSESSED}\nCoverage: ${snapshot.assessment?.coverage ?: Coverage.UNSUPPORTED}\nThis does not confirm safety or authenticate a sender.\n\nNo message, title, notes, references or originals are included by default. Edit this text before exporting."
    }
}
