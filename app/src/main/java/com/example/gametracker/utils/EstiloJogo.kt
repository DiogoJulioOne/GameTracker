package com.example.gametracker.utils

import android.content.Context
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.gametracker.R

/** Aparência compartilhada de status e plataforma de jogo (usada nas telas novas). */
object EstiloJogo {

    /** Cor, fundo e ícone do selo de status, como no design. */
    fun aplicarStatus(view: TextView, status: String) {
        val context = view.context
        val fundo: Int
        val cor: Int
        val icone: Int
        when (status.trim().lowercase()) {
            "jogando" -> { fundo = R.drawable.bg_status_jogando; cor = R.color.gt_green; icone = R.drawable.ic_status_dot }
            "zerado", "concluído" -> { fundo = R.drawable.bg_status_zerado; cor = R.color.destaque; icone = R.drawable.ic_status_check }
            "pausado" -> { fundo = R.drawable.bg_status_pausado; cor = R.color.gt_status_pausado_texto; icone = R.drawable.ic_status_pause }
            else -> { fundo = R.drawable.bg_gt_badge_violet; cor = R.color.destaque; icone = 0 }
        }
        val corInt = context.getColor(cor)
        view.setBackgroundResource(fundo)
        view.setTextColor(corInt)
        if (icone != 0) {
            val d = context.resources.displayMetrics.density
            val lado = (10 * d).toInt()
            val drawable = ContextCompat.getDrawable(context, icone)?.mutate()?.apply {
                setBounds(0, 0, lado, lado)
                setTint(corInt)
            }
            view.setCompoundDrawablesRelative(drawable, null, null, null)
            view.compoundDrawablePadding = (6 * d).toInt()
        } else {
            view.setCompoundDrawablesRelative(null, null, null, null)
        }
    }

    /** Ícone da plataforma. Logos de marca: adicione ic_plat_steam, ic_plat_playstation,
     *  ic_plat_xbox ou ic_plat_nintendo em res/drawable e eles passam a ser usados sozinhos. */
    fun iconePlataforma(context: Context, plataforma: String): Int {
        val p = plataforma.lowercase()
        val chave = when {
            "steam" in p -> "steam"
            "playstation" in p || p.startsWith("ps") -> "playstation"
            "xbox" in p -> "xbox"
            "nintendo" in p || "switch" in p -> "nintendo"
            p == "pc" || p.startsWith("pc ") || "windows" in p -> "pc"
            else -> ""
        }
        if (chave.isNotEmpty()) {
            val id = context.resources.getIdentifier("ic_plat_$chave", "drawable", context.packageName)
            if (id != 0) return id
        }
        return R.drawable.ic_gt_gamepad
    }
}
