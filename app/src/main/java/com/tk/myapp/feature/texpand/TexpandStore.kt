package com.tk.myapp.feature.texpand

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Saved Texpand shortcuts, shared by the settings screen and the accessibility service. */
class TexpandStore private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("texpand_prefs", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<TexpandEntry>> = _entries.asStateFlow()

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Adds a new entry, or replaces the one with [id]. */
    fun save(id: String?, shortcut: String, expansion: String) {
        val entry = TexpandEntry(id ?: UUID.randomUUID().toString(), shortcut.trim(), expansion.trim())
        if (entry.shortcut.isEmpty() || entry.expansion.isEmpty()) return
        val current = _entries.value
        update(
            if (current.any { it.id == entry.id }) current.map { if (it.id == entry.id) entry else it }
            else current + entry
        )
    }

    fun delete(id: String) = update(_entries.value.filterNot { it.id == id })

    private fun update(entries: List<TexpandEntry>) {
        _entries.value = entries
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("shortcut", entry.shortcut)
                    put("expansion", entry.expansion)
                }
            )
        }
        prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private fun load(): List<TexpandEntry> {
        val json = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                TexpandEntry(obj.getString("id"), obj.getString("shortcut"), obj.getString("expansion"))
            }
        }.getOrElse {
            Log.e("TexpandStore", "Failed to load entries", it)
            emptyList()
        }
    }

    companion object {
        private const val KEY_ENTRIES = "texpand.entries"
        private const val KEY_ENABLED = "texpand.enabled"

        @Volatile
        private var instance: TexpandStore? = null

        fun getInstance(context: Context): TexpandStore =
            instance ?: synchronized(this) {
                instance ?: TexpandStore(context.applicationContext).also { instance = it }
            }
    }
}
