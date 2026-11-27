package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.ImageView
import android.view.View
import com.example.gametracker.utils.ImagemJogo
import com.example.gametracker.utils.CapaJogo
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.dados.JogoRepository
import com.example.gametracker.modelos.Jogo
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.Locale

import com.example.gametracker.BottomNavigationHelper
import com.example.gametracker.utils.AvatarStorage
import com.example.gametracker.utils.FundoPerfil
import com.example.gametracker.utils.FundosPerfil
import com.example.gametracker.utils.StatusGamer

class PerfilActivity : AppCompatActivity() {
    private val firebaseUsuarios by lazy { FirebaseUsuarioRepository() }
    private val jogos by lazy { JogoRepository(this) }
    private val social by lazy { com.example.gametracker.dados.SocialRepository() }
    private var carregamentoPerfil: Job? = null
    private var ouvinteAmigos: com.google.firebase.firestore.ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil)

        BottomNavigationHelper.configurar(this, BottomNavigationHelper.BottomTab.PERFIL)
        com.example.gametracker.utils.CabecalhoGameTracker.configurar(this)
        findViewById<View>(R.id.botaoVerBiblioteca).setOnClickListener {
            startActivity(Intent(this, com.example.gametracker.MainActivity::class.java))
        }

        findViewById<View>(R.id.buttonEditarPerfil).setOnClickListener {
            startActivity(Intent(this, EditarPerfilActivity::class.java))
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }
        findViewById<View>(R.id.buttonConfiguracoes).setOnClickListener {
            startActivity(Intent(this, ConfiguracoesActivity::class.java))
        }
        findViewById<View>(R.id.botaoStatusPerfil).setOnClickListener {
            val uid = firebaseUsuarios.getCurrentUserUid() ?: return@setOnClickListener
            val texto = findViewById<TextView>(R.id.textoStatusPerfil)
            StatusGamer.escolher(this, texto.text.toString()) { novo ->
                lifecycleScope.launch {
                    try {
                        firebaseUsuarios.salvarStatusGamer(uid, novo)
                        texto.text = novo
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(this@PerfilActivity,
                            "Não foi possível publicar o status.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        carregamentoPerfil?.cancel()
        carregamentoPerfil = lifecycleScope.launch {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid == null) {
                voltarAoLogin()
                return@launch
            }

            val banner = findViewById<ImageView>(R.id.bannerFundoPerfil)
            banner.setImageResource(FundosPerfil.doUsuario(this@PerfilActivity, uid).imagem)
            val avatar = findViewById<ImageView>(R.id.imagemAvatarPerfil)
            val codigoEmCache = firebaseUsuarios.lerAvatarEmCache(uid)
            val avatarEmCache = codigoEmCache?.let { codigo ->
                launch { AvatarStorage.mostrar(this@PerfilActivity, avatar, codigo) }
            }

            val usuarioMap = try {
                try {
                    firebaseUsuarios.sincronizarEmailVerificado()
                } catch (cancelado: CancellationException) {
                    throw cancelado
                } catch (_: Exception) { }
                firebaseUsuarios.carregarUsuarioAtual(uid)
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (_: Exception) {
                if (codigoEmCache == null) AvatarStorage.mostrar(this@PerfilActivity, avatar, "")
                android.widget.Toast.makeText(this@PerfilActivity,
                    "Não foi possível carregar o perfil. Verifique sua conexão.",
                    android.widget.Toast.LENGTH_LONG).show()
                return@launch
            }
            ensureActive()
            if (usuarioMap == null) {
                FirebaseAuth.getInstance().signOut()
                voltarAoLogin()
                return@launch
            }

            val fundo = FundoPerfil.porId(usuarioMap[FundosPerfil.CAMPO_USUARIO])
            FundosPerfil.guardar(this@PerfilActivity, uid, fundo)
            banner.setImageResource(fundo.imagem)
            val usuario = mapearUsuario(usuarioMap, uid)
            if (usuario.avatar != codigoEmCache) {
                avatarEmCache?.cancel()
                launch { AvatarStorage.mostrar(this@PerfilActivity, avatar, usuario.avatar) }
            }
            val biblioteca = try { jogos.listar(uid) } catch (_: Exception) { emptyList() }
            exibirPerfil(usuario, biblioteca)
            findViewById<TextView>(R.id.textoStatusPerfil).text =
                firebaseUsuarios.lerStatusGamer(uid) ?: "Definir status"
        }
    }

    private fun mapearUsuario(dados: Map<String, Any?>, uid: String): com.example.gametracker.modelos.Usuario {
        val nome = dados["nome"] as? String ?: ""
        val nickname = dados["nickname"] as? String ?: ""
        val email = dados["email"] as? String ?: ""
        val bio = dados["bio"] as? String ?: ""
        val jogoFavorito = dados["jogoFavorito"] as? String ?: ""
        val avatar = (dados["avatar"] as? String).orEmpty()

        return com.example.gametracker.modelos.Usuario(
            id = uid,
            nome = nome,
            usuario = nickname.ifBlank { nome },
            nickname = nickname,
            email = email,
            bio = bio,
            jogoFavorito = jogoFavorito,
            avatar = avatar
        )
    }

    private fun exibirPerfil(usuario: com.example.gametracker.modelos.Usuario, biblioteca: List<Jogo>) {
        findViewById<TextView>(R.id.textoNomePerfil).text = usuario.nome
        findViewById<TextView>(R.id.textoNicknamePerfil)?.text = "@${usuario.nickname.ifBlank { usuario.usuario }}"
        findViewById<TextView>(R.id.textoEmailPerfil)?.text = usuario.email.ifBlank { getString(R.string.nao_informado) }
        findViewById<TextView>(R.id.textoBioPerfil)?.text = usuario.bio.ifBlank { getString(R.string.nao_informado) }
        findViewById<TextView>(R.id.textoJogoFavoritoPerfil)?.text = usuario.jogoFavorito.ifBlank { getString(R.string.nao_informado) }
        mostrarPrevias(usuario.id, biblioteca)
        mostrarFavoritoEEstatisticas(usuario, biblioteca)
        preencherCard(R.id.cardTotalJogos, biblioteca.size, R.string.perfil_jogos)
        preencherCard(R.id.cardJogando, contarStatus(biblioteca, STATUS_JOGANDO), R.string.perfil_jogando)
        preencherCard(R.id.cardPausados, contarStatus(biblioteca, STATUS_PAUSADO), R.string.perfil_pausados)
        preencherCard(R.id.cardZerados, contarStatus(biblioteca, STATUS_ZERADO, STATUS_CONCLUIDO_ANTERIOR), R.string.perfil_zerados)
        preencherCard(R.id.cardQueroJogar, contarStatus(biblioteca, STATUS_QUERO_JOGAR), R.string.perfil_quero_jogar)

        val totalHoras = biblioteca.sumOf { it.horasJogadas?.takeIf(Double::isFinite)?.coerceAtLeast(0.0) ?: 0.0 }
        findViewById<TextView>(R.id.textoTotalHoras).text = getString(R.string.perfil_horas_valor, formatNumero(totalHoras))

        val maisJogado = biblioteca.filter { it.horasJogadas?.isFinite() == true && it.horasJogadas >= 0.0 }.maxByOrNull { it.horasJogadas ?: 0.0 }
        findViewById<TextView>(R.id.textoMaisJogado).text =
            maisJogado?.let { getString(R.string.perfil_mais_jogado_valor, it.titulo, formatNumero(it.horasJogadas ?: 0.0)) } ?: getString(R.string.nao_informado)

        val progressos = biblioteca.mapNotNull { it.progresso?.coerceIn(0, 100) }
        val progressoMedio = if (progressos.isEmpty()) 0 else progressos.average().toInt()
        findViewById<TextView>(R.id.textoProgressoMedio).text =
            getString(R.string.perfil_progresso_valor, progressoMedio)
        findViewById<ProgressBar>(R.id.progressBarProgressoMedio).progress = progressoMedio

        val zerados = contarStatus(biblioteca, STATUS_ZERADO, STATUS_CONCLUIDO_ANTERIOR)
        findViewById<TextView>(R.id.textoJogosConcluidos).text =
            getString(R.string.perfil_concluidos_valor, zerados, biblioteca.size)
        findViewById<TextView>(R.id.textoPerfilVazio).visibility =
            if (biblioteca.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    /** Quatro jogos da biblioteca como "capas" com o título por cima, como no design. */
    private fun mostrarPrevias(uid: String, biblioteca: List<Jogo>) {
        findViewById<TextView>(R.id.textoTituloBiblioteca).text = "Minha biblioteca (${biblioteca.size})"
        val area = findViewById<LinearLayout>(R.id.previasJogosPerfil)
        area.removeAllViews()
        biblioteca.take(4).forEach { jogo ->
            val item = layoutInflater.inflate(R.layout.item_jogo_em_comum, area, false) as FrameLayout
            item.findViewById<TextView>(R.id.textoTituloEmComum).text = jogo.titulo
            val foto = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            if (ImagemJogo.mostrar(this, uid, jogo.id, foto, jogo.titulo)) item.addView(foto, 0, FrameLayout.LayoutParams(-1, -1))
            else CapaJogo.aplicar(item, jogo.titulo, 14f)
            item.setOnClickListener {
                startActivity(Intent(this, DetalhesJogoActivity::class.java)
                    .putExtra(DetalhesJogoActivity.EXTRA_ID_JOGO, jogo.id))
            }
            area.addView(item)
        }
    }

    /** Miniatura do jogo favorito (se estiver na biblioteca) e contagens de jogos, grupos e amigos. */
    private fun mostrarFavoritoEEstatisticas(usuario: com.example.gametracker.modelos.Usuario, biblioteca: List<Jogo>) {
        val miniatura = findViewById<ImageView>(R.id.imagemJogoFavoritoPerfil)
        val favorito = biblioteca.firstOrNull { it.titulo.equals(usuario.jogoFavorito, ignoreCase = true) }
        val temFoto = if (favorito != null) ImagemJogo.mostrar(this, usuario.id, favorito.id, miniatura, favorito.titulo)
            else ImagemJogo.mostrarCatalogo(miniatura, usuario.jogoFavorito)
        if (!temFoto) {
            miniatura.setImageDrawable(null)
            CapaJogo.aplicar(miniatura, usuario.jogoFavorito.ifBlank { "GameTracker" }, 10f)
        }

        findViewById<TextView>(R.id.textoStatJogos).text = biblioteca.size.toString()
        lifecycleScope.launch {
            try { findViewById<TextView>(R.id.textoStatGrupos).text = social.meusGrupos().size.toString() }
            catch (_: Exception) { }
        }
        ouvinteAmigos?.remove()
        ouvinteAmigos = social.acompanharAmizades { amizades, erro ->
            if (erro == null) findViewById<TextView>(R.id.textoStatAmigos).text = amizades.size.toString()
        }
    }

    override fun onDestroy() {
        ouvinteAmigos?.remove()
        super.onDestroy()
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun preencherCard(cardId: Int, valor: Int, label: Int) {
        val card = findViewById<android.widget.LinearLayout>(cardId)
        (card.getChildAt(0) as TextView).text = valor.toString()
        (card.getChildAt(1) as TextView).setText(label)
    }

    private fun contarStatus(jogos: List<Jogo>, vararg status: String): Int =
        jogos.count { jogo -> status.any { jogo.status.equals(it, ignoreCase = true) } }

    private fun formatNumero(valor: Double): String =
        String.format(Locale.getDefault(), if (valor % 1.0 == 0.0) "%.0f" else "%.1f", valor)

    private fun voltarAoLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finishAffinity()
    }

    private companion object {
        const val STATUS_JOGANDO = "Jogando"
        const val STATUS_PAUSADO = "Pausado"
        const val STATUS_ZERADO = "Zerado"
        const val STATUS_QUERO_JOGAR = "Quero jogar"
        const val STATUS_CONCLUIDO_ANTERIOR = "Concluído"
    }
}
