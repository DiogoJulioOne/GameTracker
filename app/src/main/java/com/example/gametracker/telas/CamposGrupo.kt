package com.example.gametracker.telas

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R

/** Campos nativos dos formulários de grupo com seleção de visibilidade ou cargos. */
internal class CamposGrupo(private val tela: AppCompatActivity, private val corpo: LinearLayout) {
    private fun dp(valor: Int) = (valor * tela.resources.displayMetrics.density).toInt()

    fun entrada(rotulo: String): EditText = EditText(tela).apply {
        hint = rotulo
        contentDescription = rotulo
        setSingleLine(true)
        textSize = 14f
        setTextColor(tela.getColor(R.color.texto))
        setHintTextColor(tela.getColor(R.color.texto_secundario))
        setBackgroundResource(R.drawable.bg_campo)
        setPadding(dp(12), 0, dp(12), 0)
        corpo.addView(this, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(8) })
    }

    fun escolha(rotulo: String, opcoes: List<String>, selecionados: BooleanArray, multipla: Boolean) {
        val titulo = TextView(tela).apply {
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            setTypeface(null, Typeface.BOLD)
            setTextColor(tela.getColor(R.color.texto))
            setBackgroundResource(R.drawable.bg_campo)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minimumHeight = dp(46)
            isFocusable = true
        }
        val lista = LinearLayout(tela).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        fun atualizar() {
            val nomes = opcoes.filterIndexed { i, _ -> selecionados[i] }.joinToString(", ")
            titulo.text = "$rotulo  ·  ${nomes.ifEmpty { "Todos os membros" }}  ▾"
        }
        opcoes.forEachIndexed { indice, nome ->
            val linha = TextView(tela).apply {
                textSize = 14f
                setTextColor(tela.getColor(R.color.texto))
                setPadding(dp(14), dp(10), dp(10), dp(10))
                isFocusable = true
                fun legenda() { text = (if (selecionados[indice]) "◉  " else "○  ") + nome }
                legenda()
                setOnClickListener {
                    if (multipla) selecionados[indice] = !selecionados[indice]
                    else {
                        selecionados.fill(false)
                        selecionados[indice] = true
                        lista.visibility = View.GONE
                    }
                    for (i in 0 until lista.childCount) {
                        (lista.getChildAt(i) as TextView).text = (if (selecionados[i]) "◉  " else "○  ") + opcoes[i]
                    }
                    atualizar()
                }
            }
            lista.addView(linha)
        }
        titulo.setOnClickListener { lista.visibility = if (lista.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        atualizar()
        corpo.addView(titulo)
        corpo.addView(lista)
    }
}
