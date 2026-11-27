package com.example.gametracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.gametracker.dados.SocialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

internal object FotosChat {
    suspend fun preparar(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
        require(opcoes.outWidth > 0 && opcoes.outHeight > 0) { "Não foi possível ler a foto." }
        var amostra = 1
        while (maxOf(opcoes.outWidth, opcoes.outHeight) / amostra > 1440) amostra *= 2
        var bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = amostra })
        } ?: error("Não foi possível abrir a foto.")
        val orientacao = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrNull()
        val matriz = Matrix().apply {
            when (orientacao) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        val escala = minOf(1f, 720f / maxOf(bitmap.width, bitmap.height))
        matriz.postScale(escala, escala)
        if (!matriz.isIdentity) {
            val ajustado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
            if (ajustado !== bitmap) bitmap.recycle()
            bitmap = ajustado
        }
        try {
            val buffer = ByteArrayOutputStream()
            do {
                buffer.reset()
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 78, buffer)) { "Falha ao preparar a foto." }
                if (buffer.size() <= SocialRepository.LIMITE_FOTO) break
                val menor = Bitmap.createScaledBitmap(bitmap, (bitmap.width * 0.75).toInt().coerceAtLeast(1),
                    (bitmap.height * 0.75).toInt().coerceAtLeast(1), true)
                bitmap.recycle()
                bitmap = menor
            } while (true)
            buffer.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    fun decodificar(bytes: ByteArray, limite: Int): Bitmap? {
        if (bytes.size !in 1..SocialRepository.LIMITE_FOTO) return null
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        if (op.outWidth <= 0 || op.outHeight <= 0) return null
        var amostra = 1
        while (maxOf(op.outWidth, op.outHeight) / amostra > limite * 2) amostra *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = amostra })
    }
}
