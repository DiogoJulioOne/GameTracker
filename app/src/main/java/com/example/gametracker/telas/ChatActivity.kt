package com.example.gametracker.telas

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.gametracker.R
import com.example.gametracker.dados.SocialRepository
import com.example.gametracker.utils.AvatarStorage
import com.example.gametracker.utils.DialogosGameTracker
import com.example.gametracker.utils.FotosChat
import com.example.gametracker.utils.PreferenciasConversa
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatActivity : AppCompatActivity() {
    private val social = SocialRepository()
    private val amizadeId by lazy { intent.getStringExtra(EXTRA_AMIZADE_ID) }
    private val grupoId by lazy { intent.getStringExtra(EXTRA_GRUPO_ID) }
    private val canalId by lazy { intent.getStringExtra(EXTRA_CANAL_ID) }
    private val conversa by lazy { amizadeId ?: "grupo_${grupoId}_${canalId.orEmpty()}" }
    private val preferencias by lazy { PreferenciasConversa(this) }
    private var escuta: ListenerRegistration? = null
    private lateinit var lista: RecyclerView
    private lateinit var campo: EditText
    private var contato: ImageView? = null
    private val nomesGrupo = mutableMapOf<String, String?>()
    private val adaptador = MensagensAdapter()
    private var enviando = false
    private var bloqueado = false
    private var ultimaLida: String? = null
    private val escolherFoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) lifecycleScope.launch {
            try {
                val jpeg = FotosChat.preparar(this@ChatActivity, uri)
                mostrarFoto(jpeg, true)
            } catch (e: Exception) { falha("Não foi possível abrir a foto", e) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (amizadeId.isNullOrBlank() && grupoId.isNullOrBlank()) { finish(); return }
        setContentView(if (grupoId == null) R.layout.activity_chat else R.layout.social_canal)
        campo = findViewById(R.id.editMensagem)
        lista = findViewById(R.id.scrollMensagens)
        lista.layoutManager = LinearLayoutManager(this)
        lista.adapter = adaptador
        contato = findViewById(R.id.avatarContatoChat)
        val nome = findViewById<TextView>(R.id.textoNomeJogadorChat)
        val status = findViewById<TextView>(R.id.textoStatusChat)
        nome.text = intent.getStringExtra(EXTRA_NOME) ?: if (grupoId != null) "Chat do grupo" else "Conversa"
        status.text = if (grupoId == null) "Conversa privada" else intent.getStringExtra("grupo_subtitulo") ?: "Conversa de grupo"
        
        if (grupoId == null) lifecycleScope.launch {
            val perfil = runCatching { social.contatoDaConversa(requireNotNull(amizadeId)) }.getOrNull()
            if (perfil != null) {
                nome.text = perfil.nome
                if (perfil.status.isNotBlank()) status.text = perfil.status
            }
            val avatar = perfil?.avatar ?: intent.getStringExtra(EXTRA_AVATAR).orEmpty()
            contato?.let { AvatarStorage.mostrar(this@ChatActivity, it, avatar) }
            adaptador.notifyDataSetChanged()
        }
        findViewById<View>(R.id.buttonVoltarChat).setOnClickListener { finish() }
        findViewById<View>(R.id.botaoMenuChat).setOnClickListener { abrirMenu() }
        findViewById<View>(R.id.botaoImagemChat).setOnClickListener { escolherFoto.launch("image/*") }
        findViewById<View>(R.id.buttonEnviarMensagem).setOnClickListener {
            val texto = campo.text.toString().trim()
            if (texto.isNotEmpty()) enviar(texto)
        }
    }

    private fun enviar(texto: String, foto: ByteArray? = null) {
        if (enviando || bloqueado) return
        enviando = true
        atualizarCompositor()
        lifecycleScope.launch {
            try {
                when {
                    foto != null -> social.enviarFoto(amizadeId, grupoId, canalId, foto)
                    grupoId != null && canalId != null -> social.enviarCanal(grupoId!!, canalId!!, texto)
                    grupoId != null -> social.enviarGrupo(grupoId!!, texto)
                    else -> social.enviar(amizadeId!!, texto)
                }
                if (foto == null && campo.text.toString().trim() == texto) campo.text.clear()
            } catch (e: Exception) { falha(if (foto == null) "Mensagem não enviada" else "Foto não enviada", e) }
            finally { enviando = false; atualizarCompositor() }
        }
    }

    private fun mostrarFoto(bytes: ByteArray, confirmarEnvio: Boolean) {
        val imagem = FotosChat.decodificar(bytes, 720) ?: return
        val enviarFoto: (() -> Unit)? = if (confirmarEnvio) ({ enviar("Foto", bytes) }) else null
        DialogosGameTracker.exibir(this, if (confirmarEnvio) "Enviar foto" else "Foto",
            if (confirmarEnvio) "Confira a imagem antes de enviar." else null,
            if (confirmarEnvio) "Enviar" else null, enviarFoto,
            if (confirmarEnvio) "Cancelar" else "Fechar") { corpo ->
            corpo.addView(ImageView(this).apply {
                setImageBitmap(imagem)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "Foto da conversa"
            }, LinearLayout.LayoutParams(-1, dp(230)))
        }
    }

    private fun atualizarCompositor() {
        findViewById<View>(R.id.buttonEnviarMensagem).isEnabled = !enviando && !bloqueado
        findViewById<View>(R.id.botaoImagemChat).isEnabled = !enviando && !bloqueado
        campo.isEnabled = !bloqueado
        campo.hint = if (bloqueado) "Jogador bloqueado" else "Digite uma mensagem..."
    }

    private fun abrirMenu() {
        val opcoes = mutableListOf("Silenciar mensagens", "Tema claro ou escuro", "Excluir conversa")
        if (amizadeId != null) opcoes.add(if (bloqueado) "Desbloquear jogador" else "Bloquear jogador")
        DialogosGameTracker.menu(this, "Opções da conversa", opcoes) { opcao ->
            when (opcao) {
                0 -> {
                    val ate = preferencias.silenciadoAte(conversa)
                    val atual = when {
                        ate == Long.MAX_VALUE -> 3
                        ate <= System.currentTimeMillis() -> 0
                        ate - System.currentTimeMillis() <= 3_600_000L -> 1
                        else -> 2
                    }
                    DialogosGameTracker.unica(this, "Silenciar conversa",
                        listOf("Notificações ativadas", "1 hora", "8 horas", "Sempre"), atual,
                        "Mensagens continuarão chegando normalmente.", "Salvar") {
                        preferencias.silenciar(conversa, listOf(0, 1, 8, null)[it])
                    }
                }
                1 -> com.example.gametracker.utils.PreferenciasVisuais.escolherTema(this)
                2 -> DialogosGameTracker.confirmar(this, "Excluir conversa?",
                    "As mensagens serão removidas do seu histórico neste aparelho.", "Excluir", sim = {
                        preferencias.ocultar(conversa)
                        adaptador.atualizar(emptyList())
                    })
                3 -> confirmarBloqueio()
            }
        }
    }

    private fun confirmarBloqueio() {
        val id = amizadeId ?: return
        val bloquear = !bloqueado
        val acao = if (bloquear) "Bloquear" else "Desbloquear"
        DialogosGameTracker.confirmar(this, "$acao jogador?",
            if (bloquear) "Isso impede novas mensagens nesta conversa." else "Vocês poderão enviar mensagens novamente.",
            acao, sim = {
                lifecycleScope.launch {
                    try {
                        social.definirBloqueio(id, bloquear)
                        bloqueado = bloquear
                        atualizarCompositor()
                    } catch (e: Exception) { falha("Não foi possível alterar o bloqueio", e) }
                }
            })
    }

    override fun onStart() {
        super.onStart()
        if (!::lista.isInitialized) return
        amizadeId?.let { id -> lifecycleScope.launch {
            runCatching { social.estaBloqueado(id) }.onSuccess { bloqueado = it; atualizarCompositor() }
        } }
        val callback: (List<SocialRepository.Mensagem>, Exception?) -> Unit = { mensagens, erro ->
            if (erro != null) falha("Não foi possível carregar a conversa", erro)
            else {
                val ocultar = preferencias.ocultoAte(conversa)
                adaptador.atualizar(mensagens.filter { it.timestamp == 0L || it.timestamp > ocultar })
                val ultima = mensagens.lastOrNull()
                val id = amizadeId
                if (id != null && ultima != null && ultima.id != ultimaLida) {
                    ultimaLida = ultima.id
                    lifecycleScope.launch { runCatching { social.marcarVista(id, ultima.id) }.onFailure { ultimaLida = null } }
                }
            }
        }
        escuta = when {
            grupoId != null && canalId != null -> social.acompanharMensagensCanal(grupoId!!, canalId!!, callback)
            grupoId != null -> social.acompanharMensagensGrupo(grupoId!!, callback)
            else -> social.acompanharMensagens(amizadeId!!, callback)
        }
    }

    override fun onStop() { escuta?.remove(); escuta = null; super.onStop() }

    private fun falha(motivo: String, erro: Exception) {
        if (erro is CancellationException) throw erro
        Toast.makeText(this, "$motivo: ${erro.localizedMessage}", Toast.LENGTH_LONG).show()
    }

    private inner class MensagensAdapter : RecyclerView.Adapter<Linha>() {
        private var dados = emptyList<SocialRepository.Mensagem>()
        private val data = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        private val hora = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun atualizar(novos: List<SocialRepository.Mensagem>) {
            val estavaNoFim = dados.isEmpty() || !lista.canScrollVertically(1)
            dados = novos
            notifyDataSetChanged()
            if (novos.isNotEmpty() && estavaNoFim) lista.scrollToPosition(novos.lastIndex)
        }
        override fun getItemCount() = dados.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Linha(
            layoutInflater.inflate(R.layout.social_mensagem, parent, false)
        )
        override fun onBindViewHolder(holder: Linha, position: Int) {
            val msg = dados[position]
            val minha = msg.autorId == social.uid
            val atual = if (msg.timestamp > 0L) data.format(Date(msg.timestamp)) else ""
            val anterior = dados.getOrNull(position - 1)?.let { data.format(Date(it.timestamp)) }
            holder.dia.visibility = if (atual.isNotEmpty() && atual != anterior) View.VISIBLE else View.GONE
            holder.dia.text = if (atual == data.format(Date())) "Hoje" else atual
            holder.linha.gravity = if (minha) Gravity.END else Gravity.START
            holder.avatar.visibility = if (minha || grupoId != null) View.GONE else View.VISIBLE
            holder.avatar.setImageDrawable(contato?.drawable?.constantState?.newDrawable(resources))
            holder.balao.setBackgroundResource(if (minha) R.drawable.bg_bolha_enviada else R.drawable.bg_bolha_recebida)
            holder.texto.setTextColor(getColor(if (minha) R.color.black else R.color.texto_bolha_recebida))
            holder.autor.visibility = if (grupoId == null) View.GONE else View.VISIBLE
            if (grupoId != null) {
                holder.autor.setTextColor(getColor(if (minha) R.color.black else R.color.texto_secundario))
                holder.autor.text = if (minha) "Você" else nomesGrupo[msg.autorId] ?: "Jogador"
                if (!minha && msg.autorId.isNotEmpty() && !nomesGrupo.containsKey(msg.autorId)) {
                    nomesGrupo[msg.autorId] = null
                    lifecycleScope.launch {
                        val nome = runCatching { social.perfilPublico(msg.autorId)?.nome }.getOrNull()
                        if (nome != null) {
                            nomesGrupo[msg.autorId] = nome
                            lista.post { notifyDataSetChanged() }
                        }
                    }
                }
            }
            holder.texto.maxWidth = (resources.displayMetrics.widthPixels * .68f).toInt()
            val foto = msg.foto?.toBytes()
            val mini = foto?.let { FotosChat.decodificar(it, 200) }
            holder.imagem.setImageBitmap(mini)
            holder.imagem.visibility = if (mini != null) View.VISIBLE else View.GONE
            holder.imagem.setOnClickListener { if (foto != null) mostrarFoto(foto, false) }
            holder.texto.visibility = if (mini == null) View.VISIBLE else View.GONE
            holder.texto.text = msg.texto
            holder.hora.text = if (msg.timestamp > 0L) hora.format(Date(msg.timestamp)) else "Enviando…"
            holder.hora.setTextColor(if (minha) 0xFF432C50.toInt() else getColor(R.color.texto_secundario))
            holder.balao.setOnLongClickListener(if (grupoId == null) null else View.OnLongClickListener {
                DialogosGameTracker.confirmar(this@ChatActivity, "Excluir mensagem?",
                    "Deseja apagar esta mensagem do grupo?", "Excluir", sim = {
                        lifecycleScope.launch {
                            try { social.apagarMensagemGrupo(grupoId!!, canalId, msg.id) }
                            catch (e: Exception) { falha("Não foi possível excluir a mensagem", e) }
                        }
                    })
                true
            })
        }
    }
    private class Linha(view: View) : RecyclerView.ViewHolder(view) {
        val dia: TextView = view.findViewById(R.id.socialDia)
        val linha: LinearLayout = view.findViewById(R.id.socialLinha)
        val avatar: ImageView = view.findViewById(R.id.socialAvatar)
        val balao: LinearLayout = view.findViewById(R.id.socialBalao)
        val autor: TextView = view.findViewById(R.id.socialAutor)
        val texto: TextView = view.findViewById(R.id.socialTexto)
        val imagem: ImageView = view.findViewById(R.id.socialFoto)
        val hora: TextView = view.findViewById(R.id.socialHora)
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_AMIZADE_ID = "amizade_id"
        const val EXTRA_GRUPO_ID = "grupo_id"
        const val EXTRA_CANAL_ID = "canal_id"
        const val EXTRA_NOME = "nome_conversa"
        const val EXTRA_AVATAR = "avatar_conversa"
    }
}
