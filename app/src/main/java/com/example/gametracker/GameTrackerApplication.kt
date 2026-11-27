package com.example.gametracker

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

/** Preferência de tema aplicada antes de abrir as telas. */
class GameTrackerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val claro = getSharedPreferences("gt_config", MODE_PRIVATE).getBoolean("tema_claro", false)
        AppCompatDelegate.setDefaultNightMode(
            if (claro) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
        )
    }
}
