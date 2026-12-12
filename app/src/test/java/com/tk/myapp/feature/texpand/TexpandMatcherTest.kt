package com.tk.myapp.feature.texpand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TexpandMatcherTest {
    private val entries = listOf(
        TexpandEntry("1", "abc", "hello"),
        TexpandEntry("2", ";abc", "long one")
    )

    private fun expand(text: String, cursor: Int = text.length) = TexpandMatcher.expand(text, cursor, entries)

    @Test
    fun expandsAfterSpace() {
        assertEquals(TexpandResult("hello ", 6), expand("abc "))
        assertEquals(TexpandResult("hi\nhello ", 9), expand("hi\nAbc "))
    }

    @Test
    fun keepsTextAfterCursor() {
        assertEquals(TexpandResult("x hello  y", 8), expand("x abc  y", 6))
    }

    @Test
    fun backspaceRemovesCharacterBeforeCursor() {
        assertEquals("hello", expand("abc ")?.textAfterBackspace)
        assertEquals("x helloy", expand("x abc y", 6)?.textAfterBackspace)
    }

    @Test
    fun prefersLongestShortcut() {
        assertEquals("long one ", expand(";abc ")?.text)
    }

    @Test
    fun ignoresPartialWordsAndUnfinishedShortcuts() {
        assertNull(expand("abc"))
        assertNull(expand("xabc "))
        assertNull(expand("abcd "))
        assertNull(expand("abc  "))
        assertNull(expand(" "))
        assertNull(expand(""))
    }
}
