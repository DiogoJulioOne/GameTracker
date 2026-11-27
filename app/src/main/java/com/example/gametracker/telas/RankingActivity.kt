package com.example.gametracker.telas

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.PontuacaoRanking
import com.example.gametracker.dados.RankingRepository
import com.example.gametracker.utils.DialogosGameTracker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat

class RankingActivity : AppCompatActivity() {
    private val repository = RankingRepository()
    private val formato = NumberFormat.getIntegerInstance()
    private lateinit var lista: LinearLayout
    private lateinit var adicionar: View
    private var ocupado = false
    private var formulario: AlertDialog? = null
    private var idEdicao: String? = null
    private var nomeEdicao: EditText? = null
    private var pontosEdicao: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ranking)
        lista = findViewById(R.id.listaRanking)
        adicionar = findViewById(R.id.adicionarPontuacao)
        findViewById<View>(R.id.buttonVoltarRanking).setOnClickListener { finish() }
        adicionar.setOnClickListener { abrirFormulario(null, "", "0") }
        carregarRanking()
        if (savedInstanceState?.getBoolean("formulario") == true) {
            abrirFormulario(savedInstanceState.getString("id"), savedInstanceState.getString("nome").orEmpty(),
                savedInstanceState.getString("pontos").orEmpty())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (formulario?.isShowing == true) {
            outState.putBoolean("formulario", true)
            outState.putString("id", idEdicao)
            outState.putString("nome", nomeEdicao?.text?.toString())
            outState.putString("pontos", pontosEdicao?.text?.toString())
        }
    }

    private fun aviso(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun executar(sucesso: String, falhou: () -> Unit = {}, bloco: suspend (String) -> Unit) {
        if (ocupado) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: run {
            aviso("Sua sessão expirou. Entre novamente.")
            return
        }
        ocupado = true
        adicionar.isEnabled = false
        lifecycleScope.launch {
            try {
                bloco(uid)
                aviso(sucesso)
                carregarRanking()
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (e: Exception) {
                aviso("Falha ao salvar: ${e.localizedMessage ?: "verifique sua conexão"}")
                falhou()
            } finally {
                ocupado = false
                adicionar.isEnabled = true
            }
        }
    }

    private fun carregarRanking() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            try {
                val resultados = repository.listar(uid)
                lista.removeAllViews()
                if (resultados.isEmpty()) {
                    lista.addView(TextView(this@RankingActivity).apply {
                        text = "Nenhuma pontuação registrada."
                        setTextColor(getColor(R.color.texto_secundario))
                    })
                }
                resultados.forEachIndexed { posicao, item -> criarLinha(posicao + 1, item) }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (e: Exception) {
                aviso("Não foi possível carregar o ranking: ${e.localizedMessage ?: "erro de conexão"}")
            }
        }
    }

    private fun criarLinha(posicao: Int, item: PontuacaoRanking) {
        val linha = layoutInflater.inflate(R.layout.item_biblioteca_pontuacao, lista, false)
        linha.findViewById<TextView>(R.id.posicaoRanking).text = posicao.toString().padStart(2, '0')
        linha.findViewById<TextView>(R.id.inicialRanking).text = item.nome.trim().take(1).uppercase()
        linha.findViewById<TextView>(R.id.nomeRanking).text = item.nome
        linha.findViewById<TextView>(R.id.pontosRanking).text = "${formato.format(item.pontos)} pontos"
        linha.findViewById<View>(R.id.opcoesRanking).apply {
            contentDescription = "Opções de pontuação de ${item.nome}"
            setOnClickListener {
                if (ocupado) return@setOnClickListener
                DialogosGameTracker.menu(this@RankingActivity, item.nome,
                    listOf("Editar pontuação", "Excluir pontuação")) { opcao ->
                    if (opcao == 0) abrirFormulario(item.id, item.nome, item.pontos.toString())
                    else confirmarExclusao(item)
                }
            }
        }
        lista.addView(linha)
    }

    private fun abrirFormulario(id: String?, nomeInicial: String, pontosIniciais: String) {
        val campos = layoutInflater.inflate(R.layout.biblioteca_form_pontuacao, lista, false)
        val nome = campos.findViewById<EditText>(R.id.nomePontuacao)
        val pontos = campos.findViewById<EditText>(R.id.valorPontuacao)
        nome.setText(nomeInicial)
        pontos.setText(pontosIniciais)
        campos.findViewById<View>(R.id.menosPontuacao).setOnClickListener {
            val n = pontos.text.toString().toIntOrNull() ?: 0
            pontos.setText((n - 1).coerceAtLeast(0).toString())
        }
        campos.findViewById<View>(R.id.maisPontuacao).setOnClickListener {
            val n = pontos.text.toString().toIntOrNull() ?: 0
            if (n < Int.MAX_VALUE) pontos.setText((n + 1).toString())
        }
        idEdicao = id
        nomeEdicao = nome
        pontosEdicao = pontos
        formulario = DialogosGameTracker.exibir(this, if (id == null) "Nova pontuação" else "Editar pontuação",
            if (id == null) "Registre um resultado no ranking." else "Altere o resultado salvo no ranking.", "Salvar", {
                val jogador = nome.text.toString().trim()
                val digitado = pontos.text.toString()
                val numero = digitado.toIntOrNull()
                if (jogador.isEmpty() || numero == null || numero < 0) {
                    aviso("Informe o nome e uma pontuação entre zero e ${Int.MAX_VALUE}.")
                    abrirFormulario(id, jogador, digitado)
                } else {
                    executar("Pontuação salva!", { abrirFormulario(id, jogador, digitado) }) { uid ->
                        if (id == null) repository.salvar(uid, jogador, numero)
                        else check(repository.corrigir(uid, id, jogador, numero)) { "Pontuação não encontrada." }
                    }
                }
            }) { corpo -> corpo.addView(campos) }
    }

    private fun confirmarExclusao(item: PontuacaoRanking) {
        DialogosGameTracker.exibir(this, "Excluir pontuação?", "O resultado será removido do ranking.", "Excluir", {
            executar("Pontuação excluída!") { uid ->
                check(repository.excluir(uid, item.id)) { "Pontuação não encontrada." }
            }
        }) { corpo ->
            corpo.addView(TextView(this).apply {
                text = "${item.nome} · ${formato.format(item.pontos)} pontos"
                setTextColor(getColor(R.color.texto))
                setBackgroundResource(R.drawable.bg_campo)
                val p = (12 * resources.displayMetrics.density).toInt()
                setPadding(p, p, p, p)
            })
        }
    }
}
