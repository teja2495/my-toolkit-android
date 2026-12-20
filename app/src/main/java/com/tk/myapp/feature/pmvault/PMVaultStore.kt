package com.tk.myapp.feature.pmvault

import android.content.Context
import android.content.Intent
import android.util.AtomicFile
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File

/**
 * The PM vault copied from the paired Mac, still encrypted with the master password, which Toolkit
 * never has. It lives in storage that Android leaves out of backups and device transfers.
 *
 * One file, so the vault and the parameters that open it can't get out of step: the header's length
 * (Int), the header (JSON), then the vault.
 */
internal object PMVaultStore {
    private const val FILE_NAME = "${PM_LEGACY_NAMESPACE}_vault"
    private const val KEY_SHA256 = "sha256"
    private const val KEY_PEER_KEY = "peerKey"
    private const val MAX_HEADER_BYTES = 16 * 1024

    fun file(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)

    @Synchronized
    fun save(context: Context, offer: PMVaultOffer, peerPublicKey: String, vault: ByteArray) {
        require(canReceiveFrom(context, peerPublicKey))
        val header = JSONObject()
            .put(KEY_SHA256, offer.sha256)
            .put(KEY_PEER_KEY, peerPublicKey)
            .put("encryption_algo", offer.encryptionAlgorithm)
            .put("kdf_algo", offer.kdfAlgorithm)
            .put("kdf_iter", offer.kdfIterations)
            .put("have_keyfile", offer.hasKeyfile)
            .toString()
            .toByteArray()
        val target = AtomicFile(file(context))
        val stream = target.startWrite()
        try {
            DataOutputStream(stream).apply {
                writeInt(header.size)
                write(header)
                write(vault)
                flush()
            }
            target.finishWrite(stream)
        } catch (error: Throwable) {
            target.failWrite(stream)
            throw error
        }
    }

    // Changing vault sources requires removing the original Mac (or disabling sync there).
    @Synchronized
    fun canReceiveFrom(context: Context, peerPublicKey: String): Boolean =
        !file(context).exists() || header(context)?.optString(KEY_PEER_KEY) == peerPublicKey

    @Synchronized
    fun savedSha256(context: Context): String? = header(context)?.optString(KEY_SHA256)

    /** When the Mac last confirmed this copy is current, or null without one. */
    fun syncedAtMillis(context: Context): Long? = file(context).lastModified().takeIf { it > 0 }

    /** The Mac's vault is the same as this copy. */
    @Synchronized
    fun markCurrent(context: Context, peerPublicKey: String) {
        require(header(context)?.optString(KEY_PEER_KEY) == peerPublicKey)
        file(context).setLastModified(System.currentTimeMillis())
    }

    // A missed notification must still invalidate a previous connection, even after a new sync.
    private fun removalFile(context: Context) = File(context.noBackupFilesDir, "${PM_LEGACY_NAMESPACE}_removed")

    @Synchronized
    fun removalId(context: Context): String = removalFile(context).takeIf { it.exists() }?.readText().orEmpty()

    @Synchronized
    fun deleteFrom(context: Context, peerPublicKey: String) {
        val header = header(context)
        if (header != null && header.optString(KEY_PEER_KEY) != peerPublicKey) return
        val vault = AtomicFile(file(context))
        if (!vault.baseFile.exists()) return
        vault.delete()
        if (vault.baseFile.exists()) return
        runCatching { removalFile(context).writeText(java.util.UUID.randomUUID().toString()) }
        // No data in the notification. Quick Search confirms removal with the provider.
        context.sendBroadcast(
            Intent("com.tk.myapp.action.VAULT_REMOVED")
                .setClassName("com.tk.quicksearch", "com.tk.quicksearch.search.pm.PMRemovalReceiver")
        )
    }

    @Synchronized
    private fun header(context: Context): JSONObject? = runCatching {
        AtomicFile(file(context)).openRead().use { raw ->
            val input = java.io.DataInputStream(raw)
            val size = input.readInt()
            require(size in 1..MAX_HEADER_BYTES)
            JSONObject(ByteArray(size).also(input::readFully).decodeToString())
        }
    }.getOrNull()
}
