package com.tk.myapp.feature.devoptions

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

/** Turns developer options and debugging off while a selected app is on screen, then back on. */
class DevOptionsGuard(private val service: AccessibilityService) {

    private val store = DevOptionsStore.getInstance(service)
    private val handler = Handler(Looper.getMainLooper())
    private val restoreIfLeft = Runnable {
        if (foreground() == Foreground.OTHER) restore()
    }

    fun onEvent(event: AccessibilityEvent) {
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        // The event names the opening app before its window is listed, so act on it right away.
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            store.isSelected(event.packageName?.toString())
        ) {
            turnOff()
            scheduleRestoreCheck()
            return
        }
        refresh()
    }

    /** Also recovers settings left off by a process that died while a selected app was open. */
    fun refresh() {
        val isOff = store.settingsToRestore.isNotEmpty()
        if (!isOff && (!store.enabled.value || store.apps.value.isEmpty())) return
        when (foreground()) {
            Foreground.SELECTED -> {
                handler.removeCallbacks(restoreIfLeft)
                turnOff()
            }
            Foreground.OTHER -> if (isOff) scheduleRestoreCheck()
            Foreground.UNKNOWN -> Unit
        }
    }

    fun stop() {
        handler.removeCallbacks(restoreIfLeft)
        restore()
    }

    /** Waits for app transitions to settle, so moving between the app's own screens changes nothing. */
    private fun scheduleRestoreCheck() {
        handler.removeCallbacks(restoreIfLeft)
        handler.postDelayed(restoreIfLeft, RESTORE_DELAY_MS)
    }

    private fun foreground(): Foreground {
        val appWindows = runCatching { service.windows }.getOrDefault(emptyList()).filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode
        }
        val packages = appWindows.mapNotNull { it.root?.packageName?.toString() }
        return when {
            packages.any(store::isSelected) -> Foreground.SELECTED
            // No app window is listed while the phone is locked or the shade covers the app.
            packages.isEmpty() -> Foreground.UNKNOWN
            else -> Foreground.OTHER
        }
    }

    private fun turnOff() {
        if (store.settingsToRestore.isNotEmpty() || !hasPermission(service)) return
        val resolver = service.contentResolver
        val active = SETTINGS.filter { Settings.Global.getInt(resolver, it, 0) == 1 }
        if (active.isEmpty()) return
        store.settingsToRestore = active.toSet()
        active.asReversed().forEach { write(it, 0) }
    }

    private fun restore() {
        val saved = store.settingsToRestore
        if (saved.isEmpty() || !hasPermission(service)) return
        val failed = SETTINGS.filter { it in saved && !write(it, 1) }
        store.settingsToRestore = failed.toSet()
    }

    private fun write(setting: String, value: Int): Boolean =
        runCatching { Settings.Global.putInt(service.contentResolver, setting, value) }
            .onFailure { Log.e("DevOptionsGuard", "Failed to set $setting", it) }
            .getOrDefault(false)

    private enum class Foreground { SELECTED, OTHER, UNKNOWN }

    companion object {
        private const val RESTORE_DELAY_MS = 1000L

        /** Hidden in the SDK as Settings.Global.ADB_WIFI_ENABLED. */
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"

        /** In the order they are turned back on. */
        private val SETTINGS = listOf(
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            Settings.Global.ADB_ENABLED,
            ADB_WIFI_ENABLED
        )

        fun hasPermission(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED
    }
}
