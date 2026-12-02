package com.tiltfold.privacy

import android.app.Application
import com.tiltfold.privacy.data.AppPreferences

/**
 * Punto di ingresso del processo: inizializza lo store delle preferenze
 * prima che Activity, Service e TileService vengano creati.
 */
class TiltFoldApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
    }
}
