package com.tk.myapp.ui.screens

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tk.myapp.data.rewritely.AppInfo
import com.tk.myapp.feature.devoptions.DevOptionsGuard
import com.tk.myapp.feature.devoptions.DevOptionsStore
import com.tk.myapp.feature.devoptions.PrivateDns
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

    ToolkitScaffold(title = "Developer options", onBack = onBack) {
        val hasPermission = DevOptionsGuard.hasPermission(context)
        if (!hasPermission) {
            Segment(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                SegmentRow(headline = "WRITE_SECURE_SETTINGS not granted")
            }
        }

        GlobalSettingSegment(
            shape = MaterialTheme.shapes.extraLarge,
            title = "Private DNS",
            setting = PrivateDns.MODE,
            canWrite = hasPermission,
            read = { PrivateDns.isOn(context) },
            write = { PrivateDns.setOn(context, it) }
        )

        SegmentedSection(
            title = "Debugging",
            items = listOf(
                { shape ->
                    GlobalSettingSegment(shape, "USB debugging", Settings.Global.ADB_ENABLED, hasPermission)
                },
                { shape ->
                    GlobalSettingSegment(
                        shape,
                        "Wireless debugging",
                        DevOptionsGuard.ADB_WIFI_ENABLED,
                        hasPermission
                    )
                }
            )
        )

        SegmentedSection(
            items = listOf<@Composable (Shape) -> Unit>(
                { shape ->
                    Segment(shape = shape, onClick = { store.setEnabled(!enabled) }) {
                        SegmentRow(
                            headline = "Turn off developer options in selected apps",
                            trailing = { Switch(checked = enabled, onCheckedChange = { store.setEnabled(it) }) }
                        )
                    }
                }
            ) + apps.map<AppInfo, @Composable (Shape) -> Unit> { app ->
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
            } + { shape ->
                Segment(shape = shape, onClick = { choosing = true }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = "Choose apps",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        )
    }

    if (choosing) {
        ChooseAppsDialog(
            onDismiss = { choosing = false },
            onSave = store::setApps,
            selectedApps = apps
        )
    }
}

/** Switch for an on/off global setting that follows changes made elsewhere, such as in Settings. */
@Composable
private fun GlobalSettingSegment(
    shape: Shape,
    title: String,
    setting: String,
    canWrite: Boolean,
    resolver: ContentResolver = LocalContext.current.contentResolver,
    read: () -> Boolean = { Settings.Global.getInt(resolver, setting, 0) == 1 },
    write: (Boolean) -> Unit = { Settings.Global.putInt(resolver, setting, if (it) 1 else 0) }
) {
    var checked by remember(setting) { mutableStateOf(read()) }

    DisposableEffect(setting) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                checked = read()
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
        checked = read()
        onDispose { resolver.unregisterContentObserver(observer) }
    }

    fun set(on: Boolean) {
        runCatching { write(on) }
            .onFailure { Log.e("DevOptionsScreen", "Failed to set $setting", it) }
        checked = read()
    }

    Segment(shape = shape, onClick = if (canWrite) ({ set(!checked) }) else null) {
        SegmentRow(
            headline = title,
            trailing = { Switch(checked = checked, onCheckedChange = ::set, enabled = canWrite) }
        )
    }
}
