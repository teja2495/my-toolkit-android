package com.tk.myapp.feature.texpand

data class TexpandEntry(
    val id: String,
    val shortcut: String,
    val expansion: String
)

/** Result of an expansion: the full new field text and where the cursor should land. */
data class TexpandResult(val text: String, val cursor: Int) {
    /** What the field holds if the very next edit is a single backspace. */
    val textAfterBackspace: String get() = text.removeRange(cursor - 1, cursor)
}

object TexpandMatcher {

    /**
     * Expands the shortcut that was just completed with a space right before [cursor], or returns
     * null if there is none. Case is ignored because phone keyboards auto-capitalize.
     */
    fun expand(text: String, cursor: Int, entries: List<TexpandEntry>): TexpandResult? {
        if (cursor !in 2..text.length || text[cursor - 1] != ' ') return null
        val wordEnd = cursor - 1

        val match = entries
            .filter { entry ->
                val start = wordEnd - entry.shortcut.length
                entry.shortcut.isNotEmpty() &&
                    entry.expansion.isNotEmpty() &&
                    start >= 0 &&
                    text.regionMatches(start, entry.shortcut, 0, entry.shortcut.length, ignoreCase = true) &&
                    // Must be a whole word, not the tail of a longer one.
                    (start == 0 || !text[start - 1].isLetterOrDigit())
            }
            .maxByOrNull { it.shortcut.length }
            ?: return null

        val start = wordEnd - match.shortcut.length
        return TexpandResult(
            text = text.substring(0, start) + match.expansion + text.substring(wordEnd),
            cursor = start + match.expansion.length + 1
        )
    }
}
