package com.tiltfold.privacy.sensor

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Quaternione immutabile (w, x, y, z) usato per filtrare il vettore di rotazione
 * e per calcolare l'angolo dello schermo rispetto alla posizione calibrata.
 */
data class Quaternion(
    val w: Float,
    val x: Float,
    val y: Float,
    val z: Float,
) {
    fun normalized(): Quaternion {
        val norm = sqrt(w * w + x * x + y * y + z * z)
        if (norm < 1e-6f) return IDENTITY
        return Quaternion(w / norm, x / norm, y / norm, z / norm)
    }

    fun conjugate(): Quaternion = Quaternion(w, -x, -y, -z)

    fun negated(): Quaternion = Quaternion(-w, -x, -y, -z)

    /**
     * Composizione Hamilton: il risultato applica prima [other] e poi questo quaternione.
     */
    operator fun times(other: Quaternion): Quaternion {
        val nw = w * other.w - x * other.x - y * other.y - z * other.z
        val nx = w * other.x + x * other.w + y * other.z - z * other.y
        val ny = w * other.y - x * other.z + y * other.w + z * other.x
        val nz = w * other.z + x * other.y - y * other.x + z * other.w
        return Quaternion(nw, nx, ny, nz).normalized()
    }

    /** Norma della componente orizzontale della normale dello schermo. */
    fun screenNormalHorizontalMagnitude(): Float {
        val normal = rotatedScreenNormal()
        return hypot(normal[0], normal[1])
    }

    /**
     * Normale dello schermo (asse Z del dispositivo) ruotata nel sistema mondo.
     * Il calcolo evita una matrice 3x3 completa: v' = q * (0, 0, 1) * q^-1.
     */
    fun rotatedScreenNormal(): FloatArray = floatArrayOf(
        2f * (x * z + w * y),
        2f * (y * z - w * x),
        1f - 2f * (x * x + y * y),
    )

    companion object {
        val IDENTITY = Quaternion(1f, 0f, 0f, 0f)

        /**
         * Converte il valore di Sensor.TYPE_ROTATION_VECTOR [x, y, z, w].
         */
        fun fromRotationVector(values: FloatArray): Quaternion? {
            if (values.size < 4) return null
            val q = Quaternion(values[3], values[0], values[1], values[2])
            val norm = sqrt(q.w * q.w + q.x * q.x + q.y * q.y + q.z * q.z)
            if (norm < 1e-6f) return null
            return Quaternion(q.w / norm, q.x / norm, q.y / norm, q.z / norm)
        }

        fun fromAxisAngle(axisX: Float, axisY: Float, axisZ: Float, degrees: Float): Quaternion {
            val length = sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ)
            if (length < 1e-6f) return IDENTITY
            val half = Math.toRadians(degrees.toDouble()) / 2.0
            val sinHalf = sin(half).toFloat() / length
            return Quaternion(
                cos(half).toFloat(),
                axisX * sinHalf,
                axisY * sinHalf,
                axisZ * sinHalf,
            ).normalized()
        }

        /**
         * Interpolazione sferica con gesto più breve, ideale per un filtro passa-basso
         * stabile e privo di artefatti quando la rotazione attraversa il quaternione opposto.
         */
        fun slerp(from: Quaternion, to: Quaternion, amount: Float): Quaternion {
            val t = amount.coerceIn(0f, 1f)
            var target = to
            var dot = from.w * target.w + from.x * target.x + from.y * target.y + from.z * target.z
            if (dot < 0f) {
                target = target.negated()
                dot = -dot
            }
            if (dot > 0.9995f) {
                return Quaternion(
                    from.w + t * (target.w - from.w),
                    from.x + t * (target.x - from.x),
                    from.y + t * (target.y - from.y),
                    from.z + t * (target.z - from.z),
                ).normalized()
            }
            val theta = acos(dot.coerceIn(-1f, 1f))
            val sinTheta = sin(theta)
            if (abs(sinTheta) < 1e-6f) return from
            val weightFrom = sin((1f - t) * theta) / sinTheta
            val weightTo = sin(t * theta) / sinTheta
            return Quaternion(
                weightFrom * from.w + weightTo * target.w,
                weightFrom * from.x + weightTo * target.x,
                weightFrom * from.y + weightTo * target.y,
                weightFrom * from.z + weightTo * target.z,
            ).normalized()
        }
    }
}

object TiltMath {
    /**
     * Sotto questa soglia la normale dello schermo è troppo verticale (telefono appoggiato)
     * per ricavare in modo affidabile un'inclinazione destra/sinistra.
     */
    const val MIN_HORIZONTAL_NORMAL = 0.30f

    /**
     * Scostamento orizzontale dello schermo rispetto alla calibrazione, in gradi.
     * Positivo = schermo ruotato verso destra dell'utente.
     *
     * Si usa la normale dello schermo proiettata sul piano orizzontale del mondo:
     * è il modo corretto per misurare di quanto la visuale viene sottratta agli occhi
     * dell'utente, indipendentemente dal fatto che il telefono sia in portrait o landscape.
     */
    fun horizontalTiltDegrees(calibration: Quaternion, current: Quaternion): Float {
        val reference = calibration.normalized().rotatedScreenNormal()
        val measured = current.normalized().rotatedScreenNormal()
        val refLength = hypot(reference[0], reference[1])
        val currentLength = hypot(measured[0], measured[1])
        if (refLength < MIN_HORIZONTAL_NORMAL || currentLength < MIN_HORIZONTAL_NORMAL) {
            return 0f
        }
        val refX = reference[0] / refLength
        val refY = reference[1] / refLength
        val curX = measured[0] / currentLength
        val curY = measured[1] / currentLength
        val signedAngle = atan2(
            refX * curY - refY * curX,
            refX * curX + refY * curY,
        )
        return Math.toDegrees(signedAngle.toDouble()).toFloat()
    }

    /**
     * Una calibrazione è utilizzabile solo se il telefono non è quasi orizzontale.
     */
    fun isUsableCalibration(quaternion: Quaternion): Boolean {
        return quaternion.normalized().screenNormalHorizontalMagnitude() >= MIN_HORIZONTAL_NORMAL
    }
}
