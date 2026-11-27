package com.example.gametracker.utils

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R

object SeletorVisual {
    data class Miniatura(@DrawableRes val imagem: Int, val descricao: String)

    fun exibir(
        tela: AppCompatActivity,
        titulo: String,
        imagens: List<Miniatura>,
        inicial: Int,
        circular: Boolean,
        abrirGaleria: (() -> Unit)? = null,
        selecionar: (Int) -> Unit
    ) {
        val opcoes = mutableListOf<FrameLayout>()
        var escolhida = inicial
        var dialogo: androidx.appcompat.app.AlertDialog? = null
        fun atualizar() {
            opcoes.forEachIndexed { indice, opcao ->
                val selecionada = indice == escolhida
                opcao.isSelected = selecionada
                opcao.background = forma(tela, circular, selecionada)
            }
        }
        dialogo = DialogosGameTracker.exibir(tela, titulo, acao = "Selecionar",
            executar = { if (escolhida in imagens.indices) selecionar(escolhida) },
            validar = { escolhida in imagens.indices }) { corpo ->
            val larguraDp = tela.resources.configuration.screenWidthDp
            val colunas = if (!circular) 2 else if (larguraDp >= 400) 4 else 3
            imagens.withIndex().chunked(colunas).forEach { grupo ->
                val linha = LinearLayout(tela).apply {
                    gravity = Gravity.CENTER
                    weightSum = colunas.toFloat()
                }
                grupo.forEach { (indice, miniatura) ->
                    val celula = FrameLayout(tela).apply {
                        contentDescription = miniatura.descricao
                        isFocusable = true
                        setOnClickListener { escolhida = indice; atualizar() }
                        val borda = UI.dp(tela, 4)
                        setPadding(borda, borda, borda, borda)
                        addView(ImageView(tela).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageResource(miniatura.imagem)
                            background = forma(tela, circular, false)
                            clipToOutline = true
                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        }, FrameLayout.LayoutParams(-1, -1))
                    }
                    opcoes.add(celula)
                    val largura = if (circular) UI.dp(tela, 64) else 0
                    linha.addView(celula, LinearLayout.LayoutParams(largura, UI.dp(tela, if (circular) 64 else 84),
                        if (circular) 0f else 1f).apply { marginStart = UI.dp(tela, 4); marginEnd = UI.dp(tela, 4) })
                }
                corpo.addView(linha, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = UI.dp(tela, 9) })
            }
            atualizar()
            if (abrirGaleria != null) {
                corpo.addView(UI.botao(tela, "Escolher foto da galeria") {
                    dialogo?.dismiss()
                    abrirGaleria()
                }.apply { setBackgroundResource(R.drawable.bg_botao_secundario) },
                    LinearLayout.LayoutParams(-1, -2))
            }
        }
    }

    private fun forma(tela: AppCompatActivity, circular: Boolean, selecionada: Boolean) =
        GradientDrawable().apply {
            shape = if (circular) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            cornerRadius = UI.dp(tela, 12).toFloat()
            setColor(tela.getColor(R.color.superficie))
            if (selecionada) setStroke(UI.dp(tela, 3), tela.getColor(R.color.destaque))
        }

    private val UI = SocialInterface
}
