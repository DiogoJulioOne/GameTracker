package com.example.gametracker.utils

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate

object PreferenciasVisuais {
    fun escolherTema(activity: AppCompatActivity) {
        val preferencias = activity.getSharedPreferences("gt_config", Context.MODE_PRIVATE)
        val claro = preferencias.getBoolean("tema_claro", false)
        DialogosGameTracker.unica(activity, "Aparência", listOf("Escuro", "Claro"), if (claro) 1 else 0,
            "O tema muda imediatamente em todo o aplicativo.") { indice ->
            val usarClaro = indice == 1
            preferencias.edit().putBoolean("tema_claro", usarClaro).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (usarClaro) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
            )
        }
    }
}
