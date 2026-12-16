package com.tk.myapp.feature.buzzkill

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Saved Buzzkill rules, shared by the settings screens and the notification listener. */
class BuzzkillStore private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("buzzkill_prefs", Context.MODE_PRIVATE)

    private val _rules = MutableStateFlow(load())
    val rules: StateFlow<List<BuzzkillRule>> = _rules.asStateFlow()

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun rule(id: String): BuzzkillRule? = _rules.value.firstOrNull { it.id == id }

    /** Adds a new rule, or replaces the filters and action of the rule with [id]. */
    fun save(id: String?, packages: List<String>, keyword: String, action: BuzzkillAction) {
        val existing = id?.let { rule(it) }
        val rule = (existing ?: BuzzkillRule(UUID.randomUUID().toString(), emptyList(), "", action)).copy(
            packages = packages.distinct(),
            keyword = keyword.trim(),
            action = action
        )
        if (!rule.isValid) return
        val current = _rules.value
        update(
            if (existing != null) current.map { if (it.id == rule.id) rule else it }
            else current + rule
        )
    }

    fun setRuleEnabled(id: String, enabled: Boolean) =
        update(_rules.value.map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun delete(id: String) = update(_rules.value.filterNot { it.id == id })

    fun recordHit(id: String) = update(
        _rules.value.map {
            if (it.id == id) it.copy(hitCount = it.hitCount + 1, lastHitAt = System.currentTimeMillis()) else it
        }
    )

    private fun update(rules: List<BuzzkillRule>) {
        _rules.value = rules
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("packages", JSONArray(rule.packages))
                    put("keyword", rule.keyword)
                    put("action", rule.action.storageValue)
                    put("enabled", rule.enabled)
                    put("hitCount", rule.hitCount)
                    put("lastHitAt", rule.lastHitAt)
                }
            )
        }
        prefs.edit().putString(KEY_RULES, array.toString()).apply()
    }

    private fun load(): List<BuzzkillRule> {
        val json = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val packages = obj.optJSONArray("packages")
                BuzzkillRule(
                    id = obj.getString("id"),
                    packages = if (packages == null) emptyList() else List(packages.length()) { packages.getString(it) },
                    keyword = obj.optString("keyword"),
                    action = BuzzkillAction.fromStorage(obj.optString("action")),
                    enabled = obj.optBoolean("enabled", true),
                    hitCount = obj.optInt("hitCount"),
                    lastHitAt = obj.optLong("lastHitAt")
                )
            }
        }.getOrElse {
            Log.e("BuzzkillStore", "Failed to load rules", it)
            emptyList()
        }
    }

    companion object {
        private const val KEY_RULES = "buzzkill.rules"
        private const val KEY_ENABLED = "buzzkill.enabled"

        @Volatile
        private var instance: BuzzkillStore? = null

        fun getInstance(context: Context): BuzzkillStore =
            instance ?: synchronized(this) {
                instance ?: BuzzkillStore(context.applicationContext).also { instance = it }
            }
    }
}
