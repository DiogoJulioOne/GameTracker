package com.example.gametracker.utils

import android.content.Context

internal class PreferenciasConversa(context: Context) {
    private val dados = context.getSharedPreferences("gt_chat_prefs", Context.MODE_PRIVATE)

    fun silenciadoAte(id: String): Long =
        dados.getLong("silenciadoAte_$id", if (dados.getBoolean("silenciar_$id", false)) Long.MAX_VALUE else 0L)

    fun silenciar(id: String, horas: Int?) {
        val ate = when (horas) {
            null -> Long.MAX_VALUE
            0 -> 0L
            else -> System.currentTimeMillis() + horas * 3_600_000L
        }
        dados.edit().putLong("silenciadoAte_$id", ate).remove("silenciar_$id").apply()
    }

    fun ocultar(id: String) = dados.edit().putLong("ocultar_$id", System.currentTimeMillis()).apply()
    fun ocultoAte(id: String): Long = dados.getLong("ocultar_$id", 0L)
}
