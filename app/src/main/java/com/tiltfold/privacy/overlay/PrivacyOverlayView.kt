package com.tiltfold.privacy.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import com.tiltfold.privacy.data.AppPreferences
import com.tiltfold.privacy.model.OverlayMode
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Superficie trasparente disegnata sopra tutte le app.
 *
 * Il servizio le invia l'inclinazione grezza; la vista calcola il progresso
 * (angolo morto + sensibilità) e lo insegue con un interpolatore esponenziale
 * indipendente dal frame rate. In questo modo i 120 Hz restano fluidi anche se
 * il sensore emette a ~50 Hz.
 *
 * Tutti i gradienti sono creati solo al cambio di dimensione: onDraw non alloca
 * shader, Rect o Path. È la scelta che mantiene stabile il frame time.
 */
class PrivacyOverlayView(context: Context) : View(context) {

    private var mode: OverlayMode = OverlayMode.BLACKOUT
    private var deadZoneDegrees: Float = AppPreferences.DEFAULT_DEAD_ZONE_DEG
    private var sensitivity: Float = AppPreferences.DEFAULT_SENSITIVITY

    private var lastTiltDegrees: Float = 0f
    private var targetProgress: Float = 0f
    private var renderedProgress: Float = 0f
    private var lastFrameNanos: Long = 0L
    private var frameScheduled: Boolean = false
    private var animating: Boolean = false

    private var screenWidth: Float = 0f
    private var screenHeight: Float = 0f
    private var builtWidth: Int = -1
    private var builtHeight: Int = -1

    private var edgeShader: LinearGradient? = null
    private var foldDarkShader: LinearGradient? = null

