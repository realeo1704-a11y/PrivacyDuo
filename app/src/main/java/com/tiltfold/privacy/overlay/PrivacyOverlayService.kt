package com.tiltfold.privacy.overlay

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tiltfold.privacy.MainActivity
import com.tiltfold.privacy.R
import com.tiltfold.privacy.data.AppPreferences
import com.tiltfold.privacy.model.OverlayMode
import com.tiltfold.privacy.sensor.TiltSensorController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Foreground service che disegna l'overlay di privacy e legge i sensori.
 *
 * La finestra è NOT_TOUCHABLE e NOT_FOCUSABLE: i tocchi, le gesture di sistema
 * e la tastiera continuano ad arrivare all'app sottostante. Il formato
 * TRANSLUCENT e LAYOUT_IN_SCREEN permettono al gradiente di coprire l'intera
 * superficie, incluse le aree sotto status bar e navigation bar.
 */
class PrivacyOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null

    private lateinit var windowManager: WindowManager
    private val overlayViews = mutableListOf<PrivacyOverlayView>()
    private var sensorController: TiltSensorController? = null
    private var screenReceiverRegistered = false
    private var foregroundStarted = false
    private var running = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> sensorController?.pause()
                Intent.ACTION_SCREEN_ON -> sensorController?.start()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        windowManager = getSystemService(WindowManager::class.java)
        createNotificationChannel()
        settingsJob = serviceScope.launch {
            AppPreferences.settings.collect { settings ->
                overlayViews.forEach { view ->
                    view.applyConfig(settings.mode, settings.deadZoneDeg, settings.sensitivity)
                }
                if (foregroundStarted) updateNotification()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Riavvio da parte del sistema dopo un kill: ripristina solo se l'utente
            // aveva lasciato la protezione attiva.
            if (AppPreferences.current().enabled) {
                ensureActive()
                return START_STICKY
            }
            stopSelf()
            return START_NOT_STICKY
        }

        return when (intent.action) {
            ACTION_STOP -> {
                shutdown()
                START_NOT_STICKY
            }
            ACTION_CALIBRATE -> {
                if (ensureActive()) {
                    calibrateNow()
                    START_STICKY
                } else {
                    START_NOT_STICKY
                }
            }
            ACTION_START, null -> {
                if (ensureActive()) START_STICKY else START_NOT_STICKY
            }

            else -> {
                if (ensureActive()) START_STICKY else START_NOT_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cleanup()
        AppPreferences.setEnabled(false)
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
        settingsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureActive(): Boolean {
        if (running) {
            updateNotification()
            return true
        }

        if (!startInForeground()) {
            return false
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, getString(R.string.toast_overlay_permission), Toast.LENGTH_LONG).show()
            AppPreferences.setEnabled(false)
            stopSelf()
            return false
        }

        if (!TiltSensorController.hasOrientationSensor(this)) {
            Toast.makeText(this, getString(R.string.toast_sensor_missing), Toast.LENGTH_LONG).show()
            AppPreferences.setEnabled(false)
            stopSelf()
            return false
        }

        if (!addOverlay()) {
            AppPreferences.setEnabled(false)
            stopSelf()
            return false
        }

        val controller = TiltSensorController(
            context = this,
            onTiltChanged = { tiltDegrees ->
                overlayViews.forEach { view -> view.submitTilt(tiltDegrees) }
            },
            onAutoCalibration = { quaternion -> AppPreferences.saveCalibration(quaternion) },
        )
        if (!controller.start()) {
            controller.stop()
            Toast.makeText(this, getString(R.string.toast_sensor_missing), Toast.LENGTH_LONG).show()
            AppPreferences.setEnabled(false)
            stopSelf()
            return false
        }
        sensorController = controller

        registerScreenReceiver()
        running = true
        markRunning(true)
        AppPreferences.setEnabled(true)
        updateNotification()
        return true
    }

    private fun startInForeground(): Boolean {
        if (foregroundStarted) return true
        return try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Impossibile avviare il foreground service", t)
            Toast.makeText(this, getString(R.string.toast_service_unavailable), Toast.LENGTH_LONG).show()
            stopSelf()
            false
        }
    }

    private fun addOverlay(): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        val settings = AppPreferences.current()
        val layerCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1
        val added = mutableListOf<PrivacyOverlayView>()

        for (index in 0 until layerCount) {
            val view = PrivacyOverlayView(this).apply {
                applyConfig(settings.mode, settings.deadZoneDeg, settings.sensitivity)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val windowTitle = if (index == 0) "TiltFold Privacy" else "TiltFold Privacy ${index + 1}"
            try {
                windowManager.addView(view, newOverlayParams(windowTitle))
                added += view
            } catch (t: Throwable) {
                Log.e(TAG, "Layer overlay ${index + 1} non aggiunto", t)
            }
        }

        if (added.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_overlay_blocked), Toast.LENGTH_LONG).show()
            return false
        }
        overlayViews += added
        return true
    }

    private fun newOverlayParams(windowTitle: String): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = windowTitle
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                fitInsetsSides = 0
                isFitInsetsIgnoringVisibility = true
            }
        }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        screenReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        try {
            unregisterReceiver(screenReceiver)
        } catch (t: Throwable) {
            Log.w(TAG, "Receiver già deregistrato", t)
        }
        screenReceiverRegistered = false
    }

    private fun calibrateNow() {
        val quaternion = sensorController?.captureCalibration()
        if (quaternion == null) {
            Toast.makeText(this, getString(R.string.toast_calibration_failed), Toast.LENGTH_LONG).show()
            return
        }
        AppPreferences.saveCalibration(quaternion)
        overlayViews.forEach { view -> view.submitTilt(0f) }
        Toast.makeText(this, getString(R.string.toast_calibrated), Toast.LENGTH_SHORT).show()
    }

    private fun cleanup() {
        sensorController?.stop()
        sensorController = null
        overlayViews.forEach { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (t: Throwable) {
                Log.w(TAG, "Rimozione overlay fallita", t)
            }
        }
        overlayViews.clear()
        unregisterScreenReceiver()
        running = false
        markRunning(false)
    }

    private fun shutdown() {
        AppPreferences.setEnabled(false)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val settings = AppPreferences.current()
        val openApp = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val calibrate = PendingIntent.getService(
            this,
            REQUEST_CALIBRATE,
            Intent(this, PrivacyOverlayService::class.java).setAction(ACTION_CALIBRATE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, PrivacyOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val contentText = when (settings.mode) {
            OverlayMode.BLACKOUT -> R.string.notification_text_black
            OverlayMode.FOLD -> R.string.notification_text_fold
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(contentText))
            .setContentIntent(openApp)
            .setColor(ContextCompat.getColor(this, R.color.notification_accent))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                R.drawable.ic_refresh,
                getString(R.string.notification_action_calibrate),
                calibrate,
            )
            .addAction(R.drawable.ic_stop, getString(R.string.notification_action_stop), stop)
            .build()
    }

    private fun updateNotification() {
        if (!foregroundStarted) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification())
        } catch (t: SecurityException) {
            Log.w(TAG, "Notifica non aggiornata", t)
        }
    }

    companion object {
        private const val TAG = "PrivacyOverlayService"
        const val ACTION_START = "com.tiltfold.privacy.action.START"
        const val ACTION_STOP = "com.tiltfold.privacy.action.STOP"
        const val ACTION_CALIBRATE = "com.tiltfold.privacy.action.CALIBRATE"

        private const val CHANNEL_ID = "privacy_overlay"
        private const val NOTIFICATION_ID = 4301
        private const val REQUEST_OPEN_APP = 1
        private const val REQUEST_CALIBRATE = 2
        private const val REQUEST_STOP = 3

        /**
         * Stato reale del servizio nel processo corrente. La UI lo usa per
         * distinguere una protezione attiva da un flag persistito rimasto
         * orfano dopo un aggiornamento o un kill del processo.
         */
        @Volatile
        var isRunning: Boolean = false
            private set

        internal fun markRunning(value: Boolean) {
            isRunning = value
        }

        fun startIntent(context: Context): Intent =
            Intent(context, PrivacyOverlayService::class.java).setAction(ACTION_START)
    }
}
