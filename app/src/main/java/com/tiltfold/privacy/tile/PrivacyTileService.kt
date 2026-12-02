package com.tiltfold.privacy.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.tiltfold.privacy.MainActivity
import com.tiltfold.privacy.R
import com.tiltfold.privacy.overlay.PrivacyOverlayService

/**
 * Tile nelle Impostazioni rapide: attiva/disattiva il filtro con un tocco.
 * Se manca il permesso overlay apre l'app per richiederlo.
 */
class PrivacyTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            openAppForPermission()
            return
        }

        val shouldStop = PrivacyOverlayService.isRunning
        if (shouldStop) {
            stopService(Intent(this, PrivacyOverlayService::class.java))
            updateTile(forceActive = false)
        } else {
            try {
                ContextCompat.startForegroundService(this, PrivacyOverlayService.startIntent(this))
                updateTile(forceActive = true)
            } catch (t: Throwable) {
                openAppForPermission()
            }
        }
    }

    private fun updateTile(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val hasPermission = Settings.canDrawOverlays(this)
        val active = (forceActive ?: PrivacyOverlayService.isRunning) && hasPermission
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !hasPermission -> getString(R.string.tile_permission)
                active -> getString(R.string.tile_active)
                else -> getString(R.string.tile_inactive)
            }
        }
        tile.updateTile()
    }

    private fun openAppForPermission() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_REQUEST_OVERLAY, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_OPEN_APP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val REQUEST_OPEN_APP = 41
    }
}
