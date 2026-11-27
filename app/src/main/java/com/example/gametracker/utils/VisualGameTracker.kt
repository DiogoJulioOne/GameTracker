package com.example.gametracker.utils

import android.widget.LinearLayout
import android.widget.ScrollView
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import com.example.gametracker.R

/** Cabeçalho comum para telas construídas em Kotlin, fora dos layouts XML. */
object VisualGameTracker {
    fun envolver(activity: AppCompatActivity, conteudo: ScrollView) {
        val densidade = activity.resources.displayMetrics.density
        fun dp(n: Int) = (n * densidade).toInt()
        val principal = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_tela_gametracker)
        }
        val topo = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(9), dp(18), dp(8))
        }
        val linhaMarca = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val simbolo = ImageView(activity).apply {
            setImageResource(R.drawable.ic_gt_gamepad)
            setColorFilter(activity.getColor(R.color.destaque))
            contentDescription = null
        }
        linhaMarca.addView(simbolo, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
            rightMargin = dp(9)
        })
        val marca = MarcaGameTrackerView(activity).apply { textSize = 24f }
        linhaMarca.addView(marca, LinearLayout.LayoutParams(0, -2, 1f))
        topo.addView(linhaMarca, LinearLayout.LayoutParams(-1, -2))
        val divisor = View(activity).apply { setBackgroundColor(activity.getColor(R.color.borda)) }
        topo.addView(divisor, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12) })
        principal.addView(topo, LinearLayout.LayoutParams(-1, -2))
        conteudo.setBackgroundResource(R.drawable.bg_tela_gametracker)
        principal.addView(conteudo, LinearLayout.LayoutParams(-1, 0, 1f))
        activity.setContentView(principal)
    }
}
