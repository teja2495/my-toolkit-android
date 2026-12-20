package com.tk.myapp.feature.pmvault

import java.security.MessageDigest

/** What the Mac says about the vault it can send. */
internal data class PMVaultOffer(
    val sha256: String,
    val size: Int,
    val encryptionAlgorithm: String,
    val kdfAlgorithm: String,
    val kdfIterations: Int,
    val hasKeyfile: Int
) {
    val isValid: Boolean
        get() = size in 1..MAX_VAULT_BYTES && kdfIterations in 1..2_000_000 &&
            encryptionAlgorithm == "aes-256-cbc" && kdfAlgorithm == "pbkdf2" && hasKeyfile == 0 &&
            sha256.matches(Regex("[0-9a-f]{64}"))

    companion object {
        const val MAX_VAULT_BYTES = 64 * 1024 * 1024
    }
}

/** Puts one connection's vault chunks back together. Nothing is returned until size and hash match. */
internal class PMVaultReceiver {
    private var offer: PMVaultOffer? = null
    private var nextChunkIndex = 0
    private var received = ByteArray(0)
    private var offset = 0

    /** Returns whether to ask the Mac for the vault. */
    fun accept(offer: PMVaultOffer, savedSha256: String?): Boolean {
        reset()
        if (!offer.isValid || offer.sha256 == savedSha256) return false
        this.offer = offer
        return true
    }

    /** Returns the offer and the whole vault after its last chunk. Any mismatch drops the transfer. */
    fun append(sha256: String, chunkIndex: Int, data: ByteArray): Pair<PMVaultOffer, ByteArray>? {
        val offer = offer ?: return null
        if (sha256 != offer.sha256 || chunkIndex != nextChunkIndex || data.isEmpty() ||
            data.size > 256 * 1024 || data.size > offer.size - offset
        ) {
            reset()
            return null
        }
        if (offset == 0) received = ByteArray(offer.size)
        data.copyInto(received, offset)
        offset += data.size
        nextChunkIndex += 1
        if (offset < offer.size) return null
        val vault = received
        reset()
        val hash = MessageDigest.getInstance("SHA-256").digest(vault).joinToString("") { "%02x".format(it) }
        return if (hash == offer.sha256) offer to vault else null
    }

    fun reset() {
        offer = null
        nextChunkIndex = 0
        received = ByteArray(0)
        offset = 0
    }
}
