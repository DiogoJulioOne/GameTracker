package com.example.gametracker.telas

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.SocialRepository
import com.example.gametracker.utils.AvatarStorage
import com.example.gametracker.utils.DialogosGameTracker
import com.example.gametracker.utils.GrupoImagemStorage
import com.example.gametracker.utils.ImagemJogo
import com.example.gametracker.utils.MarcaGameTrackerView
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class GrupoDetalhesActivity : AppCompatActivity() {
    private enum class Aba(val rotulo: String) {
        GERAL("Geral"), CANAIS("Canais"), PARTIDAS("Partidas"), MEMBROS("Membros")
    }

    private val social = SocialRepository()
    private lateinit var grupoId: String
    private lateinit var painel: LinearLayout
    private lateinit var rolagem: ScrollView
    private lateinit var marca: LinearLayout
    private var atual: SocialRepository.DetalhesGrupo? = null
    private var aba = Aba.PARTIDAS
    private var consulta: Job? = null
    private var conteudo: Job? = null
    private val acoes = SocialRepository.ACOES
    private val seletorImagem = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) executar {
            val imagem = GrupoImagemStorage.prepararMiniatura(this@GrupoDetalhesActivity, uri)
            social.atualizarImagem(grupoId, imagem)
            carregar()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        grupoId = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        aba = Aba.values().firstOrNull { it.name == savedInstanceState?.getString("aba") } ?: Aba.PARTIDAS
        val raiz = coluna().apply {
            fitsSystemWindows = true
            setBackgroundResource(R.drawable.bg_tela_gametracker)
        }
        marca = linha().apply { gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0) }
        marca.addView(icone(R.drawable.ic_gt_gamepad, R.color.destaque), LinearLayout.LayoutParams(dp(29), dp(26)))
        marca.addView(MarcaGameTrackerView(this).apply { textSize = 20f }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        raiz.addView(marca, LinearLayout.LayoutParams(-1, dp(45)))
        rolagem = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        painel = coluna()
        rolagem.addView(painel)
        raiz.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(raiz)
        painel.addView(texto("Carregando grupo…", 14f, true).apply { gravity = Gravity.CENTER })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("aba", aba.name)
    }

    override fun onResume() {
        super.onResume()
        if (::painel.isInitialized) carregar()
    }

    private fun carregar() {
        consulta?.cancel()
        consulta = lifecycleScope.launch {
            try {
                val g = social.detalhesGrupo(grupoId)
                if (social.uid !in g.membros) { finish(); return@launch }
                atual = g
                desenhar(g)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (atual == null) {
                    painel.removeAllViews()
                    cartaoInfo("Não foi possível carregar o grupo", e.localizedMessage ?: "Confira a conexão.")
                    botao("Tentar novamente") { carregar() }
                } else toast(e.localizedMessage ?: "Não foi possível atualizar o grupo.")
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun linha() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun texto(valor: String, tamanho: Float, secundario: Boolean = false, negrito: Boolean = false) =
        TextView(this).apply {
            text = valor
            textSize = tamanho
            setTextColor(getColor(if (secundario) R.color.texto_secundario else R.color.texto))
            if (negrito) setTypeface(null, Typeface.BOLD)
        }

    private fun icone(recurso: Int, cor: Int) = ImageView(this).apply {
        setImageResource(recurso)
        setColorFilter(getColor(cor))
        scaleType = ImageView.ScaleType.FIT_CENTER
    }

    private fun imagemAcao(recurso: Int, descricao: String, agir: () -> Unit) =
        icone(recurso, R.color.texto).apply {
            contentDescription = descricao
            setPadding(dp(11), dp(11), dp(11), dp(11))
            isFocusable = true
            setOnClickListener { agir() }
        }

    private fun LinearLayout.inserir(filho: View, margem: Int = 0) {
        addView(filho, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(margem) })
    }

    private fun cartaoInfo(titulo: String, detalhe: String, pai: LinearLayout = painel): LinearLayout {
        val bloco = coluna().apply {
            setBackgroundResource(R.drawable.bg_card_detalhe)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            addView(texto(titulo, 15f, negrito = true))
            if (detalhe.isNotBlank()) inserir(texto(detalhe, 13f, true), 5)
        }
        pai.inserir(bloco, 8)
        return bloco
    }

    private fun botao(rotulo: String, agir: () -> Unit) {
        val b = texto(rotulo, 16f, negrito = true).apply {
            gravity = Gravity.CENTER
            minimumHeight = dp(45)
            setTextColor(getColor(R.color.black))
            setBackgroundResource(R.drawable.bg_botao_lilas_pill)
            isFocusable = true
            setOnClickListener { agir() }
        }
        painel.inserir(b, 14)
    }

    private fun desenhar(g: SocialRepository.DetalhesGrupo) {
        conteudo?.cancel()
        painel.removeAllViews()
        val partidas = aba == Aba.PARTIDAS
        val lateral = dp(if (partidas) 9 else 16)
        painel.setPadding(lateral, dp(3), lateral, dp(18))
        marca.gravity = if (partidas) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
        val barra = linha().apply {
            if (partidas) setBackgroundResource(R.drawable.bg_barra_topo)
        }
        barra.addView(imagemAcao(R.drawable.ic_gt_back, "Voltar") { finish() }, LinearLayout.LayoutParams(dp(44), dp(44)))
        barra.addView(texto(if (partidas) "Detalhes do grupo" else g.nome, 18f, negrito = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        barra.addView(imagemAcao(R.drawable.ic_gt_more_vertical, "Configurações do grupo", ::configuracoes),
            LinearLayout.LayoutParams(dp(44), dp(44)))
        painel.inserir(barra)
        if (partidas) cabecalhoPartidas(g) else cabecalhoSimples(g)
        val abas = linha().apply {
            if (partidas) setBackgroundResource(R.drawable.bg_abas_conversas)
            setPadding(dp(2), dp(3), dp(2), dp(3))
        }
        val opcoes = if (partidas) listOf(Aba.GERAL, Aba.CANAIS, Aba.PARTIDAS) else Aba.values().toList()
        opcoes.forEach { opcao ->
            val ativo = aba == opcao
            val tab = texto(opcao.rotulo, 13f, negrito = ativo).apply {
                gravity = Gravity.CENTER
                isSelected = ativo
                isFocusable = true
                setTextColor(getColor(if (ativo) R.color.black else R.color.texto))
                setBackgroundResource(if (ativo) R.drawable.bg_botao_lilas_pill else R.drawable.bg_gt_chip)
                setOnClickListener {
                    if (aba != opcao) {
                        aba = opcao
                        desenhar(g)
                        rolagem.scrollTo(0, 0)
                    }
                }
            }
            abas.addView(tab, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
        }
        painel.inserir(abas, 10)
        when (aba) {
            Aba.GERAL -> geral(g)
            Aba.CANAIS -> canais(g)
            Aba.MEMBROS -> membros(g)
            Aba.PARTIDAS -> partidas(g)
        }
    }

    private fun avatarGrupo(g: SocialRepository.DetalhesGrupo, grafico: Boolean): ImageView {
        val foto = ImageView(this).apply {
            if (grafico) {
                setImageResource(R.drawable.grupo_emblema)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(R.drawable.bg_circle)
                clipToOutline = true
            } else {
                setImageResource(R.drawable.ic_gt_gamepad)
                setColorFilter(getColor(R.color.destaque))
            }
            if (g.criadorId == social.uid) {
                contentDescription = "Alterar imagem do grupo"
                isFocusable = true
                setOnClickListener { seletorImagem.launch("image/*") }
            }
        }
        if (g.imagem.startsWith("inline:") || g.imagem.startsWith("storage:")) {
            foto.clearColorFilter()
            foto.setBackgroundResource(R.drawable.bg_circle)
            foto.clipToOutline = true
            foto.scaleType = ImageView.ScaleType.CENTER_CROP
            lifecycleScope.launch { AvatarStorage.mostrar(this@GrupoDetalhesActivity, foto, g.imagem, fotoDeGrupo = true) }
        }
        return foto
    }

    private fun cabecalhoSimples(g: SocialRepository.DetalhesGrupo) {
        painel.inserir(texto("${g.membros.size} membros · Grupo ${if (g.publico) "público" else "privado"}", 13f, true))
        val card = linha().apply {
            setBackgroundResource(R.drawable.bg_card_detalhe)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            minimumHeight = dp(101)
        }
        card.addView(avatarGrupo(g, false), LinearLayout.LayoutParams(dp(59), dp(58)))
        val titulos = coluna().apply {
            addView(texto(g.nome, 17f, negrito = true))
            inserir(texto(g.jogo.ifBlank { "Comunidade gamer" }, 13f, true), 5)
        }
        card.addView(titulos, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(18) })
        painel.inserir(card, 12)
    }

    private fun cabecalhoPartidas(g: SocialRepository.DetalhesGrupo) {
        val card = FrameLayout(this).apply { setBackgroundResource(R.drawable.grupo_fundo_arte); clipToOutline = true }
        card.addView(ImageView(this).apply {
            setImageResource(R.drawable.grupo_arte_montanhas)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, FrameLayout.LayoutParams(-1, dp(87)))
        card.addView(View(this).apply { setBackgroundResource(R.drawable.grupo_degrade) }, FrameLayout.LayoutParams(-1, dp(88)))
        val dados = coluna().apply { setPadding(dp(12), dp(51), dp(12), dp(11)) }
        val linha = linha()
        linha.addView(avatarGrupo(g, true), LinearLayout.LayoutParams(dp(73), dp(73)))
        val info = coluna()
        info.addView(texto(g.nome, 21f, negrito = true).apply { setTextColor(getColor(R.color.white)) })
        info.inserir(texto("${g.membros.size} membros", 13f).apply { setTextColor(0xffe9d8ef.toInt()) }, 2)
        val cargos = linha()
        fun etiqueta(valor: String, gerencia: Boolean) = texto(valor, 11f, negrito = true).apply {
            setTextColor(if (gerencia) 0xff87f2c1.toInt() else 0xffefd1ff.toInt())
            setBackgroundResource(if (gerencia) R.drawable.bg_gt_badge_green else R.drawable.bg_gt_badge_violet)
            setPadding(dp(6), dp(3), dp(6), dp(3))
        }
        cargos.addView(etiqueta(social.cargoDoUsuario(g).replaceFirstChar { it.uppercase() }, false))
        if (social.pode(g, "organizarPartidas")) cargos.addView(etiqueta("Pode organizar partidas", true),
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(4) })
        info.inserir(cargos, 5)
        linha.addView(info, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
        dados.inserir(linha)
        if (g.descricao.isNotBlank()) dados.inserir(texto(g.descricao, 13f).apply { setTextColor(0xffe9d8ef.toInt()) }, 7)
        card.addView(dados)
        painel.inserir(card, 9)
    }

    private fun geral(g: SocialRepository.DetalhesGrupo) {
        cartaoInfo("Sobre o grupo", g.descricao.ifBlank { g.jogo.ifBlank { "Comunidade gamer" } })
        cartaoInfo("Visibilidade", if (g.publico) "Público · qualquer jogador pode encontrar." else "Privado · acesso por convite.")
        val criador = cartaoInfo("Comunidade", "${g.membros.size} membros · ${g.jogo.ifBlank { "Jogos diversos" }}")
        val nome = texto(if (g.criadorId == social.uid) "Criado por você" else "", 12f, true)
        criador.inserir(nome, 3)
        if (g.criadorId != social.uid && g.criadorId.isNotBlank()) conteudo = lifecycleScope.launch {
            val perfil = social.perfilPublico(g.criadorId)
            nome.text = perfil?.let { "Criado por ${it.nome}" } ?: "Criador do grupo"
        }
        cartaoInfo("Permissões", "Seu cargo: ${social.cargoDoUsuario(g)}. O criador e os cargos autorizados podem organizar partidas.")
        botao("Configurações do grupo", ::configuracoes)
    }

    private fun canais(g: SocialRepository.DetalhesGrupo) {
        val lista = coluna()
        painel.inserir(lista, 5)
        cartaoInfo("# geral", "Conversa geral da comunidade", lista).apply {
            isFocusable = true
            setOnClickListener { abrirChat(null, "geral") }
        }
        conteudo = lifecycleScope.launch {
            try {
                val cargo = social.cargoDoUsuario(g)
                social.listarCanais(grupoId).filter {
                    it.cargosPermitidos.isEmpty() || cargo == "dono" || cargo in it.cargosPermitidos
                }.forEach { canal ->
                    val row = linha().apply {
                        setBackgroundResource(R.drawable.bg_card_detalhe)
                        setPadding(dp(14), dp(9), dp(6), dp(9))
                        isFocusable = true
                        setOnClickListener { abrirChat(canal.id, canal.nome) }
                    }
                    val dados = coluna().apply {
                        addView(texto("# ${canal.nome}", 15f, negrito = true))
                        if (canal.descricao.isNotBlank()) inserir(texto(canal.descricao, 12f, true), 4)
                    }
                    row.addView(dados, LinearLayout.LayoutParams(0, -2, 1f))
                    if (social.pode(g, "gerenciarCanais")) {
                        row.addView(imagemAcao(R.drawable.ic_gt_more_vertical, "Gerenciar canal ${canal.nome}") { gerenciarCanal(canal) },
                            LinearLayout.LayoutParams(dp(42), dp(42)))
                        row.setOnLongClickListener { gerenciarCanal(canal); true }
                    }
                    lista.inserir(row, 6)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { lista.inserir(texto("Não foi possível carregar os canais.", 13f, true), 8) }
        }
        if (social.pode(g, "criarCanais")) botao("+ Criar canal", ::criarCanal)
    }

    private fun membros(g: SocialRepository.DetalhesGrupo) {
        val lista = coluna()
        painel.inserir(lista, 3)
        val linhas = g.membros.map { id ->
            val row = linha().apply {
                setBackgroundResource(R.drawable.bg_card_detalhe)
                setPadding(dp(11), dp(6), dp(6), dp(6))
                minimumHeight = dp(58)
                if (id != social.uid) {
                    isFocusable = true
                    setOnClickListener { verPerfil(id) }
                }
            }
            val avatar = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(R.drawable.bg_circle)
                clipToOutline = true
            }
            row.addView(avatar, LinearLayout.LayoutParams(dp(42), dp(42)))
            val nome = texto(if (id == social.uid) "Você" else "Jogador", 15f, negrito = true)
            val dados = coluna().apply {
                addView(nome)
                inserir(texto(social.cargoDoUsuario(g, id).replaceFirstChar { it.uppercase() }, 12f, true), 3)
            }
            row.addView(dados, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(9) })
            if (id != social.uid && id != g.criadorId && (g.criadorId == social.uid || social.pode(g, "removerMembros"))) {
                row.addView(imagemAcao(R.drawable.ic_gt_more_vertical, "Gerenciar membro") { opcoesMembro(g, id) },
                    LinearLayout.LayoutParams(dp(42), dp(42)))
                row.setOnLongClickListener { opcoesMembro(g, id); true }
            }
            lista.inserir(row, 6)
            Triple(id, nome, avatar)
        }
        conteudo = lifecycleScope.launch {
            for ((id, nome, avatar) in linhas) {
                try {
                    val perfil = social.perfilPublico(id)
                    if (perfil != null) nome.text = perfil.nome
                    AvatarStorage.mostrar(this@GrupoDetalhesActivity, avatar, perfil?.avatar.orEmpty())
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { AvatarStorage.mostrar(this@GrupoDetalhesActivity, avatar, "") }
            }
        }
        if (social.pode(g, "convidar")) botao("Convidar jogador", ::convidar)
    }

    private fun verPerfil(id: String) {
        startActivity(Intent(this, PerfilPublicoActivity::class.java).putExtra(PerfilPublicoActivity.EXTRA_UID, id))
    }

    private fun partidas(g: SocialRepository.DetalhesGrupo) {
        val titulo = texto("Partidas do grupo", 17f, negrito = true)
        painel.inserir(titulo, 13)
        val lista = coluna()
        painel.inserir(lista, 4)
        conteudo = lifecycleScope.launch {
            try {
                val jogos = social.listarPartidas(grupoId)
                titulo.text = "Partidas do grupo (${jogos.size})"
                if (jogos.isEmpty()) cartaoInfo("Nenhuma partida agendada", "As partidas deste grupo aparecem aqui.", lista)
                val organizadores = mutableMapOf<String, String>()
                jogos.forEach { p ->
                    val jogo = p["jogo"] as? String ?: "Partida"
                    val horario = p["horario"] as? String ?: ""
                    val confirmados = (p["confirmados"] as? List<*>).orEmpty()
                    val vagas = (p["vagas"] as? Number)?.toInt() ?: 0
                    val confirmou = social.uid in confirmados
                    val cheia = confirmados.size >= vagas
                    val row = linha().apply {
                        setBackgroundResource(R.drawable.bg_card_detalhe)
                        setPadding(dp(8), dp(8), dp(8), dp(8))
                        isFocusable = true
                    }
                    val capa = ImageView(this@GrupoDetalhesActivity).apply {
                        setBackgroundResource(R.drawable.bg_miniatura_clip)
                        clipToOutline = true
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        if (!ImagemJogo.mostrarCatalogo(this, jogo)) {
                            setImageResource(R.drawable.ic_gt_gamepad)
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                        }
                    }
                    row.addView(capa, LinearLayout.LayoutParams(dp(64), dp(68)))
                    val dados = coluna()
                    val cab = linha()
                    cab.addView(texto(jogo, 15f, negrito = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END },
                        LinearLayout.LayoutParams(0, -2, 1f))
                    cab.addView(texto(if (confirmou) "Confirmada" else if (cheia) "Lotada" else "Aberta", 10f, negrito = true).apply {
                        setBackgroundResource(if (confirmou) R.drawable.bg_gt_badge_green else R.drawable.bg_gt_badge_violet)
                        setPadding(dp(5), dp(3), dp(5), dp(3))
                    })
                    dados.inserir(cab)
                    dados.inserir(texto(horario, 13f, true), 4)
                    val organizador = p["organizadorId"] as? String
                    val rodape = texto("${confirmados.size}/$vagas vagas", 12f, true)
                    dados.inserir(rodape, 5)
                    row.addView(dados, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(9) })
                    lista.inserir(row, 7)
                    row.setOnClickListener {
                        val descricao = (p["descricao"] as? String).orEmpty()
                        val conteudo = listOf(jogo, horario, descricao, "${confirmados.size} de $vagas vagas preenchidas.")
                            .filter { it.isNotBlank() }.joinToString("\n")
                        if (confirmou || cheia) {
                            DialogosGameTracker.exibir(this@GrupoDetalhesActivity, jogo,
                                conteudo + if (confirmou) "\nSua participação está confirmada." else "\nA partida está lotada.",
                                alternativa = "Fechar")
                        } else DialogosGameTracker.confirmar(this@GrupoDetalhesActivity, "Participar da partida?", conteudo, "Confirmar vaga", sim = {
                            executar { social.confirmarPartida(grupoId, p["id"].toString()); carregar() }
                        })
                    }
                    if (!organizador.isNullOrBlank()) {
                        val nome = if (organizador == social.uid) "você" else organizadores[organizador] ?: try {
                            social.perfilPublico(organizador)?.nome
                        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                        if (nome != null) {
                            organizadores[organizador] = nome
                            rodape.text = "Por $nome   ·   ${confirmados.size}/$vagas vagas"
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { lista.inserir(texto("Não foi possível carregar as partidas.", 13f, true), 8) }
        }
        if (social.pode(g, "organizarPartidas")) botao("Organizar partida", ::criarPartida)
        painel.inserir(texto("Apenas o criador e os cargos autorizados podem organizar partidas.", 12f, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), 0, dp(12), 0)
        }, 8)
    }
    private fun configuracoes() {
        val g = atual ?: return
        val opcoes = mutableListOf("${if (g.publico) "🌐 Público" else "🔒 Privado"} (informação)", "🔕 Silenciar / reativar")
        if (g.criadorId == social.uid) {
            opcoes.addAll(listOf("🖼 Alterar imagem do grupo", "✏ Editar informações", "🌐 Alterar público / privado",
                "🛡 Gerenciar cargos", "⚙ Permissões dos cargos", "🗑 Excluir grupo"))
        }
        DialogosGameTracker.menu(this, "Configurações do grupo", opcoes) { pos ->
            when (opcoes[pos]) {
                "🔕 Silenciar / reativar" -> alternarSilencio()
                "🖼 Alterar imagem do grupo" -> seletorImagem.launch("image/*")
                "✏ Editar informações" -> editarInformacoes(g)
                "🌐 Alterar público / privado" -> alterarPrivacidade(g)
                "🛡 Gerenciar cargos" -> escolherMembroCargo(g)
                "⚙ Permissões dos cargos" -> configurarPermissoes()
                "🗑 Excluir grupo" -> confirmar("Excluir definitivamente?",
                    "O grupo, seus canais, mensagens e partidas serão apagados. Esta ação não pode ser desfeita.") {
                    executar { social.excluirGrupo(grupoId); finish() }
                }
            }
        }
    }


    private fun alternarSilencio() = executar {
        val silenciado = social.grupoSilenciado(grupoId)
        DialogosGameTracker.confirmar(this@GrupoDetalhesActivity, "Notificações",
            if (silenciado) "O grupo está silenciado. Deseja reativar os avisos?" else "Deseja silenciar este grupo?",
            if (silenciado) "Reativar" else "Silenciar", sim = {
                executar { social.silenciarGrupo(grupoId, !silenciado); toast("Preferência salva") }
            })
    }


    private fun editarInformacoes(g: SocialRepository.DetalhesGrupo) {
        DialogosGameTracker.formulario(this, "Editar informações", listOf(
            DialogosGameTracker.Campo("Nome", g.nome),
            DialogosGameTracker.Campo("Descrição", g.descricao),
            DialogosGameTracker.Campo("Jogo principal", g.jogo)
        )) { campos -> executar {
            social.atualizarInformacoes(grupoId, campos[0], campos[1], campos[2]); carregar()
        } }
    }


    private fun alterarPrivacidade(g: SocialRepository.DetalhesGrupo) {
        DialogosGameTracker.unica(this, "Visibilidade do grupo",
            listOf("Público — aparece nas pesquisas", "Privado — apenas convidados"),
            if (g.publico) 0 else 1) { indice ->
            executar { social.alterarPrivacidade(grupoId, indice == 0); carregar() }
        }
    }


    private fun escolherMembroCargo(g: SocialRepository.DetalhesGrupo) {
        val outros = g.membros.filter { it != g.criadorId }
        if (outros.isEmpty()) { toast("Ainda não há outros participantes."); return }
        executar {
            val nomes = outros.map { id ->
                (social.perfilPublico(id)?.nome ?: id.take(10)) + " · " + social.cargoDoUsuario(g, id)
            }
            DialogosGameTracker.menu(this@GrupoDetalhesActivity, "Escolha o participante", nomes) { i ->
                escolherCargo(outros[i])
            }
        }
    }


    private fun escolherCargo(membro: String) {
        val cargos = SocialRepository.CARGOS
        DialogosGameTracker.menu(this, "Atribuir cargo", cargos.map { it.replaceFirstChar(Char::uppercase) }) { i ->
            executar { social.atribuirCargo(grupoId, membro, cargos[i]); carregar() }
        }
    }


    private fun configurarPermissoes() {
        val nomes = acoes.values.toList()
        DialogosGameTracker.menu(this, "Permissões dos cargos", nomes) { indice ->
            val chave = acoes.keys.elementAt(indice)
            executar {
                val g = social.detalhesGrupo(grupoId)
                val permitidos = (g.permissoes[chave] ?: SocialRepository.PERMISSOES_INICIAIS[chave]).orEmpty()
                val cargos = if (chave == "organizarPartidas")
                    listOf("administrador", "moderador") else SocialRepository.CARGOS
                val marcados = cargos.map { it in permitidos &&
                    (chave != "organizarPartidas" || "membro" !in permitidos) }.toBooleanArray()
                DialogosGameTracker.multipla(this@GrupoDetalhesActivity, nomes[indice],
                    cargos.map { it.replaceFirstChar(Char::uppercase) }, marcados,
                    "O dono sempre tem permissão. Selecione os outros cargos autorizados.") { escolhas ->
                    executar {
                        cargos.forEachIndexed { pos, cargo ->
                            social.mudarPermissao(grupoId, chave, cargo, escolhas[pos])
                        }
                        carregar()
                    }
                }
            }
        }
    }


    private fun opcoesMembro(g: SocialRepository.DetalhesGrupo, membro: String) {
        val opcoes = mutableListOf<String>()
        if (g.criadorId == social.uid) opcoes.add("Alterar cargo")
        if (social.pode(g, "removerMembros")) opcoes.add("Remover participante")
        DialogosGameTracker.menu(this, "Gerenciar participante", opcoes) { i ->
            when (opcoes[i]) {
                "Alterar cargo" -> escolherCargo(membro)
                "Remover participante" -> confirmar("Remover participante?", "Ele perderá acesso aos canais.") {
                    executar { social.removerMembro(grupoId, membro); carregar() }
                }
            }
        }
    }


    private fun criarCanal() {
        DialogosGameTracker.formulario(this, "Criar canal de texto", listOf(
            DialogosGameTracker.Campo("Nome do canal (ex: procurando-time)"),
            DialogosGameTracker.Campo("Descrição (opcional)")
        ), acao = "Avançar", subtitulo = "Defina o nome e depois escolha quem poderá acessar.") { valores ->
            DialogosGameTracker.multipla(this, "Acesso ao novo canal",
                listOf("Administrador", "Moderador", "Membro"), BooleanArray(3),
                "Sem cargos selecionados, o canal será público para os membros do grupo.") { marcados ->
                confirmarCriarCanal(valores[0], valores[1],
                    SocialRepository.CARGOS.filterIndexed { i, _ -> marcados[i] })
            }
        }
    }


    private fun confirmarCriarCanal(nome: String, desc: String, cargos: List<String>) = executar {
        social.criarCanal(grupoId, nome, desc, cargos); carregar()
    }

    private fun gerenciarCanal(c: SocialRepository.Canal) {
        DialogosGameTracker.menu(this, "Canal #${c.nome}",
            listOf("Renomear", "Definir quem pode acessar", "Excluir canal")) { escolha ->
            when (escolha) {
                0 -> DialogosGameTracker.formulario(this, "Renomear canal",
                    listOf(DialogosGameTracker.Campo("Novo nome", c.nome))) { valores ->
                    executar { social.renomearCanal(grupoId, c.id, valores[0]); carregar() }
                }
                1 -> {
                    val marcados = SocialRepository.CARGOS.map { it in c.cargosPermitidos }.toBooleanArray()
                    DialogosGameTracker.multipla(this, "Acesso ao canal",
                        listOf("Administrador", "Moderador", "Membro"), marcados,
                        "Sem cargos selecionados, todos os membros poderão acessar.") { escolhas ->
                        executar {
                            social.configurarAcessoCanal(grupoId, c.id,
                                SocialRepository.CARGOS.filterIndexed { i, _ -> escolhas[i] })
                            carregar()
                        }
                    }
                }
                else -> confirmar("Excluir canal?", "As mensagens deste canal serão apagadas.") {
                    executar { social.excluirCanal(grupoId, c.id); carregar() }
                }
            }
        }
    }


    private fun abrirChat(canalId: String?, nomeCanal: String) {
        startActivity(Intent(this, ChatActivity::class.java)
            .putExtra(ChatActivity.EXTRA_GRUPO_ID, grupoId)
            .putExtra(ChatActivity.EXTRA_CANAL_ID, canalId)
            .putExtra(ChatActivity.EXTRA_NOME, "# $nomeCanal"))
    }

    private fun criarPartida() {
        DialogosGameTracker.formulario(this, "Organizar partida", listOf(
            DialogosGameTracker.Campo("Jogo"),
            DialogosGameTracker.Campo("Data e horário"),
            DialogosGameTracker.Campo("Vagas", "4", numerico = true),
            DialogosGameTracker.Campo("Descrição (opcional)")
        ), acao = "Criar partida", subtitulo = "Defina o jogo e o horário da partida.") { valores ->
            executar {
                social.organizarPartida(grupoId, valores[0], valores[1], valores[2].toIntOrNull() ?: 0, valores[3])
                carregar()
            }
        }
    }

    private fun convidar() = executar {
        val snap = FirebaseFirestore.getInstance().collection("amizades")
            .whereArrayContains("participantes", social.uid).get().await()
        val amigos = snap.documents.mapNotNull { doc ->
            val id = (doc.get("participantes") as? List<*>)?.filterIsInstance<String>()
                ?.firstOrNull { it != social.uid } ?: return@mapNotNull null
            val perfil = social.perfilPublico(id)
            Triple(id, perfil?.nome ?: "Jogador", perfil?.nickname.orEmpty())
        }
        if (amigos.isEmpty()) {
            toast("Você ainda não tem amigos para convidar.")
            return@executar
        }
        val tela = this@GrupoDetalhesActivity
        var janela: androidx.appcompat.app.AlertDialog? = null
        janela = DialogosGameTracker.exibir(tela, "Convidar jogador",
            "Busque um amigo e toque no nome para confirmar o convite.", alternativa = "Voltar") { corpo ->
            val busca = EditText(tela).apply {
                hint = "Buscar amigo por nickname"
                setSingleLine()
                setPadding(dp(12), 0, dp(12), 0)
                setBackgroundResource(R.drawable.bg_campo)
            }
            corpo.inserir(busca)
            val linhas = amigos.map { (id, nome, nickname) ->
                val label = if (nickname.isBlank()) nome else "$nome  ·  @$nickname"
                val linha = cartaoInfo(label, "Convidar", corpo)
                linha.isFocusable = true
                linha.setOnClickListener {
                    janela?.dismiss()
                    DialogosGameTracker.confirmar(tela, "Convidar jogador", label, "Enviar convite", sim = {
                        executar { social.convidar(grupoId, id); toast("Convite enviado!") }
                    })
                }
                Triple(nome, nickname, linha)
            }
            busca.doAfterTextChanged { consulta ->
                val termo = consulta.toString().trim().removePrefix("@")
                linhas.forEach { (nome, nickname, linha) ->
                    linha.visibility = if (nome.contains(termo, true) || nickname.contains(termo, true)) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun confirmar(titulo: String, mensagem: String, acao: () -> Unit) {
        DialogosGameTracker.confirmar(this, titulo, mensagem, sim = acao)
    }


    private fun executar(acao: suspend () -> Unit) {
        lifecycleScope.launch {
            try { acao() } catch (e: Exception) {
                toast(e.localizedMessage ?: "Não foi possível concluir a operação.")
            }
        }
    }
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    companion object {
        const val EXTRA_ID = "grupo_id"
        const val EXTRA_NOME = "grupo_nome"
        const val EXTRA_CRIADOR = "grupo_criador"
    }
}

