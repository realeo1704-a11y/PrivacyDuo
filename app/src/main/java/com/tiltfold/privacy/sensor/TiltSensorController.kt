package com.tiltfold.privacy.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.tiltfold.privacy.data.AppPreferences
import kotlin.math.exp

/**
 * Legge il vettore di rotazione, lo filtra con uno slerp a costante di tempo
 * (converte un rumore da ~50 Hz in un movimento fluido) e calcola l'inclinazione
 * orizzontale relativa alla calibrazione salvata.
 *
 * Tutti i callback arrivano sul thread che chiama [start], cioè il main thread
 * del servizio: non servono Handler aggiuntivi.
 */
class TiltSensorController(
    context: Context,
    private val onTiltChanged: (Float) -> Unit,
    private val onAutoCalibration: (Quaternion) -> Unit,
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(SensorManager::class.java)

    private val rotationSensor: Sensor? = sensorManager?.let { manager ->
        manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    }

    private var filtered: Quaternion? = null
    private var calibration: Quaternion? = AppPreferences.calibration()
        ?.takeIf { TiltMath.isUsableCalibration(it) }
    private var lastTimestampNs = 0L
    private var resetFilter = true
    private var listening = false

    val hasSensor: Boolean get() = rotationSensor != null

    fun start(): Boolean {
        val sensor = rotationSensor ?: return false
        if (listening) return true
        resetFilter = true
        listening = try {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) == true
        } catch (_: SecurityException) {
            false
        }
        return listening
    }

    fun pause() {
        if (!listening) return
        sensorManager?.unregisterListener(this)
        listening = false
        resetFilter = true
        lastTimestampNs = 0L
    }

    fun stop() {
        pause()
        filtered = null
    }

    /**
     * Usa l'orientamento filtrato corrente come nuovo neutro.
     * Restituisce null se il telefono è inclinato troppo (piatto) per una stima affidabile.
     */
    fun captureCalibration(): Quaternion? {
        val current = filtered ?: return null
        if (!TiltMath.isUsableCalibration(current)) return null
        val normalized = current.normalized()
        calibration = normalized
        return normalized
    }

    override fun onSensorChanged(event: SensorEvent) {
        val sensor = rotationSensor ?: return
        if (event.sensor.type != sensor.type) return
        val raw = Quaternion.fromRotationVector(event.values) ?: return
        val previous = filtered
        val smoothed = if (previous == null || resetFilter || lastTimestampNs == 0L) {
            raw
        } else {
            val deltaSeconds = ((event.timestamp - lastTimestampNs) / 1_000_000_000.0)
                .coerceIn(0.001, 0.1)
                .toFloat()
            val alpha = (1.0 - exp(-deltaSeconds / SMOOTHING_TAU_SECONDS)).toFloat()
                .coerceIn(0.04f, 0.92f)
            Quaternion.slerp(previous, raw, alpha)
        }
        filtered = smoothed
        lastTimestampNs = event.timestamp
        resetFilter = false

        var activeCalibration = calibration
        if (activeCalibration == null) {
            if (TiltMath.isUsableCalibration(smoothed)) {
                val auto = smoothed.normalized()
                calibration = auto
                activeCalibration = auto
                onAutoCalibration(auto)
            } else {
                onTiltChanged(0f)
                return
            }
        }

        onTiltChanged(TiltMath.horizontalTiltDegrees(activeCalibration, smoothed))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Il filtro passa-basso gestisce già il rumore; non serve alcuna azione.
    }

    companion object {
        /** Costante di tempo del passa-basso: circa 70 ms, reattiva ma senza tremolii. */
        private const val SMOOTHING_TAU_SECONDS = 0.07f

        fun hasOrientationSensor(context: Context): Boolean {
            val manager = context.getSystemService(SensorManager::class.java) ?: return false
            return manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
                manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
        }
    }
}