    private val density = resources.displayMetrics.density

    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }
    private val veilPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        isAntiAlias = true
    }
    private val foldBasePaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }
    private val foldDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }
    private val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        shader = creaseShader
    }
    private val hingeHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        shader = hingeHighlightShader
    }

    private val edgeMatrix = Matrix()
    private val unitShaderMatrix = Matrix()

    init {
        setWillNotDraw(false)
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setBackgroundColor(Color.TRANSPARENT)
    }

    fun applyConfig(mode: OverlayMode, deadZoneDegrees: Float, sensitivity: Float) {
        this.mode = mode
        this.deadZoneDegrees = deadZoneDegrees.coerceIn(
            AppPreferences.DEAD_ZONE_MIN_DEG,
            AppPreferences.DEAD_ZONE_MAX_DEG,
        )
        this.sensitivity = sensitivity.coerceIn(
            AppPreferences.SENSITIVITY_MIN,
            AppPreferences.SENSITIVITY_MAX,
        )
        targetProgress = computeTargetProgress(lastTiltDegrees)
        if (!animating) lastFrameNanos = 0L
        requestFrame()
    }

    /**
     * Inclinazione orizzontale in gradi rispetto al neutro calibrato.
     * Positivo = schermo ruotato verso destra; negativo = verso sinistra.
     */
    fun submitTilt(tiltDegrees: Float) {
        lastTiltDegrees = tiltDegrees
        targetProgress = computeTargetProgress(tiltDegrees)
        if (!animating) lastFrameNanos = 0L
        animating = true
        requestFrame()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        screenWidth = w.toFloat()
        screenHeight = h.toFloat()
        rebuildShaders(w, h)
        lastFrameNanos = 0L
        requestFrame()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        frameScheduled = false
        if (width <= 0 || height <= 0) return
        if (builtWidth != width || builtHeight != height) {
            screenWidth = width.toFloat()
            screenHeight = height.toFloat()
            rebuildShaders(width, height)
        }

        advanceAnimation()

        when (mode) {
            OverlayMode.BLACKOUT -> drawBlackout(canvas, renderedProgress)
            OverlayMode.FOLD -> drawFoldEffect(canvas, renderedProgress)
        }

        if (abs(targetProgress - renderedProgress) > SNAP_EPSILON) {
            requestFrame()
        } else {
            animating = false
        }
    }

    /**
     * Curva di risposta: angolo morto -> 0, poi rampa smoothstep fino al nero pieno.
     * Il valore di riferimento è 45° a sensibilità 100%; con sensibilità 200% il
     * nero completo arriva prima, con 50% richiede un'inclinazione maggiore.
     */
    private fun computeTargetProgress(tiltDegrees: Float): Float {
        val magnitude = abs(tiltDegrees)
        if (magnitude <= deadZoneDegrees) return 0f
        val usableSensitivity = sensitivity.coerceIn(
            AppPreferences.SENSITIVITY_MIN,
            AppPreferences.SENSITIVITY_MAX,
        )
        val span = ((REFERENCE_FULL_DARK_ANGLE - deadZoneDegrees).coerceAtLeast(1f)) / usableSensitivity
        val normalized = ((magnitude - deadZoneDegrees) / span).coerceIn(0f, 1f)
        val eased = normalized * normalized * (3f - 2f * normalized)
        return if (tiltDegrees >= 0f) eased else -eased
    }

    private fun advanceAnimation() {
        val now = System.nanoTime()
        val deltaSeconds = if (lastFrameNanos == 0L) {
            1f / 60f
        } else {
            ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.1f)
        }
        lastFrameNanos = now
        val delta = targetProgress - renderedProgress
        if (abs(delta) <= SNAP_EPSILON) {
            renderedProgress = targetProgress
            return
        }
        val alpha = (1f - exp(-deltaSeconds / RENDER_TAU_SECONDS)).coerceIn(0.02f, 0.9f)
        renderedProgress += delta * alpha
        if (abs(targetProgress - renderedProgress) < SNAP_EPSILON) {
            renderedProgress = targetProgress
        }
    }

    private fun requestFrame() {
        if (frameScheduled) return
        frameScheduled = true
        postInvalidateOnAnimation()
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        builtWidth = w
        builtHeight = h
        edgeShader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            EDGE_COLORS,
            EDGE_STOPS,
            Shader.TileMode.CLAMP,
        ).also { edgePaint.shader = it }

        val foldAxis = if (w > h) h.toFloat() else w.toFloat()
        foldDarkShader = LinearGradient(
            foldAxis / 2f, 0f, foldAxis, 0f,
            FOLD_HALF_COLORS,
            FOLD_HALF_STOPS,
            Shader.TileMode.CLAMP,
        ).also { foldDarkPaint.shader = it }
    }

    private fun drawBlackout(canvas: Canvas, signedProgress: Float) {
        val amount = abs(signedProgress)
        if (amount < 0.0005f) return
        if (amount >= 0.999f) {
            canvas.drawColor(Color.BLACK)
            return
        }

        val shader = edgeShader ?: return
        val coveredWidth = screenWidth * amount
        canvas.save()
        if (signedProgress > 0f) {
            // Disegniamo sempre dal bordo sinistro e specchiamo il canvas:
            // un solo shader riutilizzabile per entrambi i lati.
            canvas.translate(screenWidth, 0f)
            canvas.scale(-1f, 1f)
        }
        edgeMatrix.reset()
        edgeMatrix.setScale(amount, 1f)
        shader.setLocalMatrix(edgeMatrix)
        canvas.drawRect(0f, 0f, coveredWidth, screenHeight, edgePaint)
        canvas.restore()

        // Velo uniforme non lineare: trascurabile per inclinazioni piccole,
        // porta al nero davvero totale quando il progresso arriva a 1.
        val veilAlpha = (amount * amount * amount * 255f).roundToInt().coerceIn(0, 255)
        if (veilAlpha > 0) {
            veilPaint.alpha = veilAlpha
            canvas.drawRect(0f, 0f, screenWidth, screenHeight, veilPaint)
        }
    }

    private fun drawFoldEffect(canvas: Canvas, signedProgress: Float) {
        val landscape = screenWidth > screenHeight
        canvas.save()
        if (landscape) {
            // Ruota lo spazio di disegno: la stessa logica di cerniera verticale
            // diventa una cerniera orizzontale, senza duplicare il codice.
            canvas.translate(screenWidth / 2f, screenHeight / 2f)
            canvas.rotate(90f)
            canvas.translate(-screenHeight / 2f, -screenWidth / 2f)
        }

        val axis = if (landscape) screenHeight else screenWidth
        val cross = if (landscape) screenWidth else screenHeight
        val center = axis / 2f
        val strength = abs(signedProgress).coerceIn(0f, 1f)
        val darkRightHalf = signedProgress >= 0f

        if (strength > 0.0005f) {
            if (!darkRightHalf) {
                canvas.save()
                canvas.scale(-1f, 1f, center, 0f)
            }
            foldBasePaint.alpha = (strength * 64f).roundToInt().coerceIn(0, 255)
            foldDarkPaint.alpha = (strength * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawRect(center, 0f, axis, cross, foldBasePaint)
            canvas.drawRect(center, 0f, axis, cross, foldDarkPaint)
            if (!darkRightHalf) canvas.restore()
        }

        drawCrease(canvas, center, axis, cross, strength)
        drawHingeHighlight(canvas, center, axis, cross, strength, darkRightHalf)
        canvas.restore()
    }

    private fun drawCrease(canvas: Canvas, center: Float, axis: Float, cross: Float, strength: Float) {
        val band = axis * (0.075f + 0.045f * strength)
        val left = center - band / 2f
        unitShaderMatrix.reset()
        unitShaderMatrix.setScale(band, 1f)
        unitShaderMatrix.postTranslate(left, 0f)
        creaseShader.setLocalMatrix(unitShaderMatrix)
        creasePaint.alpha = (18f + 205f * strength).roundToInt().coerceIn(0, 255)
        canvas.drawRect(left, 0f, left + band, cross, creasePaint)
    }

    private fun drawHingeHighlight(
        canvas: Canvas,
        center: Float,
        axis: Float,
        cross: Float,
        strength: Float,
        darkRightHalf: Boolean,
    ) {
        // Il riflesso scivola verso la metà ancora visibile, come farebbe una
        // luce su una cerniera metallica che cambia angolo.
        val visibleSide = if (darkRightHalf) -1f else 1f
        val shift = visibleSide * axis * 0.018f * strength
        val band = (axis * (0.006f + 0.005f * strength)).coerceAtLeast(1.3f * density)
        val lineCenter = center + shift
        val left = lineCenter - band / 2f
        unitShaderMatrix.reset()
        unitShaderMatrix.setScale(band, 1f)
        unitShaderMatrix.postTranslate(left, 0f)
        hingeHighlightShader.setLocalMatrix(unitShaderMatrix)
        hingeHighlightPaint.alpha = (26f + 200f * strength).roundToInt().coerceIn(0, 255)
        canvas.drawRect(left, 0f, left + band, cross, hingeHighlightPaint)
    }

    private companion object {
        const val REFERENCE_FULL_DARK_ANGLE = 45f
        const val RENDER_TAU_SECONDS = 0.055f
        const val SNAP_EPSILON = 0.0004f

        val EDGE_STOPS = floatArrayOf(0f, 0.22f, 0.62f, 0.86f, 1f)
        val EDGE_COLORS = intArrayOf(
            Color.argb(255, 0, 0, 0),
            Color.argb(250, 0, 0, 0),
            Color.argb(214, 0, 0, 0),
            Color.argb(102, 0, 0, 0),
            Color.argb(0, 0, 0, 0),
        )

        val FOLD_HALF_STOPS = floatArrayOf(0f, 0.06f, 0.14f, 0.22f, 0.36f, 0.62f, 0.86f, 1f)
        val FOLD_HALF_COLORS = intArrayOf(
            Color.argb(237, 0, 0, 0),
            Color.argb(210, 0, 0, 0),
            Color.argb(158, 0, 0, 0),
            Color.argb(24, 235, 255, 250),
            Color.argb(122, 0, 0, 0),
            Color.argb(148, 0, 0, 0),
            Color.argb(206, 0, 0, 0),
            Color.argb(248, 0, 0, 0),
        )

        val CREASE_STOPS = floatArrayOf(0f, 0.2f, 0.4f, 0.5f, 0.6f, 0.8f, 1f)
        val CREASE_COLORS = intArrayOf(
            Color.argb(0, 0, 0, 0),
            Color.argb(90, 0, 0, 0),
            Color.argb(225, 0, 0, 0),
            Color.argb(255, 0, 0, 0),
            Color.argb(210, 0, 0, 0),
            Color.argb(80, 0, 0, 0),
            Color.argb(0, 0, 0, 0),
        )

        val HINGE_STOPS = floatArrayOf(0f, 0.28f, 0.42f, 0.48f, 0.52f, 0.62f, 1f)
        val HINGE_COLORS = intArrayOf(
            Color.argb(0, 235, 255, 250),
            Color.argb(56, 235, 255, 250),
            Color.argb(220, 235, 255, 250),
            Color.argb(255, 255, 255, 255),
            Color.argb(180, 235, 255, 250),
            Color.argb(40, 235, 255, 250),
            Color.argb(0, 235, 255, 250),
        )

        val creaseShader = LinearGradient(
            0f, 0f, 1f, 0f,
            CREASE_COLORS,
            CREASE_STOPS,
            Shader.TileMode.CLAMP,
        )

        val hingeHighlightShader = LinearGradient(
            0f, 0f, 1f, 0f,
            HINGE_COLORS,
            HINGE_STOPS,
            Shader.TileMode.CLAMP,
        )
    }
}
