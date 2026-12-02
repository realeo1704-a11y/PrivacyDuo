package com.tiltfold.privacy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiltfold.privacy.data.AppPreferences
import com.tiltfold.privacy.overlay.PrivacyOverlayService
import com.tiltfold.privacy.sensor.TiltSensorController
import com.tiltfold.privacy.ui.PrivacyHomeScreen
import com.tiltfold.privacy.ui.theme.TiltFoldTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_REQUEST_OVERLAY = "com.tiltfold.privacy.extra.REQUEST_OVERLAY"
        private const val KEY_ACTIVATE_AFTER_OVERLAY = "activate_after_overlay"
        private const val KEY_START_AFTER_NOTIFICATION = "start_after_notification"
    }

    private var overlayPermission by mutableStateOf(false)
    private var activateAfterOverlayGrant = false
    private var startAfterNotificationRequest = false

    private val sensorAvailable: Boolean by lazy {
        TiltSensorController.hasOrientationSensor(this)
    }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = Settings.canDrawOverlays(this)
        overlayPermission = granted
        if (granted && activateAfterOverlayGrant) {
            activateAfterOverlayGrant = false
            activateProtection()
        } else if (!granted) {
            activateAfterOverlayGrant = false
            Toast.makeText(
                this,
                getString(R.string.permission_missing_snackbar),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Il filtro funziona anche senza la notifica visibile: se l'utente
        // nega il permesso, il foreground service parte comunque.
        if (startAfterNotificationRequest) {
            startAfterNotificationRequest = false
            startServiceSafely()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        activateAfterOverlayGrant = savedInstanceState?.getBoolean(KEY_ACTIVATE_AFTER_OVERLAY) ?: false
        startAfterNotificationRequest = savedInstanceState?.getBoolean(KEY_START_AFTER_NOTIFICATION) ?: false

        AppPreferences.init(applicationContext)
        overlayPermission = Settings.canDrawOverlays(this)

        setContent {
            TiltFoldTheme {
                val settings by AppPreferences.settings.collectAsStateWithLifecycle()
                PrivacyHomeScreen(
                    settings = settings,
                    canDrawOverlays = overlayPermission,
                    sensorAvailable = sensorAvailable,
                    onRequestOverlayPermission = ::requestOverlayPermission,
                    onActivate = ::activateProtection,
                    onStop = ::stopProtection,
                    onCalibrate = ::calibrate,
                    onModeSelected = AppPreferences::setMode,
                    onDeadZoneChange = AppPreferences::setDeadZone,
                    onSensitivityChange = AppPreferences::setSensitivity,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_ACTIVATE_AFTER_OVERLAY, activateAfterOverlayGrant)
        outState.putBoolean(KEY_START_AFTER_NOTIFICATION, startAfterNotificationRequest)
    }

    override fun onResume() {
        super.onResume()
        overlayPermission = Settings.canDrawOverlays(this)
        if (AppPreferences.current().enabled && !PrivacyOverlayService.isRunning) {
            AppPreferences.setEnabled(false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_REQUEST_OVERLAY, false)) {
            intent.removeExtra(EXTRA_REQUEST_OVERLAY)
            if (Settings.canDrawOverlays(this)) {
                activateProtection()
            } else {
                requestOverlayPermission()
            }
        }
    }

    private fun requestOverlayPermission() {
        activateAfterOverlayGrant = true
        val targeted = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        try {
            overlayPermissionLauncher.launch(targeted)
        } catch (t: Throwable) {
            try {
                overlayPermissionLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                )
            } catch (fallbackError: Throwable) {
                activateAfterOverlayGrant = false
                Toast.makeText(
                    this,
                    getString(R.string.toast_overlay_permission),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun activateProtection() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            startAfterNotificationRequest = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        startServiceSafely()
    }

    private fun startServiceSafely() {
        try {
            ContextCompat.startForegroundService(
                this,
                PrivacyOverlayService.startIntent(this),
            )
        } catch (t: Throwable) {
            Toast.makeText(
                this,
                getString(R.string.toast_service_unavailable),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun stopProtection() {
        stopService(Intent(this, PrivacyOverlayService::class.java))
    }

    private fun calibrate() {
        if (!AppPreferences.current().enabled) return
        try {
            startService(
                Intent(this, PrivacyOverlayService::class.java)
                    .setAction(PrivacyOverlayService.ACTION_CALIBRATE),
            )
        } catch (t: Throwable) {
            Toast.makeText(
                this,
                getString(R.string.toast_service_unavailable),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
