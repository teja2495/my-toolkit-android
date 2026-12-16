package com.tk.myapp.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.graphics.shapes.RoundedPolygon
import com.tk.myapp.feature.buzzkill.BuzzkillAction
import com.tk.myapp.feature.buzzkill.BuzzkillAlarm
import com.tk.myapp.feature.buzzkill.BuzzkillStore
import com.tk.myapp.ui.components.common.Segment
import com.tk.myapp.ui.components.common.SegmentRow
import com.tk.myapp.ui.components.common.SegmentedSection
import com.tk.myapp.ui.components.common.ShapeIcon
import com.tk.myapp.ui.components.common.ToolkitScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class BuzzkillApp(val packageName: String, val name: String, val icon: ImageBitmap?)

internal fun loadBuzzkillApp(context: Context, packageName: String): BuzzkillApp {
    val pm = context.packageManager
    return try {
        val info = pm.getApplicationInfo(packageName, 0)
        val icon = runCatching { pm.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        BuzzkillApp(packageName, pm.getApplicationLabel(info).toString(), icon)
    } catch (e: PackageManager.NameNotFoundException) {
        BuzzkillApp(packageName, packageName, null)
    }
}

/** Visual identity of each action, shared by the list and the editor. */
internal data class BuzzkillActionStyle(
    val icon: ImageVector,
    val polygon: RoundedPolygon,
    val container: Color,
    val content: Color
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BuzzkillAction.style(): BuzzkillActionStyle = when (this) {
    BuzzkillAction.Dismiss -> BuzzkillActionStyle(
        Icons.Outlined.NotificationsOff,
        MaterialShapes.Cookie7Sided,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.onSecondaryContainer
    )
    BuzzkillAction.Alarm -> BuzzkillActionStyle(
        Icons.Outlined.Alarm,
        MaterialShapes.SoftBurst,
        MaterialTheme.colorScheme.errorContainer,
        MaterialTheme.colorScheme.onErrorContainer
    )
}

/** Small overlapping stack of app icons. */
@Composable
internal fun AppIconStack(apps: List<BuzzkillApp>, size: Dp = 28.dp, max: Int = 3) {
    val shown = apps.take(max)
    val overlap = size * 0.35f
    Box(modifier = Modifier.size(width = size + (size - overlap) * (shown.size - 1).coerceAtLeast(0), height = size)) {
        shown.forEachIndexed { index, app ->
            AppIcon(
                app = app,
                size = size,
                modifier = Modifier
                    .offset(x = (size - overlap) * index)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            )
        }
    }
}

@Composable
internal fun AppIcon(app: BuzzkillApp, size: Dp, modifier: Modifier = Modifier) {
    val icon = app.icon
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = modifier.size(size).clip(CircleShape))
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}

internal fun overlaySettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

internal fun appNamesSummary(apps: List<BuzzkillApp>): String = when {
    apps.isEmpty() -> "Any app"
    apps.size <= 2 -> apps.joinToString(", ") { it.name }
    else -> "${apps[0].name}, ${apps[1].name} +${apps.size - 2}"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun BuzzkillRuleScreen(ruleId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { BuzzkillStore.getInstance(context) }
    val existing = remember(ruleId) { ruleId?.let { store.rule(it) } }

    var packages by remember { mutableStateOf(existing?.packages.orEmpty()) }
    var keyword by rememberSaveable { mutableStateOf(existing?.keyword.orEmpty()) }
    var action by rememberSaveable { mutableStateOf(existing?.action ?: BuzzkillAction.Dismiss) }
    var pickingApps by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val appCache = remember { HashMap<String, BuzzkillApp>() }
    val selectedApps = packages.map { pkg -> appCache.getOrPut(pkg) { loadBuzzkillApp(context, pkg) } }
    val isValid = packages.isNotEmpty() || keyword.isNotBlank()

    fun save() {
        store.save(existing?.id, packages, keyword, action)
        onBack()
    }

    // Alarms open a full-screen page from the background, which needs "Display over other apps".
    val overlayPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { save() }

    ToolkitScaffold(
        title = if (existing == null) "New rule" else "Edit rule",
        onBack = onBack,
        actions = {
            if (existing != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete rule")
                }
            }
        }
    ) {
        RulePreview(selectedApps, keyword.trim(), action, isValid)

        SegmentedSection(
            title = "When a notification",
            items = listOf(
                { shape ->
                    Segment(shape = shape, onClick = { pickingApps = true }) {
                        Column {
                            SegmentRow(
                                headline = "Comes from",
                                supporting = if (packages.isEmpty()) "Any app" else "${packages.size} selected",
                                leading = {
                                    ShapeIcon(
                                        icon = Icons.Filled.Apps,
                                        polygon = MaterialShapes.Cookie9Sided,
                                        container = MaterialTheme.colorScheme.primaryContainer,
                                        content = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                },
                                trailing = {
                                    Icon(
                                        Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                            if (selectedApps.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    selectedApps.forEach { app ->
                                        InputChip(
                                            selected = false,
                                            onClick = { packages = packages - app.packageName },
                                            label = { Text(app.name) },
                                            avatar = { AppIcon(app, InputChipDefaults.AvatarSize) },
                                            trailingIcon = {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = "Remove ${app.name}",
                                                    modifier = Modifier.size(InputChipDefaults.IconSize)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                { shape ->
                    Segment(shape = shape) {
                        Column {
                            SegmentRow(
                                headline = "Contains",
                                supporting = "Matches the title or text, ignoring case",
                                leading = {
                                    ShapeIcon(
                                        icon = Icons.Outlined.TextFields,
                                        polygon = MaterialShapes.Clover4Leaf,
                                        container = MaterialTheme.colorScheme.tertiaryContainer,
                                        content = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            )
                            val focusManager = LocalFocusManager.current
                            OutlinedTextField(
                                value = keyword,
                                onValueChange = { keyword = it },
                                placeholder = { Text("Any text, e.g. OTP or delivered") },
                                singleLine = true,
                                trailingIcon = if (keyword.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { keyword = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear keyword")
                                        }
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            )
                        }
                    }
                }
            )
        )

        SegmentedSection(
            title = "Then",
            items = listOf(
                { shape ->
                    ActionOption(
                        shape = shape,
                        option = BuzzkillAction.Dismiss,
                        title = "Dismiss it",
                        supporting = "Clear it from the shade right away",
                        selected = action == BuzzkillAction.Dismiss,
                        onSelect = { action = BuzzkillAction.Dismiss }
                    )
                },
                { shape ->
                    ActionOption(
                        shape = shape,
                        option = BuzzkillAction.Alarm,
                        title = "Sound an alarm",
                        supporting = "Ring loudly, even on silent, until you stop it",
                        selected = action == BuzzkillAction.Alarm,
                        onSelect = { action = BuzzkillAction.Alarm }
                    )
                }
            )
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (action == BuzzkillAction.Alarm && !BuzzkillAlarm.canShowFullScreen(context)) {
                        overlayPermission.launch(overlaySettingsIntent(context))
                    } else {
                        save()
                    }
                },
                enabled = isValid,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight)
            ) {
                Text(
                    if (existing == null) "Add rule" else "Save",
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)
                )
            }
            if (!isValid) {
                Text(
                    "Pick at least one app or enter a keyword",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (pickingApps) {
        AppPickerSheet(
            selected = packages,
            onDismiss = { pickingApps = false },
            onDone = {
                packages = it
                pickingApps = false
            }
        )
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this rule?") },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(existing.id)
                    confirmDelete = false
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

/** A plain-language sentence describing the rule, updated live as it is edited. */
@Composable
private fun RulePreview(apps: List<BuzzkillApp>, keyword: String, action: BuzzkillAction, isValid: Boolean) {
    val style = action.style()
    Segment(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapeIcon(style.icon, style.polygon, style.container, style.content, size = 56.dp)
            Text(
                text = if (isValid) ruleSentence(apps, keyword, action) else AnnotatedString(
                    "Choose which notifications to catch: pick apps, a keyword, or both."
                ),
                style = MaterialTheme.typography.titleMedium,
                color = if (isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun ruleSentence(apps: List<BuzzkillApp>, keyword: String, action: BuzzkillAction): AnnotatedString =
    buildAnnotatedString {
        val bold = SpanStyle(fontWeight = FontWeight.Bold)
        withStyle(bold) { append(if (action == BuzzkillAction.Dismiss) "Dismiss" else "Sound an alarm for") }
        append(" notifications")
        if (apps.isNotEmpty()) {
            append(" from ")
            apps.forEachIndexed { index, app ->
                if (index > 0) append(if (index == apps.lastIndex) " or " else ", ")
                withStyle(bold) { append(app.name) }
            }
        }
        if (keyword.isNotEmpty()) {
            append(" containing ")
            withStyle(bold) { append("“$keyword”") }
        }
    }

@Composable
private fun ActionOption(
    shape: Shape,
    option: BuzzkillAction,
    title: String,
    supporting: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val style = option.style()
    Segment(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        onClick = onSelect
    ) {
        SegmentRow(
            headline = title,
            supporting = supporting,
            leading = { ShapeIcon(style.icon, style.polygon, style.container, style.content) },
            trailing = { RadioButton(selected = selected, onClick = onSelect) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppPickerSheet(selected: List<String>, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(selected.toSet()) }

    val apps by produceState<List<BuzzkillApp>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherPackages = context.packageManager
                .queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                .map { it.activityInfo.packageName }
            (launcherPackages + selected)
                .distinct()
                .filter { it != context.packageName }
                .map { loadBuzzkillApp(context, it) }
                // Previously chosen apps first, then alphabetical.
                .sortedWith(compareBy<BuzzkillApp>({ it.packageName !in selected }, { it.name.lowercase() }))
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxHeight(0.9f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Choose apps", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (checked.isEmpty()) "None selected means any app" else "${checked.size} selected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = { onDone(checked.toList()) }, shapes = ButtonDefaults.shapes()) { Text("Done") }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
            val list = apps
            if (list == null) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else {
                val filtered = if (query.isBlank()) list else list.filter {
                    it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isChecked = app.packageName in checked
                        val toggle = {
                            checked = if (isChecked) checked - app.packageName else checked + app.packageName
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = toggle)
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AppIcon(app, 40.dp)
                            Text(
                                app.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(checked = isChecked, onCheckedChange = { toggle() })
                        }
                    }
                }
            }
        }
    }
}
