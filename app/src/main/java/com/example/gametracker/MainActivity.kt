package com.example.gametracker

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.example.gametracker.utils.DialogosGameTracker
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.dados.JogoRepository
import com.example.gametracker.modelos.Jogo
import com.example.gametracker.telas.AdicionarJogoActivity
import com.example.gametracker.telas.DetalhesJogoActivity
import com.example.gametracker.telas.LoginActivity
import com.example.gametracker.telas.RankingActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.google.firebase.auth.FirebaseAuth
import com.example.gametracker.utils.EstiloJogo
import com.example.gametracker.utils.CapaJogo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import com.example.gametracker.utils.ImagemJogo

class MainActivity : AppCompatActivity(), SensorEventListener {

    private val jogos by lazy { JogoRepository(this) }

    private val preferenciasFavoritos by lazy { getSharedPreferences("gt_biblioteca_favoritos", MODE_PRIVATE) }
    private var favoritos = emptySet<String>()

    private lateinit var listaJogos: LinearLayout
    private lateinit var textoVazio: TextView
    private lateinit var textoContagem: TextView
    private lateinit var editPesquisaJogos: EditText

    private var filtroStatusSelecionado = FILTRO_TODOS
    private var carregamentoLista: Job? = null
    private var usuarioId: String? = null
    private var jogosCarregados: List<Jogo> = emptyList()
    private var cachePronto = false
    private var cacheUid: String? = null
    private lateinit var sensorManager: SensorManager
    private var acelerometro: Sensor? = null

    private var telaVirada = false
    private var inicioVirada = 0L
    private var dialogoSugestao: androidx.appcompat.app.AlertDialog? = null
    private var ultimaSugestao = 0L
    private var ultimoJogoSugerido: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        listaJogos = findViewById(R.id.listaJogos)
        textoVazio = findViewById(R.id.textoVazio)
        textoContagem = findViewById(R.id.textoContagem)
        editPesquisaJogos = findViewById(R.id.editPesquisaJogos)

        BottomNavigationHelper.configurar(this, BottomNavigationHelper.BottomTab.BIBLIOTECA)

        configurarFiltros()
        configurarChipsBiblioteca()
        editPesquisaJogos.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderizarLista()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        findViewById<View>(R.id.botaoNotificacoes).setOnClickListener {
            startActivity(Intent(this, com.example.gametracker.telas.NotificacoesActivity::class.java))
        }

        findViewById<View>(R.id.botaoMaisBiblioteca).setOnClickListener {
            DialogosGameTracker.menu(this, "Biblioteca",
                listOf("Ranking de jogadores", "Resumo da coleção", "Sair da conta")) { indice ->
                when (indice) {
                    0 -> startActivity(Intent(this, RankingActivity::class.java))
                    1 -> mostrarResumo()
                    2 -> voltarAoLogin()
                }
            }
        }

        findViewById<View>(R.id.buttonAdicionarJogo).setOnClickListener {

            startActivity(
                Intent(
                    this,
                    AdicionarJogoActivity::class.java
                )
            )
        }


