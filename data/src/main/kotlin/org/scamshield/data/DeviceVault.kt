package org.scamshield.data

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.scamshield.core.Failure
import org.scamshield.core.Outcome
import org.scamshield.core.isIncidentId

/** One instance per process. No plaintext key cache; every operation rechecks device/session state. */
class DeviceVault(context: Context, private val elapsed: () -> Long = SystemClock::elapsedRealtime) : VaultCipher {
    private val app = context.applicationContext
    private val keyguard = app.getSystemService(KeyguardManager::class.java)
    private val marker = File(app.noBackupFilesDir, "vault-initialized-v1")
    private var unlocked = false
    private var backgroundAt: Long? = null
    private val alias = "scamshield.vault.wrap.v1"
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    /** Only call after explicit setup consent. A persisted marker prevents regeneration after key loss. */
    @Synchronized fun prepare(): Outcome<Unit> = guarded {
        if (!keyguard.isDeviceSecure) return@guarded Outcome.Error(Failure.VAULT_LOCKED)
        val ks = store()
        if (ks.containsAlias(alias)) {
            if (!marker.exists()) return@guarded Outcome.Error(Failure.KEY_UNAVAILABLE)
            return@guarded Outcome.Success(Unit)
        }
        if (marker.exists()) return@guarded Outcome.Error(Failure.KEY_UNAVAILABLE)
        // Persist before key creation: interrupted setup fails closed and requires deliberate reset.
        if (!marker.createNewFile()) return@guarded Outcome.Error(Failure.KEY_UNAVAILABLE)
        java.io.FileOutputStream(marker).use { it.write(byteArrayOf(1)); it.fd.sync() }
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= 30) spec.setUserAuthenticationParameters(60, KeyProperties.AUTH_DEVICE_CREDENTIAL)
        else {
            @Suppress("DEPRECATION")
            spec.setUserAuthenticationValidityDurationSeconds(60)
        }
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec.build()) }.generateKey()
        Outcome.Success(Unit)
    }
    @Suppress("DEPRECATION")
    fun authenticationIntent(): Intent? = if (keyguard.isDeviceSecure)
        keyguard.createConfirmDeviceCredentialIntent("Unlock local vault", "Use your device credential. No cloud recovery is available.") else null

    /** A successful activity result is insufficient: prove Keystore auth before opening the session. */
    @Synchronized fun unlock(): Outcome<Unit> = guarded {
        unlocked = false
        if (!keyguard.isDeviceSecure || keyguard.isDeviceLocked) return@guarded Outcome.Error(Failure.VAULT_LOCKED)
        val key = master() ?: return@guarded Outcome.Error(Failure.KEY_UNAVAILABLE)
        AesEnvelope.seal(key, byteArrayOf(1), AesEnvelope.aad(PROBE_ID, AesEnvelope.Purpose.AUTH_PROBE))
        unlocked = true
        backgroundAt = null
        Outcome.Success(Unit)
    }
    @Synchronized fun background() { if (backgroundAt == null) backgroundAt = elapsed() }
    @Synchronized fun foreground() { checkSession(); backgroundAt = null }
    @Synchronized fun lock() { unlocked = false; backgroundAt = null }
    @Synchronized override fun isUnlocked(): Boolean = checkSession()
    private fun checkSession(): Boolean {
        if (!keyguard.isDeviceSecure || keyguard.isDeviceLocked || backgroundAt?.let { elapsed() - it >= 60_000 } == true) unlocked = false
        return unlocked
    }
    private fun master(): SecretKey? {
        if (!marker.exists()) return null
        return store().getKey(alias, null) as? SecretKey
    }
    @Synchronized override fun createIncidentKey(id: String): Outcome<ByteArray> = access {
        if (!isIncidentId(id)) return@access Outcome.Error(Failure.INVALID_INPUT)
        val master = master() ?: return@access Outcome.Error(Failure.KEY_UNAVAILABLE)
        val raw = AesEnvelope.newDataKey()
        try { Outcome.Success(AesEnvelope.seal(master, raw, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY))) }
        finally { raw.fill(0) }
    }
    @Synchronized override fun encrypt(id: String, wrappedKey: ByteArray, plaintext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose): Outcome<ByteArray> =
        withKey(id, wrappedKey) { key -> AesEnvelope.seal(key, plaintext, AesEnvelope.aad(id,
            if (evidenceId == null) AesEnvelope.Purpose.INCIDENT_PAYLOAD else if (evidencePurpose == EvidencePurpose.METADATA) AesEnvelope.Purpose.EVIDENCE_METADATA else AesEnvelope.Purpose.EVIDENCE, evidenceId ?: id)) }
    @Synchronized override fun decrypt(id: String, wrappedKey: ByteArray, ciphertext: ByteArray, evidenceId: String?, evidencePurpose: EvidencePurpose): Outcome<ByteArray> =
        withKey(id, wrappedKey) { key -> AesEnvelope.open(key, ciphertext, AesEnvelope.aad(id,
            if (evidenceId == null) AesEnvelope.Purpose.INCIDENT_PAYLOAD else if (evidencePurpose == EvidencePurpose.METADATA) AesEnvelope.Purpose.EVIDENCE_METADATA else AesEnvelope.Purpose.EVIDENCE, evidenceId ?: id)) }
    private fun withKey(id: String, wrapped: ByteArray, operation: (SecretKey) -> ByteArray): Outcome<ByteArray> = access {
        if (!isIncidentId(id)) return@access Outcome.Error(Failure.INVALID_INPUT)
        val master = master() ?: return@access Outcome.Error(Failure.KEY_UNAVAILABLE)
        if (wrapped.size != 61) return@access Outcome.Error(Failure.CORRUPT_DATA)
        val raw = AesEnvelope.open(master, wrapped, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY))
        try {
            if (raw.size != 32) Outcome.Error(Failure.CORRUPT_DATA)
            else Outcome.Success(operation(SecretKeySpec(raw, "AES")))
        } finally { raw.fill(0) }
    }
    /** Explicit destructive reset only. Remove the marker only AFTER all dependent storage was removed. */
    @Synchronized override fun destroyKey(): Outcome<Unit> = guarded { lock(); store().deleteEntry(alias); Outcome.Success(Unit) }
    @Synchronized override fun finishResetAfterDataDeletion(): Outcome<Unit> = guarded {
        if (store().containsAlias(alias)) return@guarded Outcome.Error(Failure.CONFLICT)
        if (marker.exists() && !marker.delete()) Outcome.Error(Failure.IO_FAILURE) else Outcome.Success(Unit)
    }
    private fun <T> access(block: () -> Outcome<T>): Outcome<T> = guarded {
        if (!checkSession()) Outcome.Error(Failure.VAULT_LOCKED) else block()
    }
    private fun <T> guarded(block: () -> Outcome<T>): Outcome<T> = try { block() }
    catch (_: UserNotAuthenticatedException) { lock(); Outcome.Error(Failure.VAULT_LOCKED) }
    catch (_: KeyPermanentlyInvalidatedException) { lock(); Outcome.Error(Failure.KEY_UNAVAILABLE) }
    catch (_: AEADBadTagException) { Outcome.Error(Failure.CORRUPT_DATA) }
    catch (_: GeneralSecurityException) { lock(); Outcome.Error(Failure.KEY_UNAVAILABLE) }
    catch (_: IllegalArgumentException) { Outcome.Error(Failure.CORRUPT_DATA) }
    catch (_: SecurityException) { lock(); Outcome.Error(Failure.KEY_UNAVAILABLE) }
    catch (_: IOException) { Outcome.Error(Failure.IO_FAILURE) }
    catch (_: java.security.ProviderException) { lock(); Outcome.Error(Failure.KEY_UNAVAILABLE) }
    companion object { private const val PROBE_ID = "00000000-0000-0000-0000-000000000000" }
}
