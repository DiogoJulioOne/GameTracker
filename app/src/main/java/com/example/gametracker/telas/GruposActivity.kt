package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ImageView
import com.example.gametracker.utils.AvatarStorage
import android.widget.TextView
import android.widget.Toast
import com.example.gametracker.utils.DialogosGameTracker
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.BottomNavigationHelper
import com.example.gametracker.R
import com.example.gametracker.dados.SocialRepository
import kotlinx.coroutines.launch
import android.view.View
import android.view.inputmethod.InputMethodManager

class GruposActivity : AppCompatActivity() {
    private val social = SocialRepository()
    private lateinit var lista: LinearLayout
    private lateinit var busca: EditText
    private var somenteMeus = false
    private var grupos = emptyList<SocialRepository.Grupo>()
    private var meus = emptySet<String>()
    private var convites = emptyList<SocialRepository.Convite>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_grupos)
        BottomNavigationHelper.configurar(this, BottomNavigationHelper.BottomTab.GRUPOS)
        lista = findViewById(R.id.listaGrupos)
        busca = findViewById(R.id.pesquisaGrupos)
        com.example.gametracker.utils.CabecalhoGameTracker.configurar(this)
        findViewById<View>(R.id.botaoCriarGrupo).setOnClickListener { criarGrupo() }
        somenteMeus = savedInstanceState?.getBoolean("meus") == true
        findViewById<View>(R.id.filtroListaGrupo).setOnClickListener {
            DialogosGameTracker.unica(this, "Filtrar grupos", listOf("Todos os grupos", "Meus grupos"),
                if (somenteMeus) 1 else 0) { escolha ->
                somenteMeus = escolha == 1
                desenhar()
            }
        }
        busca.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { desenhar() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("meus", somenteMeus)
    }

    override fun onResume() { super.onResume(); carregar() }
    private fun carregar() {
        lista.removeAllViews()
        aviso("Carregando comunidades...")
        lifecycleScope.launch {
            try {
                grupos = social.listarGrupos()
                meus = social.meusGrupos().map { it.id }.toSet()
                desenhar()
                mostrarConvites()
            } catch (_: Exception) { lista.removeAllViews(); aviso("Não foi possível carregar os grupos.") }
        }
    }


    override fun onPause() {
        busca.clearFocus()

        val raiz = findViewById<View>(android.R.id.content)
        raiz.isFocusableInTouchMode = true
        raiz.requestFocus()

        val teclado = getSystemService(INPUT_METHOD_SERVICE)
                as InputMethodManager

        teclado.hideSoftInputFromWindow(
            busca.windowToken,
            0
        )

        super.onPause()
    }

    private fun mostrarConvites() {
        lifecycleScope.launch {
            try {
                convites = social.listarConvites()
                desenhar()
            } catch (_: Exception) { }
        }
    }
    private fun desenharConvites() {
        convites.forEach { convite ->
            val conviteCard = TextView(this).apply {
                text = "✉ Convite para ${convite.nomeGrupo}\nToque para aceitar ou recusar"
                textSize = 16f
                setTextColor(getColor(R.color.texto))
                setBackgroundResource(R.drawable.bg_card_jogo)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                setOnClickListener {
                    DialogosGameTracker.confirmar(this@GruposActivity, "Convite para grupo",
                        "Você recebeu um convite para participar de ${convite.nomeGrupo}.", "Aceitar", "Recusar",
                        sim = { responder(convite, true) }, nao = { responder(convite, false) })
                }
            }
            lista.addView(conviteCard, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            })
        }
    }
    private fun responder(convite: SocialRepository.Convite, aceitar: Boolean) {
        lifecycleScope.launch {
            try { social.responderConvite(convite, aceitar); carregar() }
            catch (_: Exception) { avisoToast("Não foi possível responder ao convite.") }
        }
    }

    private fun desenhar() {
        if (!::lista.isInitialized) return
        lista.removeAllViews()
        desenharConvites()
        val termo = busca.text.toString().trim()
        val mostrados = grupos.filter { (!somenteMeus || it.id in meus) &&
            (termo.isBlank() || it.nome.contains(termo, true) || it.jogo.contains(termo, true)) }
        if (mostrados.isEmpty()) { aviso(if (somenteMeus) "Você ainda não entrou em nenhum grupo." else "Nenhum grupo encontrado."); return }

        val formato = java.text.NumberFormat.getIntegerInstance(java.util.Locale("pt", "BR"))
        mostrados.forEach { g ->
            val participando = g.id in meus
            val cartao = layoutInflater.inflate(R.layout.item_grupo, lista, false)
            val tema = (g.nome + " " + g.jogo).lowercase()
            val arte = when {
                "valorant" in tema -> R.drawable.grupo_arte_equipe
                "souls" in tema || "elden" in tema -> R.drawable.grupo_arte_fantasia
                "fps" in tema || "competitiv" in tema -> R.drawable.grupo_arte_competitivo
                "casua" in tema -> R.drawable.grupo_arte_casual
                else -> R.drawable.gt_banner_grupos
            }
            cartao.findViewById<ImageView>(R.id.arteGrupo).setImageResource(arte)

            cartao.findViewById<TextView>(R.id.textoNomeGrupo).text = g.nome
            cartao.findViewById<TextView>(R.id.textoDescricaoGrupo).text =
                g.descricao.ifBlank { g.jogo.ifBlank { "Comunidade gamer" } }
            val privacidade = cartao.findViewById<TextView>(R.id.textoChipPrivacidade)
            privacidade.text = if (g.publico) "Público" else "Privado"
            iconeChip(privacidade, if (g.publico) R.drawable.ic_gt_globe else R.drawable.ic_gt_lock)
            val membros = cartao.findViewById<TextView>(R.id.textoChipMembros)
            membros.text = if (g.membros == 1) "1 membro" else "${formato.format(g.membros)} membros"
            iconeChip(membros, R.drawable.ic_gt_groups)
            val jogo = cartao.findViewById<TextView>(R.id.textoChipJogo)
            jogo.text = g.jogo
            if (g.jogo.isNotBlank()) iconeChip(jogo, R.drawable.ic_gt_gamepad)

            val capa = cartao.findViewById<ImageView>(R.id.imagemGrupo)
            if (g.imagem.startsWith("storage:") || g.imagem.startsWith("inline:")) {
                capa.setPadding(0, 0, 0, 0)
                capa.imageTintList = null
                lifecycleScope.launch { AvatarStorage.mostrar(this@GruposActivity, capa, g.imagem, fotoDeGrupo = true) }
            }

            val entrar = cartao.findViewById<TextView>(R.id.botaoEntrarGrupo)
            entrar.text = if (participando) "Abrir" else "Entrar"
            val abrirGrupo = {
                if (participando) abrir(g) else DialogosGameTracker.confirmar(
                    this@GruposActivity, "Participar de ${g.nome}?", "Entrar nesta comunidade?", "Entrar",
                    sim = {
                        lifecycleScope.launch {
                            try { social.participar(g.id); carregar() }
                            catch (e: Exception) { avisoToast(e.localizedMessage ?: "Não foi possível participar.") }
                        }
                    })
            }
            entrar.setOnClickListener { abrirGrupo() }
            cartao.setOnClickListener { abrirGrupo() }
            lista.addView(cartao, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(7)
            })
        }
    }
    private fun iconeChip(label: TextView, recurso: Int) {
        val icone = getDrawable(recurso)?.mutate() ?: return
        icone.setBounds(0, 0, dp(12), dp(12))
        icone.setTint(getColor(R.color.white))
        label.setCompoundDrawablesRelative(icone, null, null, null)
        label.compoundDrawablePadding = dp(3)
    }

    private fun abrir(g: SocialRepository.Grupo) {
        startActivity(Intent(this, GrupoDetalhesActivity::class.java)
            .putExtra(GrupoDetalhesActivity.EXTRA_ID, g.id)
            .putExtra(GrupoDetalhesActivity.EXTRA_NOME, g.nome)
            .putExtra(GrupoDetalhesActivity.EXTRA_CRIADOR, g.criadorId))
    }
    private fun criarGrupo() {
        lateinit var nome: EditText
        lateinit var descricao: EditText
        lateinit var jogo: EditText
        val visibilidade = booleanArrayOf(true, false)
        DialogosGameTracker.exibir(this, "Criar grupo", "Monte sua comunidade gamer.", "Criar grupo", {
            lifecycleScope.launch {
                try {
                    social.criarGrupo(nome.text.toString(), descricao.text.toString(), jogo.text.toString(), visibilidade[0])
                    carregar()
                } catch (e: Exception) { avisoToast(e.localizedMessage ?: "Não foi possível criar o grupo.") }
            }
        }) { corpo ->
            val campos = CamposGrupo(this, corpo)
            nome = campos.entrada("Nome do grupo")
            descricao = campos.entrada("Descrição")
            jogo = campos.entrada("Jogo principal")
            campos.escolha("Visibilidade", listOf("Público", "Privado"), visibilidade, false)
        }
    }
    private fun aviso(msg: String) { lista.addView(TextView(this).apply {
        text = msg; textSize = 15f; setTextColor(getColor(R.color.texto_secundario))
        setPadding(dp(12), dp(22), dp(12), dp(22))
    }) }
    private fun avisoToast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
