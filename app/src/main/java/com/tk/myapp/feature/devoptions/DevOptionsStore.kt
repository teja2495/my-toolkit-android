package com.tk.myapp.feature.devoptions

import android.content.Context
import android.util.Log
import com.tk.myapp.data.rewritely.AppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Apps that need developer options off, shared by the settings screen and the accessibility service. */
class DevOptionsStore private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("dev_options_prefs", Context.MODE_PRIVATE)

    private val _apps = MutableStateFlow(load())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    /**
     * Global settings that were on before they were turned off, or empty when nothing is turned off.
     * Written synchronously so they can still be restored if the process dies.
     */
    var settingsToRestore: Set<String> = prefs.getStringSet(KEY_RESTORE, null)?.toSet().orEmpty()
        set(value) {
            field = value
            prefs.edit().putStringSet(KEY_RESTORE, value).commit()
        }

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setApps(apps: List<AppInfo>) {
        _apps.value = apps
        val array = JSONArray()
        apps.forEach { app ->
            array.put(
                JSONObject().apply {
                    put("packageName", app.packageName)
                    put("appName", app.appName)
                }
            )
        }
        prefs.edit().putString(KEY_APPS, array.toString()).apply()
    }

    fun isSelected(packageName: String?): Boolean =
        _enabled.value && packageName != null && _apps.value.any { it.packageName == packageName }

    private fun load(): List<AppInfo> {
        val json = prefs.getString(KEY_APPS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                AppInfo(obj.getString("packageName"), obj.getString("appName"))
            }
        }.getOrElse {
            Log.e("DevOptionsStore", "Failed to load apps", it)
            emptyList()
        }
    }

    companion object {
        private const val KEY_APPS = "devOptions.apps"
        private const val KEY_ENABLED = "devOptions.enabled"
        private const val KEY_RESTORE = "devOptions.settingsToRestore"

        @Volatile
        private var instance: DevOptionsStore? = null

        fun getInstance(context: Context): DevOptionsStore =
            instance ?: synchronized(this) {
                instance ?: DevOptionsStore(context.applicationContext).also { instance = it }
            }
    }
}
