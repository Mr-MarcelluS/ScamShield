package org.scamshield.data

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.scamshield.core.isIncidentId

/** Versioned authenticated envelope. Caller owns plaintext buffers and their lifetime. */
internal object AesEnvelope {
    const val MAX_PLAINTEXT = 10 * 1024 * 1024
    private const val VERSION: Byte = 1
    private const val NONCE_SIZE = 12
    private const val TAG_BYTES = 16
    enum class Purpose { INCIDENT_KEY, INCIDENT_PAYLOAD, EVIDENCE, EVIDENCE_METADATA, AUTH_PROBE }
    fun aad(incidentId: String, purpose: Purpose, objectId: String = incidentId): ByteArray {
        require(isIncidentId(incidentId) && isIncidentId(objectId))
        return "ScamShield|1|${purpose.name}|${incidentId.lowercase()}|${objectId.lowercase()}".toByteArray(Charsets.UTF_8)
    }
    fun seal(key: SecretKey, plaintext: ByteArray, aad: ByteArray): ByteArray {
        require(plaintext.size <= MAX_PLAINTEXT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        // Keystore requires provider-generated IVs when randomized encryption is required.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val nonce = cipher.iv
        require(nonce.size == NONCE_SIZE)
        cipher.updateAAD(aad)
        return byteArrayOf(VERSION) + nonce + cipher.doFinal(plaintext)
    }
    fun open(key: SecretKey, envelope: ByteArray, aad: ByteArray): ByteArray {
        require(envelope.size in (1 + NONCE_SIZE + TAG_BYTES)..(1 + NONCE_SIZE + TAG_BYTES + MAX_PLAINTEXT))
        require(envelope[0] == VERSION)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, envelope.copyOfRange(1, 1 + NONCE_SIZE)))
        cipher.updateAAD(aad)
        return cipher.doFinal(envelope, 1 + NONCE_SIZE, envelope.size - 1 - NONCE_SIZE)
    }
    fun newDataKey(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }
}
