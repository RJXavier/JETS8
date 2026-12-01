package com.rjxavier.jets8.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** On-device settings file name (without the .xml extension). */
internal const val PREFS_FILE = "jets8_prefs"

/** Small settings store backed by SharedPreferences, exposed as StateFlows for Compose. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    private val _imperial = MutableStateFlow(sp.getBoolean(K_IMPERIAL, false))
    val imperial: StateFlow<Boolean> = _imperial.asStateFlow()

    private val _weightStep = MutableStateFlow(sp.getFloat(K_STEP, 2.5f).toDouble())
    val weightStep: StateFlow<Double> = _weightStep.asStateFlow()

    private val _restSeconds = MutableStateFlow(sp.getInt(K_REST, 90))
    val restSeconds: StateFlow<Int> = _restSeconds.asStateFlow()

    private val _autoRest = MutableStateFlow(sp.getBoolean(K_AUTO_REST, true))
    val autoRest: StateFlow<Boolean> = _autoRest.asStateFlow()

    /** Height for the BMI calculator, stored in centimetres. 0 = not set. */
    private val _heightCm = MutableStateFlow(sp.getFloat(K_HEIGHT, 0f).toDouble())
    val heightCm: StateFlow<Double> = _heightCm.asStateFlow()

    /** 0 = follow the phone, 1 = day, 2 = night. */
    private val _theme = MutableStateFlow(sp.getInt(K_THEME, 0))
    val theme: StateFlow<Int> = _theme.asStateFlow()

    fun setTheme(v: Int) { sp.edit().putInt(K_THEME, v).apply(); _theme.value = v }
    fun setImperial(v: Boolean) { sp.edit().putBoolean(K_IMPERIAL, v).apply(); _imperial.value = v }
    fun setWeightStep(v: Double) { sp.edit().putFloat(K_STEP, v.toFloat()).apply(); _weightStep.value = v }
    fun setRestSeconds(v: Int) { sp.edit().putInt(K_REST, v).apply(); _restSeconds.value = v }
    fun setAutoRest(v: Boolean) { sp.edit().putBoolean(K_AUTO_REST, v).apply(); _autoRest.value = v }
    fun setHeightCm(v: Double) { sp.edit().putFloat(K_HEIGHT, v.toFloat()).apply(); _heightCm.value = v }

    private companion object {
        const val K_IMPERIAL = "imperial"
        const val K_STEP = "weight_step"
        const val K_REST = "rest_seconds"
        const val K_AUTO_REST = "auto_rest"
        const val K_HEIGHT = "height_cm"
        const val K_THEME = "theme"
    }
}
