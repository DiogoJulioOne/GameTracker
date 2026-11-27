package com.example.gametracker.utils

import android.content.Context
import android.util.AttributeSet
import androidx.annotation.DrawableRes
import androidx.appcompat.widget.AppCompatImageView
import com.example.gametracker.R
import kotlin.math.roundToInt

enum class FundoPerfil(val id: String, val descricao: String, @DrawableRes val imagem: Int) {
    PADRAO("quarto_gamer", "Quarto gamer", R.drawable.gt_banner_perfil),
    CASUAL("setup_neon", "Setup neon", R.drawable.grupo_arte_casual),
    COMPETITIVO("arena", "Arena competitiva", R.drawable.grupo_arte_competitivo),
    FANTASIA("fantasia", "Paisagem de fantasia", R.drawable.grupo_arte_fantasia),
    MONTANHAS("montanhas", "Montanhas ao entardecer", R.drawable.grupo_arte_montanhas);

    companion object {
        fun porId(id: Any?): FundoPerfil = entries.firstOrNull { it.id == id } ?: PADRAO
    }
}

object FundosPerfil {
    const val CAMPO_USUARIO = "fundoPerfil"
    private const val ULTIMO_FUNDO = "fundo_perfil_login"

    fun doLogin(context: Context): FundoPerfil = FundoPerfil.porId(preferencias(context).getString(ULTIMO_FUNDO, null))

    fun doUsuario(context: Context, uid: String): FundoPerfil =
        FundoPerfil.porId(preferencias(context).getString(chave(uid), null))

    fun guardar(context: Context, uid: String, fundo: FundoPerfil) {
        preferencias(context).edit()
            .putString(chave(uid), fundo.id)
            .putString(ULTIMO_FUNDO, fundo.id)
            .apply()
    }

    private fun preferencias(context: Context) = context.getSharedPreferences("gt_config", Context.MODE_PRIVATE)
    private fun chave(uid: String) = "fundo_perfil_usuario_$uid"
}

/** Usa a proporção da própria ilustração nas telas de autenticação. */
class BannerLoginView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val largura = MeasureSpec.getSize(widthMeasureSpec)
        val imagem = drawable
        val altura = if (imagem != null && imagem.intrinsicWidth > 0 && imagem.intrinsicHeight > 0) {
            (largura.toFloat() * imagem.intrinsicHeight / imagem.intrinsicWidth).roundToInt().coerceAtMost(maxHeight)
        } else 0
        setMeasuredDimension(largura, resolveSize(altura, heightMeasureSpec))
    }
}