        FirebaseAuth.getInstance().currentUser?.uid?.let(::oferecerImportacaoLegada)
    }

    override fun onResume() {
        super.onResume()
        telaVirada = false
        inicioVirada = 0L
        if (getSharedPreferences("gt_config", MODE_PRIVATE).getBoolean("tilt_cards", true)) {
            acelerometro?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }

        // Revalida o usuário atual ao voltar de outra tela para evitar manter uma lista vazia
        // ou qualquer referência obsoleta ao usuário anterior.
        usuarioId = FirebaseAuth.getInstance().currentUser?.uid
        if (usuarioId == null) {
            voltarAoLogin()
            return
        }

        if (::listaJogos.isInitialized) {
            atualizarLista()
        }
    }


    override fun onPause() {
        editPesquisaJogos.clearFocus()

        val raiz = findViewById<View>(android.R.id.content)
        raiz.isFocusableInTouchMode = true
        raiz.requestFocus()

        val teclado = getSystemService(INPUT_METHOD_SERVICE)
                as InputMethodManager

        teclado.hideSoftInputFromWindow(
            editPesquisaJogos.windowToken,
            0
        )

        sensorManager.unregisterListener(this)
        super.onPause()
    }

    /** Consulta o Firestore apenas ao abrir/retornar da edição, não a cada tecla. */
    private fun atualizarLista() {
        val donoId = FirebaseAuth.getInstance().currentUser?.uid ?: run {
            voltarAoLogin()
            return
        }
        if (cacheUid != donoId) {
            jogosCarregados = emptyList()
            cachePronto = false
            favoritos = preferenciasFavoritos.getStringSet(donoId, emptySet()).orEmpty().toSet()
            cacheUid = donoId
            renderizarLista()
        }
        usuarioId = donoId
        carregamentoLista?.cancel()
        carregamentoLista = lifecycleScope.launch {
            try {
                jogosCarregados = jogos.listar(donoId)
                cachePronto = true
                renderizarLista()
            } catch (_: Exception) {
                // Não apaga os cards já carregados em caso de falha temporária de rede.
                android.widget.Toast.makeText(this@MainActivity,
                    "Não foi possível atualizar a coleção. Confira sua conexão.",
                    android.widget.Toast.LENGTH_LONG).show()
                if (cachePronto) renderizarLista()
            }
        }
    }

    /** Pesquisa e filtros aplicados localmente, sem leituras extras no Firestore. */
    private fun renderizarLista() {
        if (!::listaJogos.isInitialized) return
        val consulta = editPesquisaJogos.text.toString().trim()
        val lista = jogosCarregados.filter { jogo ->
            val correspondeAoTexto = jogo.titulo.contains(consulta, true) ||
                jogo.plataforma.contains(consulta, true)
            val correspondeAoStatus = when (filtroStatusSelecionado) {
                FILTRO_TODOS -> true
                FILTRO_FAVORITOS -> jogo.id in favoritos
                FILTRO_PAUSADO -> jogo.status.equals(FILTRO_PAUSADO, true)
                FILTRO_ZERADO -> jogo.status.equals(FILTRO_ZERADO, true) ||
                    jogo.status.equals(STATUS_CONCLUIDO_ANTERIOR, true)
                else -> jogo.status.equals(filtroStatusSelecionado, true)
            }
            correspondeAoTexto && correspondeAoStatus
        }
        listaJogos.removeAllViews()
        textoContagem.text = resources.getQuantityString(
            R.plurals.contagem_jogos, lista.size, lista.size)
        textoVazio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
        textoVazio.setText(if (jogosCarregados.isEmpty()) R.string.colecao_vazia
            else R.string.nenhum_jogo_encontrado)

        lista.forEachIndexed { indice, jogo ->
            val card = LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_jogo, listaJogos, false)
            CapaJogo.aplicar(card.findViewById(R.id.textoCapaJogo), jogo.titulo)
            val imagem = card.findViewById<ImageView>(R.id.imagemCapaJogo)
            val temCapa = ImagemJogo.mostrar(this, usuarioId.orEmpty(), jogo.id, imagem, jogo.titulo)
            imagem.visibility = if (temCapa) View.VISIBLE else View.GONE
            card.findViewById<TextView>(R.id.textoCapaJogo).apply {
                visibility = if (temCapa) View.GONE else View.VISIBLE
                text = "🎮"
                contentDescription = if (temCapa) null else "Capa ilustrativa de ${jogo.titulo}"
            }
            card.findViewById<TextView>(R.id.textoTituloJogo).text = jogo.titulo
            card.findViewById<TextView>(R.id.textoPlataformaJogo).text = jogo.plataforma
            card.findViewById<TextView>(R.id.textoStatusJogo).apply {
                text = jogo.status
                EstiloJogo.aplicarStatus(this, jogo.status)
            }
            card.findViewById<ImageView>(R.id.iconePlataformaJogo)
                .setImageResource(EstiloJogo.iconePlataforma(this, jogo.plataforma))
            card.findViewById<TextView>(R.id.textoProgressoCard).apply {
                text = "${jogo.progresso ?: 0}%"
                visibility = if (jogo.progresso != null) View.VISIBLE else View.GONE
            }
            card.findViewById<android.widget.ProgressBar>(R.id.progressoCardJogo).apply {
                progress = jogo.progresso ?: 0
                visibility = if (jogo.progresso != null) View.VISIBLE else View.GONE
            }
            card.setOnClickListener {
                startActivity(Intent(this@MainActivity, DetalhesJogoActivity::class.java)
                    .putExtra(DetalhesJogoActivity.EXTRA_ID_JOGO, jogo.id))
            }
            val favorito = jogo.id in favoritos
            card.findViewById<ImageView>(R.id.favoritoJogo).apply {
                setImageResource(if (favorito) R.drawable.ic_biblioteca_favorito_ativo else R.drawable.ic_biblioteca_favorito)
                setColorFilter(getColor(if (favorito) R.color.botao_lilas else R.color.white))
                contentDescription = if (favorito) "Remover ${jogo.titulo} dos favoritos"
                    else "Adicionar ${jogo.titulo} aos favoritos"
                setOnClickListener {
                    val uid = usuarioId ?: return@setOnClickListener
                    favoritos = if (favorito) favoritos - jogo.id else favoritos + jogo.id
                    preferenciasFavoritos.edit().putStringSet(uid, favoritos).apply()
                    renderizarLista()
                }
            }
            card.setOnLongClickListener {
                DialogosGameTracker.menu(this, jogo.titulo, listOf("Ver detalhes", "Editar jogo", "Excluir jogo")) { opcao ->
                    when (opcao) {
                        0 -> card.performClick()
                        1 -> startActivity(Intent(this, AdicionarJogoActivity::class.java)
                            .putExtra(AdicionarJogoActivity.EXTRA_ID_JOGO, jogo.id))
                        2 -> confirmarExclusao(jogo)
                    }
                }
                true
            }
            if (indice % 2 == 0) {
                val fileira = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.TOP
                }
                listaJogos.addView(fileira, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = (10 * resources.displayMetrics.density).toInt()
                })
            }
            val fileira = listaJogos.getChildAt(listaJogos.childCount - 1) as LinearLayout
            fileira.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (indice % 2 == 0) rightMargin = (4 * resources.displayMetrics.density).toInt()
                else leftMargin = (4 * resources.displayMetrics.density).toInt()
            })
            if (indice % 2 == 0 && indice == lista.lastIndex) {
                fileira.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply {
                    leftMargin = (4 * resources.displayMetrics.density).toInt()
                })
            }
        }
    }

    private fun mostrarResumo() {
        val zerados = jogosCarregados.count { it.status.equals(FILTRO_ZERADO, true) || it.status.equals(STATUS_CONCLUIDO_ANTERIOR, true) }
        val jogando = jogosCarregados.count { it.status.equals(FILTRO_JOGANDO, true) }
        val horas = jogosCarregados.sumOf { it.horasJogadas ?: 0.0 }
        val progressos = jogosCarregados.mapNotNull { it.progresso }
        val media = if (progressos.isEmpty()) "—" else "${progressos.average().toInt()}%"
        DialogosGameTracker.exibir(this, "Resumo da coleção", alternativa = "Fechar") { corpo ->
            val linhas = listOf("${jogosCarregados.size} jogos", "$jogando jogando", "$zerados zerados",
                "${"%.1f".format(horas)} horas registradas", "$media de progresso médio")
            corpo.addView(TextView(this).apply {
                text = linhas.joinToString("\n")
                setLineSpacing(4 * resources.displayMetrics.density, 1f)
                setTextColor(getColor(R.color.texto))
            })
        }
    }

    /** Ícones dos chips de filtro (o tint é ajustado em atualizarChipsBiblioteca). */
    private fun aplicarIconesChips() {
        val ids = listOf(R.id.chipTodos, R.id.chipJogando, R.id.chipZerados, R.id.chipFavoritos)
        val icones = listOf(R.drawable.ic_gt_grid, R.drawable.ic_gt_gamepad,
            R.drawable.ic_gt_check_circle, R.drawable.ic_biblioteca_favorito)
        val lado = (16 * resources.displayMetrics.density).toInt()
        ids.forEachIndexed { i, id ->
            val chip = findViewById<TextView>(id)
            val d = androidx.core.content.ContextCompat.getDrawable(this, icones[i])?.mutate()
                ?.apply { setBounds(0, 0, lado, lado) }
            chip.setCompoundDrawablesRelative(d, null, null, null)
            chip.compoundDrawablePadding = (6 * resources.displayMetrics.density).toInt()
        }
    }

    private fun configurarChipsBiblioteca() {
        aplicarIconesChips()
        val ids = listOf(R.id.chipTodos, R.id.chipJogando, R.id.chipZerados, R.id.chipFavoritos)
        val filtros = listOf(FILTRO_TODOS, FILTRO_JOGANDO, FILTRO_ZERADO, FILTRO_FAVORITOS)
        ids.forEachIndexed { indice, id ->
            findViewById<TextView>(id).setOnClickListener {
                filtroStatusSelecionado = filtros[indice]
                atualizarChipsBiblioteca()
                renderizarLista()
            }
        }
        atualizarChipsBiblioteca()
    }

    private fun atualizarChipsBiblioteca() {
        val ids = listOf(R.id.chipTodos, R.id.chipJogando, R.id.chipZerados, R.id.chipFavoritos)
        val filtros = listOf(FILTRO_TODOS, FILTRO_JOGANDO, FILTRO_ZERADO, FILTRO_FAVORITOS)
        ids.forEachIndexed { indice, id ->
            val chip = findViewById<TextView>(id)
            val ativo = filtroStatusSelecionado == filtros[indice]
            chip.setBackgroundResource(if (ativo) R.drawable.bg_botao_principal else R.drawable.bg_gt_chip)
            val corChip = getColor(if (ativo) R.color.black else R.color.texto)
            chip.setTextColor(corChip)
            chip.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(corChip)
        }
    }

    private fun configurarFiltros() {
        val opcoes = listOf("Todos", "Jogando", "Pausado", "Zerado", "Quero jogar", "Favoritos")
        val valores = listOf(FILTRO_TODOS, FILTRO_JOGANDO, FILTRO_PAUSADO,
            FILTRO_ZERADO, FILTRO_QUERO_JOGAR, FILTRO_FAVORITOS)
        val botao = findViewById<View>(R.id.botaoFiltroUnico)
        botao.setOnClickListener {
            botao.animate().scaleX(.96f).scaleY(.96f).setDuration(80).withEndAction {
                botao.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            }.start()
            DialogosGameTracker.filtroBiblioteca(this, opcoes,
                valores.indexOf(filtroStatusSelecionado).coerceAtLeast(0)) { indice ->
                filtroStatusSelecionado = valores[indice]
                atualizarChipsBiblioteca()
                botao.contentDescription = "Filtrar jogos. Exibindo ${opcoes[indice]}"
                renderizarLista()
            }
        }
    }

    private fun confirmarExclusao(jogo: Jogo) {
        DialogosGameTracker.confirmar(this, getString(R.string.confirmar_exclusao_titulo),
            getString(R.string.confirmar_exclusao_mensagem, jogo.titulo),
            getString(R.string.excluir), sim = {
                lifecycleScope.launch {
                    try {
                        usuarioId?.let { uid ->
                            jogos.excluir(jogo.id, uid)
                            favoritos = favoritos - jogo.id
                            preferenciasFavoritos.edit().putStringSet(uid, favoritos).apply()
                            ImagemJogo.excluir(this@MainActivity, uid, jogo.id)
                        }
                        atualizarLista()
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(this@MainActivity,
                            "Falha ao excluir jogo.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            })
    }

    private fun oferecerImportacaoLegada(uid: String) {
        lifecycleScope.launch {
            try {
                if (jogos.legadosJaConfirmados(uid)) return@launch
                val quantidade = jogos.contarJogosSemConta()
                if (quantidade == 0) return@launch
                DialogosGameTracker.confirmar(this@MainActivity, "Jogos antigos encontrados",
                    "Foram encontrados $quantidade jogos locais sem conta Firebase vinculada. " +
                        "Importe apenas se forem seus. Importar para esta conta?",
                    "Importar", "Agora não", sim = {
                        lifecycleScope.launch {
                            try {
                                val total = jogos.importarJogosSemContaComConfirmacao(uid)
                                android.widget.Toast.makeText(this@MainActivity,
                                    "$total jogos antigos importados.", android.widget.Toast.LENGTH_LONG).show()
                                atualizarLista()
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(this@MainActivity,
                                    "Falha na importação. Seus dados locais foram preservados.",
                                    android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    })
            } catch (_: Exception) { /* a biblioteca continua funcional */ }
        }
    }

    private fun voltarAoLogin() {
        FirebaseAuth.getInstance().signOut()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    /** Tela virada para baixo: eixo Z negativo. Só dispara uma vez por gesto. */
    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        if (!getSharedPreferences("gt_config", MODE_PRIVATE).getBoolean("tilt_cards", true)) return
        val z = event.values[2]
        val agora = android.os.SystemClock.elapsedRealtime()
        // Exige cerca de meio segundo com a tela para baixo: evita disparos ao balançar.
        if (z > -3.0f) {
            telaVirada = false
            inicioVirada = 0L
            return
        }
        if (z > -8.0f || telaVirada || dialogoSugestao?.isShowing == true) {
            if (z > -8.0f) inicioVirada = 0L
            return
        }
        if (inicioVirada == 0L) inicioVirada = agora
        if (agora - inicioVirada >= 550L && agora - ultimaSugestao > 1800L) {
            telaVirada = true
            inicioVirada = 0L
            ultimaSugestao = agora
            sugerirJogo()
        }
    }

    private fun sugerirJogo() {
        if (usuarioId == null) return
        if (jogosCarregados.isEmpty()) {
            Toast.makeText(this, "Adicione jogos à Biblioteca para receber sugestões.",
                Toast.LENGTH_SHORT).show()
            return
        }
        val candidatos = jogosCarregados.filter { it.id != ultimoJogoSugerido }
            .ifEmpty { jogosCarregados }
        val sorteado = candidatos.random()
        ultimoJogoSugerido = sorteado.id

        val dialogo = DialogosGameTracker.exibir(this, "Jogo sorteado",
            "Você virou a tela para baixo. Que tal jogar?", "Ver detalhes", {
                startActivity(Intent(this, DetalhesJogoActivity::class.java)
                    .putExtra(DetalhesJogoActivity.EXTRA_ID_JOGO, sorteado.id))
            }, "Sortear outro", { sugerirJogo() }) { corpo ->
            corpo.addView(TextView(this).apply {
                text = sorteado.titulo
                setTextColor(getColor(R.color.texto))
                textSize = 16f
                val margem = (14 * resources.displayMetrics.density).toInt()
                setPadding(margem, margem, margem, margem)
                setBackgroundResource(R.drawable.bg_campo)
            })
        }
        dialogoSugestao = dialogo
        dialogo.setOnDismissListener {
            if (dialogoSugestao === dialogo) dialogoSugestao = null
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val FILTRO_FAVORITOS = "Favoritos"
        const val FILTRO_TODOS = "Todos"
        const val FILTRO_JOGANDO = "Jogando"
        const val FILTRO_PAUSADO = "Pausado"
        const val FILTRO_ZERADO = "Zerado"
        const val FILTRO_QUERO_JOGAR = "Quero jogar"
        const val STATUS_CONCLUIDO_ANTERIOR = "Concluído"
    }
}
