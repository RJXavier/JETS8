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

    // Units are chosen one by one; each starts from the old single "imperial" switch.
    private val legacyImperial = sp.getBoolean(K_IMPERIAL, false)
    private val _weightLb = MutableStateFlow(sp.getBoolean(K_WEIGHT_LB, legacyImperial))
    val weightLb: StateFlow<Boolean> = _weightLb.asStateFlow()
    private val _distanceMi = MutableStateFlow(sp.getBoolean(K_DISTANCE_MI, legacyImperial))
    val distanceMi: StateFlow<Boolean> = _distanceMi.asStateFlow()
    private val _heightIn = MutableStateFlow(sp.getBoolean(K_HEIGHT_IN, legacyImperial))
    val heightIn: StateFlow<Boolean> = _heightIn.asStateFlow()

    private val _weightStep = MutableStateFlow(sp.getFloat(K_STEP, 2.5f).toDouble())
    val weightStep: StateFlow<Double> = _weightStep.asStateFlow()

    private val _restSeconds = MutableStateFlow(sp.getInt(K_REST, 90))
    val restSeconds: StateFlow<Int> = _restSeconds.asStateFlow()

    private val _autoRest = MutableStateFlow(sp.getBoolean(K_AUTO_REST, true))
    val autoRest: StateFlow<Boolean> = _autoRest.asStateFlow()

    /** Height for the BMI calculator, stored in centimetres. 0 = not set. */
    private val _heightCm = MutableStateFlow(sp.getFloat(K_HEIGHT, 0f).toDouble())
    val heightCm: StateFlow<Double> = _heightCm.asStateFlow()

    /** The Body setup steps are done. Anyone who already set a height has, in effect, done them. */
    private val _bodySetup = MutableStateFlow(sp.getBoolean(K_BODY_SETUP, sp.getFloat(K_HEIGHT, 0f) > 0f))
    val bodySetup: StateFlow<Boolean> = _bodySetup.asStateFlow()
    fun setBodySetup(v: Boolean) { sp.edit().putBoolean(K_BODY_SETUP, v).apply(); _bodySetup.value = v }

    /** 0 = follow the phone, 1 = day, 2 = night. */
    private val _theme = MutableStateFlow(sp.getInt(K_THEME, 0))
    val theme: StateFlow<Int> = _theme.asStateFlow()

    /** Background texture, stored by name (see Backdrop); empty = the default. */
    private val _backdrop = MutableStateFlow(sp.getString(K_BACKDROP, "") ?: "")
    val backdrop: StateFlow<String> = _backdrop.asStateFlow()

    /** Monthly cardio distance goal in km; null = none. */
    private val _cardioGoalKm = MutableStateFlow(sp.getFloat(K_CARDIO_GOAL, 0f).toDouble().takeIf { it > 0 })
    val cardioGoalKm: StateFlow<Double?> = _cardioGoalKm.asStateFlow()
    fun setCardioGoalKm(v: Double?) { sp.edit().putFloat(K_CARDIO_GOAL, (v ?: 0.0).toFloat()).apply(); _cardioGoalKm.value = v }

    /** Goal body weight in kg; null = none. */
    private val _goalKg = MutableStateFlow(sp.getFloat(K_GOAL, 0f).toDouble().takeIf { it > 0 })
    val goalKg: StateFlow<Double?> = _goalKg.asStateFlow()
    fun setGoalKg(v: Double?) { sp.edit().putFloat(K_GOAL, (v ?: 0.0).toFloat()).apply(); _goalKg.value = v }

    /** Blank the app in the recent-apps screen and block screenshots. Off by default. */
    private val _hideInRecents = MutableStateFlow(sp.getBoolean(K_HIDE_RECENTS, false))
    val hideInRecents: StateFlow<Boolean> = _hideInRecents.asStateFlow()
    fun setHideInRecents(v: Boolean) { sp.edit().putBoolean(K_HIDE_RECENTS, v).apply(); _hideInRecents.value = v }

    /** Include the data in Google cloud backups. Phone-to-phone transfer is unaffected. */
    private val _cloudBackup = MutableStateFlow(sp.getBoolean(K_CLOUD_BACKUP, true))
    val cloudBackup: StateFlow<Boolean> = _cloudBackup.asStateFlow()
    fun setCloudBackup(v: Boolean) { sp.edit().putBoolean(K_CLOUD_BACKUP, v).apply(); _cloudBackup.value = v }

    /** Help lines already acted on, so they stay hidden. */
    val hintsDone: Set<String> get() = sp.getStringSet(K_HINTS, emptySet()).orEmpty()
    fun setHintsDone(v: Set<String>) { sp.edit().putStringSet(K_HINTS, HashSet(v)).apply() }

    fun setBackdrop(v: String) { sp.edit().putString(K_BACKDROP, v).apply(); _backdrop.value = v }
    fun setTheme(v: Int) { sp.edit().putInt(K_THEME, v).apply(); _theme.value = v }
    fun setWeightLb(v: Boolean) { sp.edit().putBoolean(K_WEIGHT_LB, v).apply(); _weightLb.value = v }
    fun setDistanceMi(v: Boolean) { sp.edit().putBoolean(K_DISTANCE_MI, v).apply(); _distanceMi.value = v }
    fun setHeightIn(v: Boolean) { sp.edit().putBoolean(K_HEIGHT_IN, v).apply(); _heightIn.value = v }
    fun setWeightStep(v: Double) { sp.edit().putFloat(K_STEP, v.toFloat()).apply(); _weightStep.value = v }
    fun setRestSeconds(v: Int) { sp.edit().putInt(K_REST, v).apply(); _restSeconds.value = v }
    fun setAutoRest(v: Boolean) { sp.edit().putBoolean(K_AUTO_REST, v).apply(); _autoRest.value = v }
    fun setHeightCm(v: Double) { sp.edit().putFloat(K_HEIGHT, v.toFloat()).apply(); _heightCm.value = v }

    companion object {
        /** Read by [com.rjxavier.jets8.Jets8BackupAgent], which has no Prefs instance. */
        const val K_CLOUD_BACKUP = "cloud_backup"
        private const val K_IMPERIAL = "imperial"
        private const val K_WEIGHT_LB = "weight_lb"
        private const val K_DISTANCE_MI = "distance_mi"
        private const val K_HEIGHT_IN = "height_in"
        private const val K_STEP = "weight_step"
        private const val K_REST = "rest_seconds"
        private const val K_AUTO_REST = "auto_rest"
        private const val K_HEIGHT = "height_cm"
        private const val K_BODY_SETUP = "body_setup_done"
        private const val K_THEME = "theme"
        private const val K_BACKDROP = "backdrop"
        private const val K_CARDIO_GOAL = "cardio_goal_km"
        private const val K_GOAL = "goal_kg"
        private const val K_HINTS = "hints_done"
        private const val K_HIDE_RECENTS = "hide_in_recents"
    }
}
