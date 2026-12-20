package com.tk.myapp.feature.pmvault

import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PMVaultReceiverTest {
    private val vault = ByteArray(10) { it.toByte() }
    private val offer = offerFor(vault)

    @Test
    fun returnsTheVaultAfterTheLastChunk() {
        val receiver = PMVaultReceiver()
        assertTrue(receiver.accept(offer, savedSha256 = null))
        assertNull(receiver.append(offer.sha256, 0, vault.copyOfRange(0, 6)))
        assertArrayEquals(vault, receiver.append(offer.sha256, 1, vault.copyOfRange(6, 10))!!.second)
    }

    @Test
    fun skipsAVaultItAlreadyHasOrCannotHold() {
        val receiver = PMVaultReceiver()
        assertFalse(receiver.accept(offer, savedSha256 = offer.sha256))
        assertFalse(receiver.accept(offer.copy(size = PMVaultOffer.MAX_VAULT_BYTES + 1), null))
        assertFalse(receiver.accept(offer.copy(size = 0), null))
        assertFalse(receiver.accept(offer.copy(kdfIterations = 2_000_001), null))
        assertFalse(receiver.accept(offer.copy(hasKeyfile = 1), null))
        assertFalse(receiver.accept(offer.copy(encryptionAlgorithm = "other"), null))
        assertFalse(receiver.accept(offer.copy(kdfAlgorithm = "other"), null))
        assertFalse(receiver.accept(offer.copy(sha256 = "../x"), null))
    }

    @Test
    fun revocationDropsPartialTransfers() {
        val receiver = PMVaultReceiver()
        assertTrue(receiver.accept(offer, null))
        assertNull(receiver.append(offer.sha256, 0, vault.take(5).toByteArray()))
        receiver.reset()
        assertNull(receiver.append(offer.sha256, 1, vault.drop(5).toByteArray()))
    }

    @Test
    fun dropsChunksThatDoNotMatchTheOffer() {
        val receiver = PMVaultReceiver()
        assertNull(receiver.append(offer.sha256, 0, vault))

        receiver.accept(offer, null)
        assertNull(receiver.append(offer.sha256, 1, vault))
        assertNull("the transfer is over after a bad chunk", receiver.append(offer.sha256, 0, vault))

        receiver.accept(offer, null)
        assertNull("longer than offered", receiver.append(offer.sha256, 0, vault + 1))

        receiver.accept(offer, null)
        assertNull("other content", receiver.append(offer.sha256, 0, vault.reversedArray()))
    }

    private fun offerFor(data: ByteArray) = PMVaultOffer(
        sha256 = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) },
        size = data.size,
        encryptionAlgorithm = "aes-256-cbc",
        kdfAlgorithm = "pbkdf2",
        kdfIterations = 320_000,
        hasKeyfile = 0
    )
}
