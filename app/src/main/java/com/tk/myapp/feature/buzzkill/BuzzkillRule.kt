package com.tk.myapp.feature.buzzkill

enum class BuzzkillAction(val storageValue: String) {
    Dismiss("dismiss"),
    Alarm("alarm");

    companion object {
        fun fromStorage(value: String?): BuzzkillAction =
            entries.firstOrNull { it.storageValue == value } ?: Dismiss
    }
}

/**
 * A notification rule. [packages] and [keyword] are both optional filters, but a valid rule
 * sets at least one of them. An empty filter matches everything.
 */
data class BuzzkillRule(
    val id: String,
    val packages: List<String>,
    val keyword: String,
    val action: BuzzkillAction,
    val enabled: Boolean = true,
    val hitCount: Int = 0,
    val lastHitAt: Long = 0L
) {
    val isValid: Boolean get() = packages.isNotEmpty() || keyword.isNotBlank()

    fun matches(packageName: String, text: String): Boolean {
        if (!enabled || !isValid) return false
        if (packages.isNotEmpty() && packageName !in packages) return false
        val needle = keyword.trim()
        if (needle.isNotEmpty() && !text.contains(needle, ignoreCase = true)) return false
        return true
    }
}
