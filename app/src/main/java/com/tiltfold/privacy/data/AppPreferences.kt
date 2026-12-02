package com.tiltfold.privacy.data

import android.content.Context
import android.content.SharedPreferences
import com.tiltfold.privacy.model.OverlayMode
import com.tiltfold.privacy.sensor.Quaternion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * Store unico di impostazioni e calibrazione. Vive nello stesso processo di
 * Activity, servizio overlay e Quick Settings Tile; lo StateFlow permette
 * alla UI di reagire in tempo reale senza binder o broadcast custom.
 */
object AppPreferences {
    const val DEAD_ZONE_MIN_DEG = 5f
    const val DEAD_ZONE_MAX_DEG = 25f
    const val SENSITIVITY_MIN = 0.5f
    const val SENSITIVITY_MAX = 2.0f
    const val DEFAULT_DEAD_ZONE_DEG = 10f
    const val DEFAULT_SENSITIVITY = 1.0f

    private const val FILE_NAME = "tiltfold_preferences"
    private const val KEY_MODE = "mode"
    private const val KEY_DEAD_ZONE = "dead_zone"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_CALIBRATED = "calibrated"
    private const val KEY_QW = "cal_qw"
    private const val KEY_QX = "cal_qx"
    private const val KEY_QY = "cal_qy"
    private const val KEY_QZ = "cal_qz"

    data class OverlaySettings(
        val mode: OverlayMode = OverlayMode.BLACKOUT,
        val deadZoneDeg: Float = DEFAULT_DEAD_ZONE_DEG,
        val sensitivity: Float = DEFAULT_SENSITIVITY,
        val enabled: Boolean = false,
        val calibrated: Boolean = false,
    )

    private lateinit var preferences: SharedPreferences
    private val _settings = MutableStateFlow(OverlaySettings())
    val settings: StateFlow<OverlaySettings> = _settings.asStateFlow()

    private val changeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    @Synchronized
    fun init(context: Context) {
        if (::preferences.isInitialized) return
        preferences = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        preferences.registerOnSharedPreferenceChangeListener(changeListener)
        _settings.value = readSettings()
    }

    fun current(): OverlaySettings {
        ensureInitialized()
        return _settings.value
    }

    fun setMode(mode: OverlayMode) {
        edit { it.putString(KEY_MODE, mode.name) }
    }

    fun setDeadZone(degrees: Float) {
        val clamped = degrees.coerceIn(DEAD_ZONE_MIN_DEG, DEAD_ZONE_MAX_DEG)
        edit { it.putFloat(KEY_DEAD_ZONE, clamped) }
    }

    fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(SENSITIVITY_MIN, SENSITIVITY_MAX)
        edit { it.putFloat(KEY_SENSITIVITY, clamped) }
    }

    /** Chiamato dal servizio quando l'overlay è effettivamente visibile o viene chiuso. */
    fun setEnabled(enabled: Boolean) {
        edit { it.putBoolean(KEY_ENABLED, enabled) }
    }

    fun saveCalibration(quaternion: Quaternion) {
        val normalized = quaternion.normalized()
        edit {
            it.putFloat(KEY_QW, normalized.w)
            it.putFloat(KEY_QX, normalized.x)
            it.putFloat(KEY_QY, normalized.y)
            it.putFloat(KEY_QZ, normalized.z)
            it.putBoolean(KEY_CALIBRATED, true)
        }
    }

    fun calibration(): Quaternion? {
        ensureInitialized()
        if (!preferences.getBoolean(KEY_CALIBRATED, false)) return null
        val q = Quaternion(
            w = preferences.getFloat(KEY_QW, 0f),
            x = preferences.getFloat(KEY_QX, 0f),
            y = preferences.getFloat(KEY_QY, 0f),
            z = preferences.getFloat(KEY_QZ, 0f),
        )
        val norm = sqrt(q.w * q.w + q.x * q.x + q.y * q.y + q.z * q.z)
        if (norm < 0.5f) return null
        return q.normalized()
    }

    private fun readSettings(): OverlaySettings {
        val mode = preferences.getString(KEY_MODE, null)
            ?.let { stored -> OverlayMode.entries.firstOrNull { it.name == stored } }
            ?: OverlayMode.BLACKOUT
        return OverlaySettings(
            mode = mode,
            deadZoneDeg = preferences.getFloat(KEY_DEAD_ZONE, DEFAULT_DEAD_ZONE_DEG)
                .coerceIn(DEAD_ZONE_MIN_DEG, DEAD_ZONE_MAX_DEG),
            sensitivity = preferences.getFloat(KEY_SENSITIVITY, DEFAULT_SENSITIVITY)
                .coerceIn(SENSITIVITY_MIN, SENSITIVITY_MAX),
            enabled = preferences.getBoolean(KEY_ENABLED, false),
            calibrated = preferences.getBoolean(KEY_CALIBRATED, false),
        )
    }

    private inline fun edit(block: (SharedPreferences.Editor) -> Unit) {
        ensureInitialized()
        val editor = preferences.edit()
        block(editor)
        editor.apply()
        // Aggiornamento immediato: non dipendiamo dai tempi del listener asincrono.
        _settings.value = readSettings()
    }

    private fun ensureInitialized() {
        check(::preferences.isInitialized) {
            "AppPreferences.init() deve essere chiamato prima di usare le preferenze"
        }
    }
}
