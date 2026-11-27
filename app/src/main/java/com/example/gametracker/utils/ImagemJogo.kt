package com.example.gametracker.utils

import com.example.gametracker.R
import com.example.gametracker.dados.SugestoesJogosAdapter
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.ImageView
import java.io.File

/** Capas locais por conta e jogo: não requer Firebase Storage nem permissão de galeria. */
object ImagemJogo {
    private fun arquivo(context: Context, uid: String, jogoId: String): File {
        val pasta = File(context.filesDir, "capas_jogos").apply { mkdirs() }
        return File(pasta, "${uid}_${jogoId}.jpg")
    }

    fun existe(context: Context, uid: String, jogoId: String): Boolean =
        arquivo(context, uid, jogoId).isFile

    fun mostrar(context: Context, uid: String, jogoId: String, imagem: ImageView): Boolean {
        val arquivo = arquivo(context, uid, jogoId)
        if (!arquivo.isFile) {
            imagem.setImageDrawable(null)
            return false
        }
        val bitmap = BitmapFactory.decodeFile(arquivo.absolutePath) ?: return false
        imagem.setImageBitmap(bitmap)
        imagem.scaleType = ImageView.ScaleType.CENTER_CROP
        return true
    }

    /** Uma capa salva por versões anteriores tem prioridade sobre a arte do catálogo. */
    fun mostrar(context: Context, uid: String, jogoId: String, imagem: ImageView, titulo: String): Boolean =
        mostrar(context, uid, jogoId, imagem) || mostrarCatalogo(imagem, titulo)

    fun mostrarCatalogo(imagem: ImageView, titulo: String): Boolean {
        val recurso = when (SugestoesJogosAdapter.normalizar(titulo)) {
            "the witcher 3", "the witcher 3: wild hunt", "the witcher 3 wild hunt",
            "the witcher 3: wild hunt - complete edition" -> R.drawable.capa_witcher_3
            "elden ring" -> R.drawable.capa_elden_ring
            "hogwarts legacy" -> R.drawable.capa_hogwarts_legacy
            "red dead redemption 2", "red dead redemption ii" -> R.drawable.capa_red_dead_2
            "ecos de valenor" -> R.drawable.capa_ecos_de_valenor
            "neon district" -> R.drawable.capa_neon_district
            "raizes antigas" -> R.drawable.capa_raizes_antigas
            "reinos fragmentados" -> R.drawable.capa_reinos_fragmentados
            "orbita final" -> R.drawable.capa_orbita_final
            "horizontes perdidos" -> R.drawable.capa_horizontes_perdidos
            else -> 0
        }
        imagem.setImageResource(recurso)
        if (recurso != 0) imagem.scaleType = ImageView.ScaleType.CENTER_CROP
        return recurso != 0
    }

    fun salvar(context: Context, uid: String, jogoId: String, uri: Uri) {
        val dados = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Não foi possível abrir a imagem.")
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(dados, 0, dados.size, opcoes)
        require(opcoes.outWidth > 0 && opcoes.outHeight > 0) { "Imagem inválida." }
        var amostra = 1
        while (opcoes.outWidth / amostra > 1200 || opcoes.outHeight / amostra > 1200) {
            amostra *= 2
        }
        val bitmap = BitmapFactory.decodeByteArray(dados, 0, dados.size,
            BitmapFactory.Options().apply { inSampleSize = amostra })
            ?: error("Não foi possível decodificar a imagem.")
        val destino = arquivo(context, uid, jogoId)
        val temporario = File(destino.parentFile, destino.name + ".tmp")
        temporario.outputStream().use { saida ->
            require(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, saida)) { "Falha ao salvar imagem." }
        }
        bitmap.recycle()
        if (!temporario.renameTo(destino)) {
            temporario.copyTo(destino, overwrite = true)
            temporario.delete()
        }
    }

    fun excluir(context: Context, uid: String, jogoId: String) {
        arquivo(context, uid, jogoId).delete()
    }
}
