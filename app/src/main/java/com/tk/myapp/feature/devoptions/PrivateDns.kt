package com.tk.myapp.feature.devoptions

import android.content.Context
import android.provider.Settings

/** Turns Android's Private DNS off, and back on in the mode it had before. */
object PrivateDns {

    /** Hidden in the SDK: "off", "opportunistic" (automatic) or "hostname". */
    const val MODE = "private_dns_mode"
    private const val HOSTNAME = "private_dns_specifier"
    private const val MODE_OFF = "off"
    private const val MODE_AUTOMATIC = "opportunistic"
    private const val MODE_HOSTNAME = "hostname"

    private const val KEY_LAST_MODE = "devOptions.privateDnsLastMode"

    /** Android uses automatic mode when nothing is set. */
    private fun mode(context: Context): String =
        Settings.Global.getString(context.contentResolver, MODE) ?: MODE_AUTOMATIC

    fun isOn(context: Context): Boolean = mode(context) != MODE_OFF

    fun setOn(context: Context, on: Boolean) {
        if (on == isOn(context)) return
        val resolver = context.contentResolver
        val prefs = context.getSharedPreferences("dev_options_prefs", Context.MODE_PRIVATE)
        if (!on) {
            prefs.edit().putString(KEY_LAST_MODE, mode(context)).apply()
            Settings.Global.putString(resolver, MODE, MODE_OFF)
            return
        }
        val hasHostname = !Settings.Global.getString(resolver, HOSTNAME).isNullOrBlank()
        val lastMode = prefs.getString(KEY_LAST_MODE, null) ?: MODE_HOSTNAME
        Settings.Global.putString(
            resolver,
            MODE,
            if (lastMode == MODE_HOSTNAME && !hasHostname) MODE_AUTOMATIC else lastMode
        )
    }
}
