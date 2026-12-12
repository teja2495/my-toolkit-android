package com.tk.myapp.feature.texpand

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Replaces a typed shortcut with its expansion in whichever app's input field has focus. */
object TexpandExpander {

    /** Returns true if a shortcut was expanded, or an expansion was undone with backspace. */
    fun onTextChanged(
        context: Context,
        event: AccessibilityEvent,
        findFocusedInput: () -> AccessibilityNodeInfo?
    ): Boolean {
        val store = TexpandStore.getInstance(context)
        val entries = store.entries.value
        if (!store.enabled.value || entries.isEmpty()) return false
        // Skip our own app so shortcuts can be typed while editing them.
        if (event.packageName?.toString() == context.packageName || event.isPassword) return false
        val isDeletion = event.addedCount < event.removedCount
        if (isDeletion && pendingUndo == null && lastSetText == null) return false

        val node = runCatching { event.source }.getOrNull()?.takeIf { it.isEditable }
            ?: findFocusedInput()?.takeIf { it.isEditable }
            ?: return false
        node.refresh()
        if (node.isPassword) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && node.isShowingHintText) return false

        val text = node.text?.toString() ?: return false
        // Our own edit reporting back. Also stops a reverted shortcut, or an expansion that ends
        // in its own shortcut, from being expanded again.
        if (text == lastSetText) return false
        lastSetText = null

        // Only the first edit after an expansion can undo it.
        val undo = pendingUndo
        pendingUndo = null
        if (undo != null && text == undo.expanded.textAfterBackspace) {
            return setText(node, undo.original)
        }
        // Deleting back to "shortcut " must not expand it again.
        if (isDeletion) return false

        val selectionStart = node.textSelectionStart
        // A real selection is not typing; some apps report no cursor at all, so assume the end.
        if (selectionStart != node.textSelectionEnd) return false
        val cursor = if (selectionStart >= 0) selectionStart else text.length

        val result = TexpandMatcher.expand(text, cursor, entries) ?: return false
        if (!setText(node, result)) return false
        pendingUndo = PendingUndo(original = TexpandResult(text, cursor), expanded = result)
        return true
    }

    private fun setText(node: AccessibilityNodeInfo, target: TexpandResult): Boolean {
        val replaced = node.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, target.text)
            }
        )
        if (!replaced) return false
        lastSetText = target.text
        node.performAction(
            AccessibilityNodeInfo.ACTION_SET_SELECTION,
            Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, target.cursor)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, target.cursor)
            }
        )
        return true
    }

    private class PendingUndo(val original: TexpandResult, val expanded: TexpandResult)

    private var pendingUndo: PendingUndo? = null
    private var lastSetText: String? = null
}
