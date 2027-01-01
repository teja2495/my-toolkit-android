package com.tk.myapp.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import com.tk.myapp.data.rewritely.AppInfo
import com.tk.myapp.feature.devoptions.DevOptionsGuard
import com.tk.myapp.feature.devoptions.DevOptionsStore
import com.tk.myapp.ui.components.common.Segment
import com.tk.myapp.ui.components.common.SegmentRow
import com.tk.myapp.ui.components.common.SegmentedSection
import com.tk.myapp.ui.components.common.ToolkitScaffold
import com.tk.myapp.ui.components.rewritely.ChooseAppsDialog

@Composable
fun DevOptionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { DevOptionsStore.getInstance(context) }
    val apps by store.apps.collectAsState()
    val enabled by store.enabled.collectAsState()
    var choosing by remember { mutableStateOf(false) }

    ToolkitScaffold(
        title = "Developer options",
        onBack = onBack,
        actions = {
            IconButton(onClick = { choosing = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Choose apps")
            }
        }
    ) {
        if (!DevOptionsGuard.hasPermission(context)) {
            Segment(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                SegmentRow(headline = "WRITE_SECURE_SETTINGS not granted")
            }
        }

        Segment(
            shape = MaterialTheme.shapes.extraLarge,
            onClick = { store.setEnabled(!enabled) }
        ) {
            SegmentRow(
                headline = "Turn off in selected apps",
                trailing = { Switch(checked = enabled, onCheckedChange = { store.setEnabled(it) }) }
            )
        }

        if (apps.isNotEmpty()) {
            SegmentedSection(
                title = "Apps",
                items = apps.map<AppInfo, @Composable (Shape) -> Unit> { app ->
                    { shape ->
                        Segment(shape = shape) {
                            SegmentRow(
                                headline = app.appName,
                                trailing = {
                                    IconButton(onClick = { store.setApps(apps - app) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Remove ${app.appName}")
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }
    }

    if (choosing) {
        ChooseAppsDialog(
            onDismiss = { choosing = false },
            onSave = store::setApps,
            selectedApps = apps
        )
    }
}
