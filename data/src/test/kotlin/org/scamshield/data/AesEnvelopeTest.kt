package org.scamshield.data

import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.*
import org.junit.Test

class AesEnvelopeTest {
    private val id = "00000000-0000-0000-0000-000000000001"
    private val other = "00000000-0000-0000-0000-000000000002"
    private val key = SecretKeySpec(AesEnvelope.newDataKey(), "AES")
    private val aad = AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_PAYLOAD)
    private fun fails(block: () -> Unit) { try { block(); fail("Expected rejection") } catch (_: java.security.GeneralSecurityException) {} catch (_: IllegalArgumentException) {} }
    @Test fun roundTripAndRandomNonces() {
        val plain = "synthetic private canary".toByteArray()
        val first = AesEnvelope.seal(key, plain, aad)
        val second = AesEnvelope.seal(key, plain, aad)
        assertFalse(first.contentEquals(second))
        assertArrayEquals(plain, AesEnvelope.open(key, first, aad))
        assertFalse(String(first).contains(String(plain)))
    }
    @Test fun tamperEveryByteFails() {
        val encrypted = AesEnvelope.seal(key, byteArrayOf(1, 2, 3), aad)
        encrypted.indices.forEach { index ->
            val mutated = encrypted.copyOf(); mutated[index] = (mutated[index].toInt() xor 1).toByte()
            fails { AesEnvelope.open(key, mutated, aad) }
        }
    }
    @Test fun crossIncidentPurposeAndEvidenceSubstitutionFails() {
        val encrypted = AesEnvelope.seal(key, byteArrayOf(1), aad)
        fails { AesEnvelope.open(key, encrypted, AesEnvelope.aad(other, AesEnvelope.Purpose.INCIDENT_PAYLOAD)) }
        fails { AesEnvelope.open(key, encrypted, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_KEY)) }
        fails { AesEnvelope.open(key, encrypted, AesEnvelope.aad(id, AesEnvelope.Purpose.INCIDENT_PAYLOAD, other)) }
        fails { AesEnvelope.open(SecretKeySpec(AesEnvelope.newDataKey(), "AES"), encrypted, aad) }
    }
    @Test fun truncationUnknownVersionAndBoundsFail() {
        val encrypted = AesEnvelope.seal(key, ByteArray(0), aad)
        encrypted.indices.forEach { length -> fails { AesEnvelope.open(key, encrypted.copyOf(length), aad) } }
        fails { AesEnvelope.seal(key, ByteArray(AesEnvelope.MAX_PLAINTEXT + 1), aad) }
        fails { AesEnvelope.aad("../../file", AesEnvelope.Purpose.EVIDENCE) }
    }
}
