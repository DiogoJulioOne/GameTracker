package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.SocialRepository
import com.example.gametracker.utils.AvatarStorage
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

/** Amigos registrados no Firestore, com acesso direto ao perfil e ao chat. */
class AmigosActivity : AppCompatActivity() {
    private val social = SocialRepository()
    private lateinit var lista: LinearLayout
    private var ouvinte: ListenerRegistration? = null
    private var versao = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_amigos)
        lista = findViewById(R.id.listaAmigos)
        findViewById<View>(R.id.buttonVoltarAmigos).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        val token = ++versao
        mostrarEstado("Carregando amigos...")
        ouvinte = social.acompanharAmizades { amizades, erro ->
            if (token != versao) return@acompanharAmizades
            lista.removeAllViews()
            when {
                erro != null -> mostrarEstado("Não foi possível carregar os amigos.")
                amizades.isEmpty() ->
                    mostrarEstado("Suas amizades aparecerão aqui quando alguém aceitar um pedido.")
                else -> amizades.forEach { amizade ->
                    val outroId = amizade.participantes.firstOrNull { it != social.uid } ?: return@forEach
                    adicionarCartao(token, amizade.id, outroId)
                }
            }
        }
    }

    private fun adicionarCartao(token: Int, amizadeId: String, outroId: String) {
        val cartao = layoutInflater.inflate(R.layout.item_amigo, lista, false)
        val imagem = cartao.findViewById<ImageView>(R.id.avatarAmigo)
        val titulo = cartao.findViewById<TextView>(R.id.nomeAmigo)
        val apelido = cartao.findViewById<TextView>(R.id.apelidoAmigo)
        var avatar = ""

        cartao.findViewById<View>(R.id.botaoVerPerfilAmigo).setOnClickListener {
            startActivity(Intent(this, PerfilPublicoActivity::class.java)
                .putExtra(PerfilPublicoActivity.EXTRA_UID, outroId))
        }
        cartao.findViewById<View>(R.id.botaoConversarAmigo).setOnClickListener {
            startActivity(Intent(this, ChatActivity::class.java)
                .putExtra(ChatActivity.EXTRA_AMIZADE_ID, amizadeId)
                .putExtra(ChatActivity.EXTRA_NOME, titulo.text.toString())
                .putExtra(ChatActivity.EXTRA_AVATAR, avatar))
        }
        lista.addView(cartao)

        lifecycleScope.launch {
            try {
                val jogador = social.perfilPublico(outroId)
                if (token != versao || jogador == null) return@launch
                titulo.text = jogador.nome
                apelido.text = "@${jogador.nickname}"
                avatar = jogador.avatar
                if (jogador.bio.isNotBlank()) {
                    cartao.findViewById<View>(R.id.linhaBioAmigo).visibility = View.VISIBLE
                    cartao.findViewById<TextView>(R.id.bioAmigo).text = jogador.bio
                }
                AvatarStorage.mostrar(this@AmigosActivity, imagem, jogador.avatar)
            } catch (_: Exception) { }
        }
    }

    private fun mostrarEstado(mensagem: String) {
        lista.removeAllViews()
        lista.addView(TextView(this).apply {
            text = mensagem
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(getColor(R.color.texto_secundario))
            setPadding(0, (36 * resources.displayMetrics.density).toInt(), 0, 0)
        })
    }

    override fun onStop() {
        ++versao
        ouvinte?.remove()
        ouvinte = null
        super.onStop()
    }
}
