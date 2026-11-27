package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.utils.DialogosGameTracker
import com.example.gametracker.utils.PreferenciasVisuais

class ConfiguracoesActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracoes)

        acao(R.id.voltarConfiguracoes) { finish() }
        acao(R.id.contaConfiguracoes) {
            DialogosGameTracker.menu(this, "Conta", listOf("Editar perfil", "Sugestão ao virar o celular")) { opcao ->
                if (opcao == 0) startActivity(Intent(this, EditarPerfilActivity::class.java))
                else configurarSugestao()
            }
        }
        acao(R.id.notificacoesConfiguracoes) {
            DialogosGameTracker.menu(this, "Notificações", listOf("Ver atividades e convites", "Gerenciar conversas")) { opcao ->
                val tela = if (opcao == 0) NotificacoesActivity::class.java else ChatsActivity::class.java
                startActivity(Intent(this, tela))
            }
        }
        acao(R.id.privacidadeConfiguracoes) {
            DialogosGameTracker.exibir(this, "Privacidade",
                "Outros jogadores podem ver seu nome, nickname, biografia, avatar, status declarado e jogos públicos. Seu e-mail fica na área privada da conta.",
                "Editar perfil", { startActivity(Intent(this, EditarPerfilActivity::class.java)) }, "Voltar")
        }
        acao(R.id.aparenciaConfiguracoes) { PreferenciasVisuais.escolherTema(this) }
        acao(R.id.sobreConfiguracoes) {
            @Suppress("DEPRECATION")
            val versao = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
            DialogosGameTracker.exibir(this, "Sobre o GameTracker",
                "Versão $versao\nSua biblioteca de jogos e sua comunidade de jogadores.", alternativa = "Fechar")
        }
        acao(R.id.sairConfiguracoes) {
            DialogosGameTracker.confirmar(this, "Sair da conta?", "Você poderá entrar novamente com seu e-mail e senha.",
                "Sair", sim = {
                    FirebaseUsuarioRepository().signOut()
                    startActivity(Intent(this, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                })
        }
    }

    private fun configurarSugestao() {
        val preferencias = getSharedPreferences("gt_config", MODE_PRIVATE)
        val ligada = preferencias.getBoolean("tilt_cards", true)
        DialogosGameTracker.unica(this, "Sugestão de jogo", listOf("Ativada", "Desativada"), if (ligada) 0 else 1,
            "Na biblioteca, vire o celular com a tela para baixo para sortear um jogo.", "Salvar") {
            preferencias.edit().putBoolean("tilt_cards", it == 0).apply()
        }
    }

    private fun acao(id: Int, executar: () -> Unit) {
        findViewById<View>(id).setOnClickListener { executar() }
    }
}
