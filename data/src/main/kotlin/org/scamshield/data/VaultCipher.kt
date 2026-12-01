package org.scamshield.data

import org.scamshield.core.Outcome

enum class EvidencePurpose { ORIGINAL, METADATA }

/** Storage's encryption boundary; production is exclusively DeviceVault. */
interface VaultCipher {
    fun isUnlocked(): Boolean
    fun createIncidentKey(id: String): Outcome<ByteArray>
    fun encrypt(id: String, wrappedKey: ByteArray, plaintext: ByteArray, evidenceId: String? = null, evidencePurpose: EvidencePurpose = EvidencePurpose.ORIGINAL): Outcome<ByteArray>
    fun decrypt(id: String, wrappedKey: ByteArray, ciphertext: ByteArray, evidenceId: String? = null, evidencePurpose: EvidencePurpose = EvidencePurpose.ORIGINAL): Outcome<ByteArray>
    fun destroyKey(): Outcome<Unit>
    fun finishResetAfterDataDeletion(): Outcome<Unit>
}
