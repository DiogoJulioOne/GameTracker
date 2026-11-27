package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Button
import com.example.gametracker.utils.ImagemJogo
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.JogoRepository
import com.example.gametracker.modelos.Jogo
import com.example.gametracker.utils.CapaJogo
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class DetalhesJogoActivity : AppCompatActivity() {
    private val jogos by lazy { JogoRepository(this) }
    private val idJogo by lazy { intent.getStringExtra(EXTRA_ID_JOGO) }
    private var usuarioId: String? = null
    private var jogoAtual: Jogo? = null
    private var salvandoProgresso = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_jogo)
        findViewById<ImageButton>(R.id.buttonVoltarDetalhes).setOnClickListener { finish() }

        findViewById<Button>(R.id.botaoMenosProgresso).setOnClickListener { alterarProgresso(-10) }
        findViewById<Button>(R.id.botaoMaisProgresso).setOnClickListener { alterarProgresso(10) }

        findViewById<View>(R.id.buttonEditarDetalhes).setOnClickListener { abrirEdicao() }

        findViewById<View>(R.id.botaoMaisDetalhes).setOnClickListener { ancora ->
            android.widget.PopupMenu(this, ancora).apply {
                menu.add(0, 1, 0, getString(R.string.editar_jogo))
                menu.add(0, 2, 1, getString(R.string.excluir))
                setOnMenuItemClickListener { opcao ->
                    if (opcao.itemId == 1) abrirEdicao() else confirmarExclusao()
                    true
                }
                show()
            }
        }
    }

    private fun abrirEdicao() {
        idJogo?.let { id ->
            startActivity(
                Intent(this, AdicionarJogoActivity::class.java)
                    .putExtra(AdicionarJogoActivity.EXTRA_ID_JOGO, id)
            )
        }
    }

    /** Mesma exclusão da Biblioteca: apaga o jogo e a capa local, depois fecha os detalhes. */
    private fun confirmarExclusao() {
        val jogo = jogoAtual ?: return
        com.example.gametracker.utils.DialogosGameTracker.confirmar(this,
            getString(R.string.confirmar_exclusao_titulo),
            getString(R.string.confirmar_exclusao_mensagem, jogo.titulo),
            getString(R.string.excluir), sim = {
                lifecycleScope.launch {
                    try {
                        usuarioId?.let { uid ->
                            jogos.excluir(jogo.id, uid)
                            ImagemJogo.excluir(this@DetalhesJogoActivity, uid, jogo.id)
                        }
                        finish()
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(this@DetalhesJogoActivity,
                            "Falha ao excluir jogo.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            })
    }

    override fun onResume() {
        super.onResume()
        if (idJogo != null) {
            lifecycleScope.launch {
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (uid == null) {
                    abrirLogin()
                    return@launch
                }
                usuarioId = uid
                try {
                    atualizarDetalhes(uid)
                } catch (_: Exception) {
                    android.widget.Toast.makeText(this@DetalhesJogoActivity, "Falha ao carregar jogo. Verifique sua conexão.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        } else {
            finish()
        }
    }

    private suspend fun atualizarDetalhes(donoId: String) {
        val jogo = idJogo?.let { id -> jogos.buscarPorId(id, donoId) }
        if (jogo == null) {
            finish()
            return
        }

        jogoAtual = jogo
        val imagem = findViewById<ImageView>(R.id.imagemDetalheJogo)
        val possuiCapa = ImagemJogo.mostrar(this, donoId, jogo.id, imagem)
        imagem.visibility = if (possuiCapa) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.capaDetalheJogo).apply {
            visibility = if (possuiCapa) View.GONE else View.VISIBLE
            text = "🎮\n${jogo.titulo}"
            CapaJogo.aplicar(this, jogo.titulo)
            contentDescription = "Capa ilustrativa de ${jogo.titulo}"
        }
        findViewById<TextView>(R.id.textoTituloDetalhe).text = jogo.titulo
        mostrarCampo(R.id.textoPlataformaDetalhe, jogo.plataforma)
        mostrarCampo(R.id.textoStatusDetalhe, jogo.status)
        aplicarVisualDoJogo(donoId, jogo)
        mostrarCampo(R.id.textoDataInicioDetalhe, jogo.dataInicio)
        mostrarCampo(
            R.id.textoHorasJogadasDetalhe,
            jogo.horasJogadas?.let(::formatHoras)
        )
        mostrarCampo(
            R.id.textoObservacoesDetalhe,
            jogo.observacoes
        )

        val progresso = jogo.progresso?.coerceIn(0, 100)
        findViewById<TextView>(R.id.textoProgressoDetalhe).text =
            if (progresso == null) getString(R.string.nao_informado) else "$progresso%"
        findViewById<ProgressBar>(R.id.progressBarJogo).progress = progresso ?: 0
    }

    /** Edição rápida sem sair dos detalhes; respeita limites e evita duplo toque. */
    private fun alterarProgresso(delta: Int) {
        if (salvandoProgresso) return
        val uid = usuarioId ?: return
        val jogo = jogoAtual ?: return
        val novo = ((jogo.progresso ?: 0) + delta).coerceIn(0, 100)
        if (novo == jogo.progresso) return
        salvandoProgresso = true
        findViewById<Button>(R.id.botaoMenosProgresso).isEnabled = false
        findViewById<Button>(R.id.botaoMaisProgresso).isEnabled = false
        lifecycleScope.launch {
            try {
                idJogo?.let { jogos.atualizarProgresso(it, uid, novo) }
                atualizarDetalhes(uid)
            } catch (_: Exception) {
                android.widget.Toast.makeText(this@DetalhesJogoActivity,
                    "Não foi possível salvar o progresso.", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                salvandoProgresso = false
                findViewById<Button>(R.id.botaoMenosProgresso).isEnabled = true
                findViewById<Button>(R.id.botaoMaisProgresso).isEnabled = true
            }
        }
    }

    private fun mostrarCampo(id: Int, valor: String?) {
        findViewById<TextView>(id).text =
            valor?.takeIf { it.isNotBlank() } ?: getString(R.string.nao_informado)
    }

    /** Ex.: 56.33 -> "56 h 20 min"; 2.0 -> "2 h"; 0.5 -> "30 min". */
    private fun formatHoras(horas: Double): String {
        val totalMin = Math.round(horas * 60).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** Selo de status, chip de plataforma e miniatura do cabeçalho do design. */
    private suspend fun aplicarVisualDoJogo(donoId: String, jogo: Jogo) {
        val status = jogo.status.orEmpty()
        val plataforma = jogo.plataforma.orEmpty()

        findViewById<TextView>(R.id.textoStatusDetalhe).let {
            if (status.isNotBlank()) com.example.gametracker.utils.EstiloJogo.aplicarStatus(it, status)
        }
        findViewById<TextView>(R.id.textoChipStatus).apply {
            visibility = if (status.isBlank()) View.GONE else View.VISIBLE
            text = status
            com.example.gametracker.utils.EstiloJogo.aplicarStatus(this, status)
        }
        findViewById<View>(R.id.chipPlataformaDetalhe).visibility =
            if (plataforma.isBlank()) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.textoChipPlataforma).text = plataforma
        findViewById<ImageView>(R.id.iconeChipPlataforma).setImageResource(
            com.example.gametracker.utils.EstiloJogo.iconePlataforma(this, plataforma))

        val miniatura = findViewById<ImageView>(R.id.iconeCapaDetalhe)
        val possuiCapa = ImagemJogo.mostrar(this, donoId, jogo.id, miniatura)
        miniatura.visibility = if (possuiCapa) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.textoMiniaturaDetalhe).apply {
            visibility = if (possuiCapa) View.GONE else View.VISIBLE
            if (!possuiCapa) CapaJogo.aplicar(this, jogo.titulo, 12f)
        }
    }

    private fun abrirLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    companion object {
        const val EXTRA_ID_JOGO = "id_jogo"
    }
}
