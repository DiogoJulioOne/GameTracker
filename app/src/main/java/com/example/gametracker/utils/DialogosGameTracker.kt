package com.example.gametracker.utils

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Diálogos do GameTracker no estilo do design: cartão escuro com borda roxa, botão ×,
 * linhas de opção com seleção e botões Cancelar (cinza) / ação (lilás).
 * A API pública é a mesma de antes: exibir, menu, confirmar, formulario, multipla,
 * filtroBiblioteca e unica.
 */
object DialogosGameTracker {
    data class Campo(val titulo: String, val inicial: String = "", val numerico: Boolean = false)

    private const val BORDA_BOTAO = 0x55FFFFFF
    private const val FUNDO_SELECIONADO = 0x33A855DF

    private fun px(a: AppCompatActivity, valor: Int) = (valor * a.resources.displayMetrics.density).toInt()

    private fun forma(a: AppCompatActivity, cor: Int, borda: Int? = null, raio: Int = 16,
                      larguraBorda: Float = 1f): GradientDrawable =
        GradientDrawable().apply {
            setColor(cor)
            cornerRadius = px(a, raio).toFloat()
            if (borda != null) setStroke((larguraBorda * a.resources.displayMetrics.density).toInt(), borda)
        }

    private fun texto(a: AppCompatActivity, valor: String, tamanho: Float = 15f, titulo: Boolean = false): TextView =
        TextView(a).apply {
            text = valor
            textSize = tamanho
            setTextColor(a.getColor(if (titulo) R.color.texto else R.color.texto_secundario))
            if (titulo) setTypeface(null, Typeface.BOLD)
        }

