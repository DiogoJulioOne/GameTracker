package com.example.gametracker.utils

import android.app.Activity
import android.content.Intent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R
import com.example.gametracker.telas.ConfiguracoesActivity
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.telas.LoginActivity
import com.example.gametracker.telas.NotificacoesActivity

/** Liga os botões do cabeçalho padrão (gt_cabecalho_app): sino e menu ⋮. */
object CabecalhoGameTracker {
    fun configurar(activity: Activity) {
        activity.findViewById<View>(R.id.botaoNotificacoes)?.setOnClickListener {
            activity.startActivity(Intent(activity, NotificacoesActivity::class.java))
        }
        activity.findViewById<View>(R.id.botaoMaisCabecalho)?.setOnClickListener {
            val tela = activity as? AppCompatActivity ?: return@setOnClickListener
            DialogosGameTracker.menu(tela, "Mais opções", listOf("Configurações", "Sair da conta")) { indice ->
                if (indice == 0) {
                    tela.startActivity(Intent(tela, ConfiguracoesActivity::class.java))
                } else {
                    FirebaseUsuarioRepository().signOut()
                    tela.startActivity(Intent(tela, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
            }
        }
    }
}
