package com.tk.myapp.feature.buzzkill

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BuzzkillAlarmInfo(
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postedAt: Long
)

/**
 * Rings an alarm (alarm stream, so it is heard in silent mode) and opens the full-screen
 * [BuzzkillAlarmActivity] directly, with no notification. Opening an activity from the
 * background needs "Display over other apps" (or the app's accessibility service running).
 */
object BuzzkillAlarm {
    private const val TAG = "BuzzkillAlarm"
    private const val AUTO_STOP_MS = 3 * 60 * 1000L

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val autoStop = Runnable { stop() }

    private val _current = MutableStateFlow<BuzzkillAlarmInfo?>(null)
    val current: StateFlow<BuzzkillAlarmInfo?> = _current.asStateFlow()

    fun canShowFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun start(context: Context, packageName: String, appName: String, title: String, text: String) {
        val app = context.applicationContext
        _current.value = BuzzkillAlarmInfo(packageName, appName, title, text, System.currentTimeMillis())
        if (player == null) startSound(app)
        if (vibrator == null) startVibration(app)
        runCatching {
            app.startActivity(
                Intent(app, BuzzkillAlarmActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            )
        }.onFailure { Log.w(TAG, "Failed to open alarm screen", it) }
        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, AUTO_STOP_MS)
    }

    fun stop() {
        handler.removeCallbacks(autoStop)
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
        vibrator = null
        _current.value = null
    }

    private fun startSound(context: Context) {
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure { Log.w(TAG, "Failed to play alarm sound", it) }.getOrNull()
    }

    private fun startVibration(context: Context) {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        } ?: return
        if (!vib.hasVibrator()) return
        val pattern = longArrayOf(0, 800, 600)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(pattern, 0)
        }
        vibrator = vib
    }
}
