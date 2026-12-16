package com.tk.myapp.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.NotificationsPaused
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tk.myapp.feature.buzzkill.BuzzkillAction
import com.tk.myapp.feature.buzzkill.BuzzkillAlarm
import com.tk.myapp.feature.buzzkill.BuzzkillListenerService
import com.tk.myapp.feature.buzzkill.BuzzkillRule
import com.tk.myapp.feature.buzzkill.BuzzkillStore
import com.tk.myapp.ui.components.common.Segment
import com.tk.myapp.ui.components.common.SegmentRow
import com.tk.myapp.ui.components.common.SegmentedSection
import com.tk.myapp.ui.components.common.ShapeIcon
import com.tk.myapp.ui.components.common.ToolkitScaffold

private fun hasNotificationAccess(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

private fun openNotificationAccessSettings(context: Context) {
    val component = ComponentName(context, BuzzkillListenerService::class.java)
    val detail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
    } else {
        null
    }
    val opened = detail != null && runCatching { context.startActivity(detail) }.isSuccess
    if (!opened) {
        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuzzkillScreen(onBack: () -> Unit, onOpenRule: (String?) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val store = remember { BuzzkillStore.getInstance(context) }
    val rules by store.rules.collectAsState()
    val enabled by store.enabled.collectAsState()
    var hasAccess by remember { mutableStateOf(hasNotificationAccess(context)) }
    var canShowAlarm by remember { mutableStateOf(BuzzkillAlarm.canShowFullScreen(context)) }
    val appCache = remember { HashMap<String, BuzzkillApp>() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = hasNotificationAccess(context)
                canShowAlarm = BuzzkillAlarm.canShowFullScreen(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ToolkitScaffold(
        title = "Buzzkill",
        onBack = onBack,
        actions = {
            IconButton(onClick = { onOpenRule(null) }) {
                Icon(Icons.Filled.Add, contentDescription = "Add rule")
            }
        }
    ) {
        if (!hasAccess) {
            WarningBanner(
                headline = "Notification access is off",
                supporting = "Buzzkill needs it to see and dismiss notifications",
                onClick = { openNotificationAccessSettings(context) }
            )
        } else if (!canShowAlarm && rules.any { it.action == BuzzkillAction.Alarm }) {
            WarningBanner(
                headline = "Alarms can't open full screen",
                supporting = "Allow \u201CDisplay over other apps\u201D for Toolkit",
                onClick = { runCatching { context.startActivity(overlaySettingsIntent(context)) } }
            )
        }

        Segment(shape = MaterialTheme.shapes.extraLarge, onClick = { store.setEnabled(!enabled) }) {
            SegmentRow(
                headline = "Use Buzzkill",
                supporting = when {
                    !enabled -> "Paused. Notifications come through untouched"
                    rules.isEmpty() -> "Add a rule to get started"
                    else -> {
                        val active = rules.count { it.enabled }
                        "$active of ${rules.size} ${if (rules.size == 1) "rule" else "rules"} active"
                    }
                },
                trailing = { Switch(checked = enabled, onCheckedChange = { store.setEnabled(it) }) }
            )
        }

        if (rules.isEmpty()) {
            EmptyState(onAdd = { onOpenRule(null) })
        } else {
            SegmentedSection(
                title = "Rules",
                modifier = Modifier.alpha(if (enabled) 1f else 0.6f),
                items = rules.map<BuzzkillRule, @Composable (Shape) -> Unit> { rule ->
                    { shape ->
                        RuleSegment(
                            rule = rule,
                            apps = rule.packages.map { pkg -> appCache.getOrPut(pkg) { loadBuzzkillApp(context, pkg) } },
                            shape = shape,
                            onClick = { onOpenRule(rule.id) },
                            onToggle = { store.setRuleEnabled(rule.id, it) }
                        )
                    }
                }
            )
            Text(
                "Rules are checked top to bottom. The first match wins.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WarningBanner(headline: String, supporting: String, onClick: () -> Unit) {
    Segment(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.errorContainer,
        onClick = onClick
    ) {
        SegmentRow(
            headline = headline,
            supporting = supporting,
            leading = {
                ShapeIcon(
                    icon = Icons.Outlined.Shield,
                    polygon = MaterialShapes.Clover4Leaf,
                    container = MaterialTheme.colorScheme.error,
                    content = MaterialTheme.colorScheme.onError
                )
            },
            trailing = {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        )
    }
}

@Composable
private fun RuleSegment(
    rule: BuzzkillRule,
    apps: List<BuzzkillApp>,
    shape: Shape,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val style = rule.action.style()
    Segment(shape = shape, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapeIcon(style.icon, style.polygon, style.container, style.content)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (rule.enabled) 1f else 0.5f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (apps.isNotEmpty()) AppIconStack(apps, size = 20.dp)
                    Text(
                        appNamesSummary(apps),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (rule.keyword.isNotBlank()) {
                    Text(
                        "Contains “${rule.keyword}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    ruleStats(rule),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (rule.lastHitAt > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            }
            Switch(checked = rule.enabled, onCheckedChange = onToggle)
        }
    }
}

private fun ruleStats(rule: BuzzkillRule): String {
    val action = if (rule.action == BuzzkillAction.Dismiss) "Dismiss" else "Alarm"
    if (rule.lastHitAt == 0L) return "$action · not triggered yet"
    val now = System.currentTimeMillis()
    val ago = if (now - rule.lastHitAt < DateUtils.MINUTE_IN_MILLIS) {
        "just now"
    } else {
        DateUtils.getRelativeTimeSpanString(rule.lastHitAt, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE)
    }
    return "$action · triggered $ago"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ShapeIcon(
            icon = Icons.Outlined.NotificationsPaused,
            polygon = MaterialShapes.SoftBurst,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            size = 112.dp
        )
        Text("No rules yet", style = MaterialTheme.typography.titleLarge)
        Text(
            "Silence the notifications you never want, and get an alarm for the ones you can't miss.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onAdd,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .padding(top = 8.dp)
                .height(ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(
                "Add rule",
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
