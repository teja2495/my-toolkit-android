package com.tk.myapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.tk.myapp.feature.texpand.TexpandEntry
import com.tk.myapp.feature.texpand.TexpandStore
import com.tk.myapp.ui.components.common.Segment
import com.tk.myapp.ui.components.common.SegmentRow
import com.tk.myapp.ui.components.common.SegmentedSection
import com.tk.myapp.ui.components.common.ToolkitScaffold

@Composable
fun TexpandScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { TexpandStore.getInstance(context) }
    val entries by store.entries.collectAsState()
    val enabled by store.enabled.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TexpandEntry?>(null) }
    var deleting by remember { mutableStateOf<TexpandEntry?>(null) }

    ToolkitScaffold(
        title = "Texpand",
        onBack = onBack,
        actions = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add shortcut")
            }
        }
    ) {
        Segment(
            shape = MaterialTheme.shapes.extraLarge,
            onClick = { store.setEnabled(!enabled) }
        ) {
            SegmentRow(
                headline = "Expand shortcuts",
                supporting = "Type a shortcut and a space in any app",
                trailing = { Switch(checked = enabled, onCheckedChange = { store.setEnabled(it) }) }
            )
        }

        if (entries.isEmpty()) {
            Text(
                "No shortcuts yet. Tap + to add one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        } else {
            SegmentedSection(
                title = "Shortcuts",
                items = entries.map<TexpandEntry, @Composable (Shape) -> Unit> { entry ->
                    { shape ->
                        EntrySegment(
                            entry = entry,
                            shape = shape,
                            onClick = { editing = entry },
                            onDelete = { deleting = entry }
                        )
                    }
                }
            )
        }
    }

    if (adding || editing != null) {
        val target = editing
        TexpandEntryDialog(
            entry = target,
            takenShortcuts = entries.filter { it.id != target?.id }.map { it.shortcut },
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { shortcut, expansion -> store.save(target?.id, shortcut, expansion) }
        )
    }

    deleting?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${entry.shortcut}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(entry.id)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EntrySegment(entry: TexpandEntry, shape: Shape, onClick: () -> Unit, onDelete: () -> Unit) {
    Segment(shape = shape, onClick = onClick) {
        SegmentRow(
            headline = entry.shortcut,
            // Keep long or multi-line expansions to a short preview.
            supporting = entry.expansion.lineSequence().first().let { line ->
                if (line.length > PREVIEW_LENGTH || line.length < entry.expansion.length) {
                    line.take(PREVIEW_LENGTH) + "…"
                } else {
                    line
                }
            },
            trailing = {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete ${entry.shortcut}")
                }
            }
        )
    }
}

@Composable
private fun TexpandEntryDialog(
    entry: TexpandEntry?,
    takenShortcuts: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var shortcut by remember(entry) { mutableStateOf(entry?.shortcut.orEmpty()) }
    var expansion by remember(entry) { mutableStateOf(entry?.expansion.orEmpty()) }
    val isTaken = takenShortcuts.any { it.equals(shortcut.trim(), ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (entry == null) "Add shortcut" else "Edit shortcut",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                OutlinedTextField(
                    value = shortcut,
                    onValueChange = { shortcut = it },
                    label = { Text("Shortcut") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = isTaken,
                    supportingText = if (isTaken) {
                        { Text("This shortcut already exists") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    )
                )
                OutlinedTextField(
                    value = expansion,
                    onValueChange = { expansion = it },
                    label = { Text("Expands to") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 8
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(shortcut, expansion)
                    onDismiss()
                },
                enabled = shortcut.isNotBlank() && expansion.isNotBlank() && !isTaken
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private const val PREVIEW_LENGTH = 100
