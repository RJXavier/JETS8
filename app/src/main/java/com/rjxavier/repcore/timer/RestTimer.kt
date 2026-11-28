package com.rjxavier.repcore.timer

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** App-wide rest timer. Survives screen changes; buzzes + beeps on completion. */
object RestTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    private val _remaining = MutableStateFlow<Int?>(null)
    val remaining: StateFlow<Int?> = _remaining

    private val _total = MutableStateFlow(1)
    val total: StateFlow<Int> = _total

    fun start(context: Context, seconds: Int) {
        _total.value = seconds.coerceAtLeast(1)
        run(context.applicationContext, seconds.coerceAtLeast(1))
    }

    fun add(context: Context, delta: Int) {
        val cur = _remaining.value ?: return
        val next = (cur + delta).coerceAtLeast(1)
        if (next > _total.value) _total.value = next
        run(context.applicationContext, next)
    }

    fun stop() {
        job?.cancel()
        job = null
        _remaining.value = null
    }

    private fun run(app: Context, seconds: Int) {
        job?.cancel()
        val end = SystemClock.elapsedRealtime() + seconds * 1000L
        _remaining.value = seconds
        job = scope.launch {
            while (isActive) {
                val leftMs = end - SystemClock.elapsedRealtime()
                if (leftMs <= 0) break
                _remaining.value = ((leftMs + 999) / 1000).toInt()
                delay(200)
            }
            if (!isActive) return@launch
            _remaining.value = null
            alert(app)
        }
    }

    private fun alert(ctx: Context) {
        try {
            val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                ctx.getSystemService(Vibrator::class.java)
            }
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250, 120, 450), -1))
        } catch (_: Exception) {
        }
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
            scope.launch { delay(900); tone.release() }
        } catch (_: Exception) {
        }
    }
}
