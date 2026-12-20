package com.tk.myapp.feature.pmvault

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException

/**
 * Lets Quick Search, and nothing else, read the encrypted vault. The caller must be signed with the
 * same key as Toolkit, so a Quick Search from a store, or anyone else's build, is refused.
 */
class PMVaultProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "vaultState") return null
        requireQuickSearch()
        val context = context ?: return null
        return Bundle().apply {
            putString("removalId", PMVaultStore.removalId(context))
            putBoolean("present", PMVaultStore.file(context).exists())
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException()
        requireQuickSearch()
        if (mode != "r" || uri.path != VAULT_PATH) throw FileNotFoundException()
        return ParcelFileDescriptor.open(PMVaultStore.file(context), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun requireQuickSearch() {
        val packageManager = context?.packageManager ?: throw SecurityException("Not allowed")
        val uid = Binder.getCallingUid()
        val isQuickSearch = packageManager.getPackagesForUid(uid).orEmpty().contentEquals(arrayOf(QUICK_SEARCH_PACKAGE))
        val isPersonalBuild = context?.let(PMVaultAccess::isPersonalBuild) == true
        val isSameKey = packageManager.checkSignatures(uid, android.os.Process.myUid()) == PackageManager.SIGNATURE_MATCH
        if (!isQuickSearch || !isSameKey || !isPersonalBuild) throw SecurityException("Not allowed")
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private companion object {
        const val VAULT_PATH = "/vault"
        const val QUICK_SEARCH_PACKAGE = "com.tk.quicksearch"
    }
}
