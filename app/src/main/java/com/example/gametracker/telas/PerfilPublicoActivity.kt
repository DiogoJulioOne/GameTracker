package com.example.gametracker.telas

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.SocialRepository
import com.example.gametracker.utils.AvatarStorage
import com.example.gametracker.utils.DialogosGameTracker
import com.example.gametracker.utils.VisualGameTracker
import com.example.gametracker.utils.SocialInterface as UI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class PerfilPublicoActivity : AppCompatActivity() {
    private val social = SocialRepository()
    private lateinit var corpo: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_UID).orEmpty()
        if (id.isBlank()) { finish(); return }
        if (id == social.uid) {
            startActivity(Intent(this, PerfilActivity::class.java))
            finish()
            return
        }
        corpo = coluna().apply { setPadding(dp(16), dp(8), dp(16), dp(22)) }
        VisualGameTracker.envolver(this, ScrollView(this).apply {
            isFillViewport = true
            addView(corpo)
        })
        corpo.adicionar(UI.linha(this).apply {
            addView(ImageButton(context).apply {
                setImageResource(R.drawable.ic_voltar)
                setColorFilter(context.getColor(R.color.texto))
                contentDescription = "Voltar"
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(dp(44), dp(48)))
            addView(texto("Perfil público", 21f, negrito = true))
        })
        corpo.adicionar(texto("Conheça este jogador.", 13f, discreto = true))
        val estado = texto("Carregando perfil…", 15f, discreto = true)
        corpo.adicionar(estado, 8)
        lifecycleScope.launch {
            try {
                val jogador = social.perfilPublico(id) ?: error("Perfil indisponível.")
                val comuns = social.jogosEmComum(jogador.jogosPublicos)
                val amizade = social.amizadeCom(id)
                corpo.removeView(estado)
                exibir(jogador, comuns, amizade)
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (erro: Exception) {
                estado.text = erro.localizedMessage ?: "Não foi possível abrir o perfil."
            }
        }
    }

    private suspend fun exibir(jogador: SocialRepository.Jogador, comuns: List<String>, amizade: SocialRepository.Amizade?) {
        val painel = coluna().apply {
            setBackgroundResource(R.drawable.bg_card_detalhe)
            setPadding(dp(14), dp(20), dp(14), dp(16))
        }
        val avatar = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundResource(R.drawable.bg_circle)
            clipToOutline = true
            contentDescription = "Avatar de ${jogador.nome}"
        }
        painel.addView(FrameLayout(this).apply {
            setBackgroundResource(R.drawable.bg_avatar_ring)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            addView(avatar, FrameLayout.LayoutParams(-1, -1))
        }, LinearLayout.LayoutParams(dp(102), dp(102)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        painel.adicionar(texto(jogador.nome, 24f, negrito = true).apply { gravity = Gravity.CENTER }, 10)
        painel.adicionar(texto("@${jogador.nickname}", 14f, discreto = true).apply { gravity = Gravity.CENTER })
        if (jogador.status.isNotBlank()) painel.adicionar(texto(jogador.status, 13f, negrito = true).apply {
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.destaque))
        })
        painel.adicionar(texto(jogador.bio.ifBlank { "Biografia não informada." }, 14f), 16)
        if (jogador.jogoFavorito.isNotBlank()) painel.adicionar(texto("Jogo favorito · ${jogador.jogoFavorito}", 13f, discreto = true), 8)
        painel.adicionar(texto("${jogador.totalJogosPublicos} jogos públicos", 14f, negrito = true).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_item_perfil)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }, 16)
        painel.adicionar(texto("Jogos em comum", 15f, negrito = true), 15)
        if (comuns.isEmpty()) painel.adicionar(texto("Vocês ainda não têm jogos em comum.", 13f, discreto = true), 4)
        else {
            val linha = UI.linha(this)
            comuns.take(3).forEach { jogo ->
                linha.addView(texto(jogo, 12f, negrito = true).apply {
                    minHeight = dp(54)
                    gravity = Gravity.CENTER
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setBackgroundResource(R.drawable.bg_item_perfil)
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
            }
            painel.adicionar(linha, 6)
        }
        corpo.adicionar(painel, 10)
        val acao = if (amizade != null) UI.botao(this, "Conversar") {
            startActivity(Intent(this, ChatActivity::class.java)
                .putExtra(ChatActivity.EXTRA_AMIZADE_ID, amizade.id)
                .putExtra(ChatActivity.EXTRA_NOME, jogador.nome))
        } else UI.botao(this, "Pedir amizade") { pedirAmizade(jogador) }
        corpo.adicionar(acao, 16)
        corpo.adicionar(UI.botao(this, "Voltar") { finish() }.apply {
            setBackgroundResource(R.drawable.bg_botao_secundario)
        }, 8)
        if (jogador.jogosPublicos.isNotEmpty()) {
            corpo.adicionar(texto("Biblioteca pública", 15f, negrito = true), 16)
            jogador.jogosPublicos.take(60).forEach { corpo.adicionar(texto(it, 14f), 4) }
        }
        AvatarStorage.mostrar(this, avatar, jogador.avatar)
    }

    private fun pedirAmizade(jogador: SocialRepository.Jogador) {
        DialogosGameTracker.confirmar(this, "Pedir amizade", "Enviar um pedido para ${jogador.nome}?", "Enviar pedido", sim = {
            lifecycleScope.launch {
                val mensagem = try {
                    if (social.solicitarAmizade(jogador.id)) "Pedido enviado." else "Você já enviou um pedido para este jogador."
                } catch (cancelado: CancellationException) {
                    throw cancelado
                } catch (_: Exception) {
                    "Não foi possível enviar o pedido de amizade."
                }
                Toast.makeText(this@PerfilPublicoActivity, mensagem, Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun texto(valor: String, tamanho: Float, discreto: Boolean = false, negrito: Boolean = false) =
        UI.texto(this, valor, tamanho, discreto).apply {
            setPadding(0, 0, 0, 0)
            if (negrito) setTypeface(null, Typeface.BOLD)
        }

    private fun LinearLayout.adicionar(view: android.view.View, margem: Int = 0) {
        addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(margem) })
    }

    private fun dp(valor: Int) = UI.dp(this, valor)

    companion object { const val EXTRA_UID = "perfil_publico_uid" }
}
