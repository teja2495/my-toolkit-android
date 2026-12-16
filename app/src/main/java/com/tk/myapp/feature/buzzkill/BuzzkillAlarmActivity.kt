package com.tk.myapp.feature.buzzkill

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tk.myapp.ui.theme.MyAppTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Full-screen alarm shown over the lock screen while a Buzzkill alarm rings. */
class BuzzkillAlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            MyAppTheme {
                val info by BuzzkillAlarm.current.collectAsState()
                LaunchedEffect(info) { if (info == null) finish() }
                info?.let { AlarmContent(it) { BuzzkillAlarm.stop() } }
            }
        }
        // With no notification, this screen is the only control: leaving it stops the alarm.
        onBackPressedDispatcher.addCallback(this) { BuzzkillAlarm.stop() }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        BuzzkillAlarm.stop()
    }
}

private fun loadAppIcon(context: Context, packageName: String): ImageBitmap? = runCatching {
    context.packageManager.getApplicationIcon(packageName).toBitmap(128, 128).asImageBitmap()
}.getOrNull()

@Composable
private fun AlarmContent(info: BuzzkillAlarmInfo, onStop: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val icon = remember(info.packageName) { loadAppIcon(context, info.packageName) }

    // Clock ticks so the big time stays current while ringing.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

    Surface(color = colors.surface, contentColor = colors.onSurface, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.6f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Alarm, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                Text("Buzzkill", style = MaterialTheme.typography.titleSmall, color = colors.error)
            }
            Clock(now)
            Text(
                DateFormat.format("EEEE, MMMM d", now).toString(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(48.dp))
            MessageCard(info, icon, now)
            Spacer(Modifier.weight(1f))
            // Keyed so a new alarm arriving on an open screen starts with the slider reset.
            key(info.postedAt) { SlideToStop(onStop) }
        }
    }
}

/** Big one-line time, with AM/PM set small beside it in 12-hour mode. */
@Composable
private fun Clock(now: Long) {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            DateFormat.format(if (is24) "HH:mm" else "h:mm", now).toString(),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp, lineHeight = 104.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        if (!is24) {
            Text(
                DateFormat.format("a", now).toString().uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 18.dp)
            )
        }
    }
}

@Composable
private fun MessageCard(info: BuzzkillAlarmInfo, icon: ImageBitmap?, now: Long) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) {
                    Image(icon, contentDescription = null, modifier = Modifier.size(28.dp).clip(CircleShape))
                } else {
                    Box(
                        modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(16.dp))
                    }
                }
                val ago = if (now - info.postedAt < DateUtils.MINUTE_IN_MILLIS) {
                    "now"
                } else {
                    DateUtils.getRelativeTimeSpanString(info.postedAt, now, DateUtils.MINUTE_IN_MILLIS).toString()
                }
                Text(
                    "${info.appName} · $ago",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )
            }
            if (info.title.isNotBlank()) {
                Text(
                    info.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (info.text.isNotBlank()) {
                Text(
                    info.text,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

/** Drag the thumb to the end of the track to stop; letting go early springs it back. */
@Composable
private fun SlideToStop(onStop: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val trackHeight = 72.dp
    val padding = 6.dp
    val thumbSize = trackHeight - padding * 2

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
    ) {
        val maxOffset = with(density) { (maxWidth - thumbSize - padding * 2).toPx() }.coerceAtLeast(1f)
        // Plain state updated synchronously on every drag delta; Animatable here raced with
        // queued snapTo calls and cancelled the finishing animation before onStop ran.
        var offset by remember { mutableFloatStateOf(0f) }
        var stopped by remember { mutableStateOf(false) }
        val progress = offset / maxOffset
        fun finish() {
            if (stopped) return
            stopped = true
            offset = maxOffset
            onStop()
        }

        val hint = rememberInfiniteTransition(label = "hint")
        val nudge by hint.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_200), RepeatMode.Restart),
            label = "nudge"
        )

        // Fill that follows the thumb.
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxHeight()
                .width(thumbSize + with(density) { offset.toDp() })
                .clip(CircleShape)
                .background(colors.error.copy(alpha = 0.18f * progress.coerceIn(0f, 1f) + 0.04f))
        )
        Text(
            "Slide to stop",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = thumbSize)
                .alpha((1f - progress * 1.6f).coerceIn(0f, 1f))
        )
        Box(
            modifier = Modifier
                .padding(padding)
                .offset { IntOffset(offset.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(colors.error)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !stopped,
                    state = rememberDraggableState { delta ->
                        offset = (offset + delta).coerceIn(0f, maxOffset)
                        if (offset >= maxOffset * 0.98f) finish()
                    },
                    onDragStopped = {
                        if (offset >= maxOffset * 0.85f) {
                            finish()
                        } else {
                            animate(offset, 0f, animationSpec = spring(dampingRatio = 0.6f)) { value, _ ->
                                offset = value
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.KeyboardDoubleArrowRight,
                contentDescription = "Slide to stop",
                tint = colors.onError,
                modifier = Modifier
                    .size(30.dp)
                    .offset { IntOffset(if (offset == 0f) (nudge * 6.dp.toPx()).roundToInt() else 0, 0) }
            )
        }
    }
}
