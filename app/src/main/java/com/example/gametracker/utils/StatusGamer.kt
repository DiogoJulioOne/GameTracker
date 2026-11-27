package com.example.gametracker.utils

import androidx.appcompat.app.AppCompatActivity

object StatusGamer {
    fun escolher(activity: AppCompatActivity, atual: String?, salvar: (String) -> Unit) {
        val opcoes = listOf("Online", "Jogando", "Ausente", "Ocupado", "Offline")
        DialogosGameTracker.unica(activity, "Meu status", opcoes, opcoes.indexOf(atual),
            "Escolha como aparecer para seus amigos.", "Salvar") { indice ->
            opcoes.getOrNull(indice)?.let(salvar)
        }
    }
}