    private fun botao(a: AppCompatActivity, label: String, secundario: Boolean = false, clicar: () -> Unit): Button =
        Button(a).apply {
            text = label
            textSize = 15f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
            backgroundTintList = null
            stateListAnimator = null
            minHeight = 0
            minimumHeight = 0
            background = if (secundario) forma(a, a.getColor(R.color.botao_secundario_fundo), BORDA_BOTAO, 14)
            else GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(a.getColor(R.color.botao_lilas_ativo), a.getColor(R.color.botao_lilas))
            ).apply { cornerRadius = px(a, 14).toFloat() }
            setOnClickListener {
                animate().scaleX(.98f).scaleY(.98f).setDuration(80).withEndAction {
                    animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                }.start()
                clicar()
            }
        }

    // ---------------- linhas de opção (rádio) ----------------

    private fun radio(a: AppCompatActivity, marcado: Boolean): Drawable {
        val anel = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(px(a, 2), a.getColor(if (marcado) R.color.destaque else R.color.texto_secundario))
        }
        if (!marcado) return anel
        val miolo = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(a.getColor(R.color.destaque))
        }
        return LayerDrawable(arrayOf(anel, miolo)).apply {
            val m = px(a, 5)
            setLayerInset(1, m, m, m, m)
        }
    }

    private class Linha(val raiz: LinearLayout, val indicador: View)

    private fun criarLinha(a: AppCompatActivity, nome: String): Linha {
        val indicador = View(a)
        val raiz = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(a, 14), 0, px(a, 14), 0)
            isClickable = true
            isFocusable = true
            contentDescription = nome
        }
        raiz.addView(TextView(a).apply {
            text = nome
            textSize = 14f
            setTextColor(a.getColor(R.color.texto))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        raiz.addView(indicador, LinearLayout.LayoutParams(px(a, 20), px(a, 20)))
        return Linha(raiz, indicador)
    }

    private fun pintar(a: AppCompatActivity, linha: Linha, marcado: Boolean) {
        linha.raiz.background =
            if (marcado) forma(a, FUNDO_SELECIONADO, a.getColor(R.color.destaque_escuro), 12)
            else forma(a, a.getColor(R.color.superficie), a.getColor(R.color.borda), 12)
        linha.indicador.background = radio(a, marcado)
    }

    /** Lista com uma opção selecionada; [aoMudar] recebe o índice escolhido. */
    private fun listaUnica(a: AppCompatActivity, corpo: LinearLayout, opcoes: List<String>,
                           inicial: Int, aoMudar: (Int) -> Unit) {
        val linhas = opcoes.map { criarLinha(a, it) }
        fun repintar(sel: Int) = linhas.forEachIndexed { i, l -> pintar(a, l, i == sel) }
        linhas.forEachIndexed { i, linha ->
            linha.raiz.setOnClickListener { aoMudar(i); repintar(i) }
            corpo.addView(linha.raiz, LinearLayout.LayoutParams(-1, px(a, 42)).apply {
                bottomMargin = px(a, 5)
            })
        }
        repintar(inicial)
    }

    // ---------------- estrutura base ----------------

    /** Janela com cartão escuro, título com ×, conteúdo e botões. */
    fun exibir(
        a: AppCompatActivity,
        titulo: String,
        subtitulo: String? = null,
        acao: String? = null,
        executar: (() -> Unit)? = null,
        alternativa: String = "Cancelar",
        executarAlternativa: (() -> Unit)? = null,
        validar: (() -> Boolean)? = null,
        construir: (LinearLayout) -> Unit = {}
    ): AlertDialog {
        val dialogo = AlertDialog.Builder(a).create()
        val raiz = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(a, 18), px(a, 18), px(a, 18), px(a, 18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(a.getColor(R.color.card_luz), a.getColor(R.color.fundo_cartao))
            ).apply {
                cornerRadius = px(a, 22).toFloat()
                setStroke((1.5f * a.resources.displayMetrics.density).toInt(), a.getColor(R.color.destaque_escuro))
            }
        }
        val cabecalho = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cabecalho.addView(texto(a, titulo, 20f, true), LinearLayout.LayoutParams(0, -2, 1f))
        cabecalho.addView(ImageView(a).apply {
            setImageResource(R.drawable.ic_gt_close)
            imageTintList = ColorStateList.valueOf(a.getColor(R.color.texto))
            setPadding(px(a, 5), px(a, 5), px(a, 5), px(a, 5))
            contentDescription = "Fechar"
            isClickable = true
            isFocusable = true
            setOnClickListener { dialogo.dismiss() }
        }, LinearLayout.LayoutParams(px(a, 30), px(a, 30)))
        raiz.addView(cabecalho, LinearLayout.LayoutParams(-1, -2))
        if (!subtitulo.isNullOrBlank()) {
            raiz.addView(texto(a, subtitulo, 13f), LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = px(a, 6)
            })
        }
        val rolagem = ScrollView(a).apply { isFillViewport = false; isVerticalScrollBarEnabled = false }
        val corpo = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, px(a, 14), 0, px(a, 6))
        }
        construir(corpo)
        rolagem.addView(corpo)
        raiz.addView(rolagem, LinearLayout.LayoutParams(-1, -2, 1f))

        val rodape = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        rodape.addView(botao(a, alternativa, true) {
            dialogo.dismiss()
            executarAlternativa?.invoke()
        }, LinearLayout.LayoutParams(0, px(a, 42), 1f).apply {
            if (acao != null) rightMargin = px(a, 6)
        })
        if (acao != null) rodape.addView(botao(a, acao) {
            if (validar?.invoke() != false) {
                dialogo.dismiss()
                executar?.invoke()
            }
        }, LinearLayout.LayoutParams(0, px(a, 42), 1f).apply { leftMargin = px(a, 6) })
        raiz.addView(rodape, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(a, 10) })

        raiz.isFocusableInTouchMode = true
        raiz.requestFocus()
        dialogo.setView(raiz)
        dialogo.setOnShowListener {
            dialogo.window?.setBackgroundDrawableResource(android.R.color.transparent)
            val largura = (a.resources.displayMetrics.widthPixels * .91f).toInt().coerceAtMost(px(a, 440))
            dialogo.window?.setLayout(largura, WindowManager.LayoutParams.WRAP_CONTENT)
            // Conteúdo longo rola no lugar de ultrapassar a altura do aparelho.
            rolagem.post {
                val limite = (a.resources.displayMetrics.heightPixels * .55f).toInt()
                if (rolagem.height > limite) {
                    rolagem.layoutParams = rolagem.layoutParams.apply { height = limite }
                }
            }
        }
        dialogo.show()
        return dialogo
    }

    /** Lista de ações: toque em uma linha executa a ação; rodapé "Voltar". */
    fun menu(a: AppCompatActivity, titulo: String, opcoes: List<String>, selecionar: (Int) -> Unit) {
        var janela: AlertDialog? = null
        janela = exibir(a, titulo, alternativa = "Voltar") { corpo ->
            opcoes.forEachIndexed { i, nome ->
                val linha = criarLinha(a, nome)
                pintar(a, linha, false)
                linha.raiz.setOnClickListener {
                    janela?.dismiss()
                    selecionar(i)
                }
                corpo.addView(linha.raiz, LinearLayout.LayoutParams(-1, px(a, 42)).apply {
                    bottomMargin = px(a, 5)
                })
            }
        }
    }

    fun confirmar(a: AppCompatActivity, titulo: String, mensagem: String,
                  positivo: String = "Confirmar", negativo: String = "Cancelar",
                  sim: () -> Unit, nao: (() -> Unit)? = null) {
        exibir(a, titulo, mensagem, positivo, sim, negativo, nao)
    }

    /** Campos com rótulo que sobe para o topo ao preencher (estilo do design). */
    fun formulario(a: AppCompatActivity, titulo: String, campos: List<Campo>, acao: String = "Salvar",
                   subtitulo: String? = null, salvar: (List<String>) -> Unit) {
        val entradas = mutableListOf<EditText>()
        exibir(a, titulo, subtitulo, acao, { salvar(entradas.map { it.text.toString().trim() }) }) { corpo ->
            campos.forEach { c ->
                val camada = TextInputLayout(a, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
                    hint = c.titulo
                    boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
                    val r = px(a, 12).toFloat()
                    setBoxCornerRadii(r, r, r, r)
                    boxBackgroundColor = a.getColor(R.color.superficie)
                    boxStrokeColor = a.getColor(R.color.destaque_escuro)
                    defaultHintTextColor = ColorStateList.valueOf(a.getColor(R.color.texto_secundario))
                    hintTextColor = ColorStateList.valueOf(a.getColor(R.color.destaque))
                }
                val entrada = TextInputEditText(camada.context).apply {
                    setText(c.inicial)
                    setTextColor(a.getColor(R.color.texto))
                    setSingleLine(true)
                    textSize = 15f
                    if (c.numerico) inputType = InputType.TYPE_CLASS_NUMBER
                }
                camada.addView(entrada)
                corpo.addView(camada, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(a, 10) })
                entradas.add(entrada)
            }
        }
    }

    fun multipla(a: AppCompatActivity, titulo: String, opcoes: List<String>, iniciais: BooleanArray,
                 subtitulo: String? = null, salvar: (BooleanArray) -> Unit) {
        val estado = BooleanArray(opcoes.size) { i -> iniciais.getOrElse(i) { false } }
        exibir(a, titulo, subtitulo, "Salvar", { salvar(estado.copyOf()) }) { corpo ->
            opcoes.forEachIndexed { i, nome ->
                val checkbox = CheckBox(a).apply {
                    text = nome
                    textSize = 14f
                    setTextColor(a.getColor(R.color.texto))
                    isChecked = estado[i]
                    buttonTintList = ColorStateList.valueOf(a.getColor(R.color.destaque))
                    setPadding(px(a, 12), 0, px(a, 12), 0)
                    background = forma(a, a.getColor(R.color.superficie), a.getColor(R.color.borda), 12)
                    setOnCheckedChangeListener { _, marcado -> estado[i] = marcado }
                }
                corpo.addView(checkbox, LinearLayout.LayoutParams(-1, px(a, 44)).apply {
                    bottomMargin = px(a, 5)
                })
            }
        }
    }

    /** Filtro da Biblioteca: lista de estados com botões Limpar (volta a "Todos") e Aplicar. */
    fun filtroBiblioteca(a: AppCompatActivity, opcoes: List<String>, atual: Int,
                         escolher: (Int) -> Unit) {
        var selecionado = atual
        exibir(a, "Filtrar jogos", "Escolha o estado dos jogos da sua coleção.", "Aplicar",
            { escolher(selecionado) }, "Limpar", { escolher(0) }) { corpo ->
            listaUnica(a, corpo, opcoes, atual) { selecionado = it }
        }
    }

    /** Escolha única: marque uma opção e confirme (padrão "Aplicar"). */
    fun unica(a: AppCompatActivity, titulo: String, opcoes: List<String>, atual: Int,
              subtitulo: String? = null, acao: String = "Aplicar", escolher: (Int) -> Unit) {
        var selecionado = atual
        exibir(a, titulo, subtitulo, acao, { escolher(selecionado) }) { corpo ->
            listaUnica(a, corpo, opcoes, atual) { selecionado = it }
        }
    }
}
