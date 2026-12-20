package com.tk.myapp.feature.pmvault

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Vault syncing is only for the author's own phone. Toolkit must be signed with the key of the author's
 * local builds, which signs neither the published releases nor anyone else's builds.
 */
internal object PMVaultAccess {
    private const val PERSONAL_KEY_SHA256 = "33a87c9368f6be7cfa86fc2b25c057ae42e7a1ef12d31170645d378d268372fa"

    fun isPersonalBuild(context: Context): Boolean =
        com.tk.myapp.BuildConfig.PM_INTEGRATION &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSigningCertificate(
                context.packageName,
                PERSONAL_KEY_SHA256.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
                PackageManager.CERT_INPUT_SHA256
            )
}

// Stable on-disk and bridge namespace shared with existing paired devices.
internal const val PM_LEGACY_NAMESPACE = com.tk.myapp.BuildConfig.PM_NAMESPACE
