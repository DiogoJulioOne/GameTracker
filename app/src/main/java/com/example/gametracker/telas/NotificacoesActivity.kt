package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ImageView
import android.view.Gravity
import com.example.gametracker.utils.AvatarStorage
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.utils.VisualGameTracker
import com.example.gametracker.dados.SocialRepository
import com.example.gametracker.utils.SocialInterface as UI
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.widget.Toast
import android.widget.TextView
import android.view.View
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

/** Central de atividades enquanto o aplicativo está aberto; não envia push com o app fechado. */
class NotificacoesActivity : AppCompatActivity() {
    private val preferencias by lazy { com.example.gametracker.utils.PreferenciasConversa(this) }
    private val social = SocialRepository()
    private lateinit var lista: LinearLayout
    private var ouvinteAmigos: ListenerRegistration? = null
    private var ouvinteConvites: ListenerRegistration? = null
    private val ouvintesMensagens = mutableMapOf<String, ListenerRegistration>()
    private val atividades = linkedMapOf<String, Item>()
    private var versao = 0

    private val db = FirebaseFirestore.getInstance()

    private var ouvintePedidos: ListenerRegistration? = null

    private data class PedidoAmizade(
        val id: String,
        val remetenteId: String,
        val destinatarioId: String
    )

    private var pedidosPendentes = emptyList<PedidoAmizade>()
    private val perfisPedidos = mutableMapOf<String, SocialRepository.Jogador?>()
    private val buscasPedidos = mutableSetOf<String>()
    private val pedidosEmResposta = mutableSetOf<String>()

    private data class Item(val titulo: String, val descricao: String, val instante: Long, val abrir: () -> Unit)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_atividades)
        lista = findViewById(R.id.listaAtividades)
        findViewById<View>(R.id.buttonVoltarAtividades).setOnClickListener { finish() }
        mostrar()
    }

    override fun onStart() {
        super.onStart()
        val token = ++versao
        acompanharPedidos(token)
        ouvinteConvites = social.acompanharConvites { convites, erro ->
            if (token != versao) return@acompanharConvites
            atividades.keys.filter { it.startsWith("convite:") }.toList().forEach(atividades::remove)
            if (erro == null) convites.forEach { convite ->
                atividades["convite:${convite.id}"] = Item("✉ Convite para grupo",
                    "Você foi convidado para ${convite.nomeGrupo}", System.currentTimeMillis()) {
                    startActivity(Intent(this, GruposActivity::class.java))
                }
            }
            mostrar()
        }
        ouvinteAmigos = social.acompanharAmizades { amigos, erro ->
            if (token != versao) return@acompanharAmizades
            atividades.keys.filter { it.startsWith("amigo:") }.toList().forEach(atividades::remove)
            val ids = amigos.map { it.id }.toSet()
            (ouvintesMensagens.keys - ids).forEach { id -> ouvintesMensagens.remove(id)?.remove() }
            if (erro == null) amigos.forEach { amizade ->
                val outro = amizade.participantes.firstOrNull { it != social.uid } ?: return@forEach
                atividades["amigo:${amizade.id}"] = Item("🎮 Você tem um amigo!",
                    "Uma nova amizade está disponível. Toque para ver o perfil.", amizade.criadoEm) {
                    startActivity(Intent(this, PerfilPublicoActivity::class.java)
                        .putExtra(PerfilPublicoActivity.EXTRA_UID, outro))
                }
                if (amizade.id !in ouvintesMensagens && ouvintesMensagens.size < 30) {
                    ouvintesMensagens[amizade.id] = social.acompanharUltimaMensagem(amizade.id) { msg ->
                        if (token != versao) return@acompanharUltimaMensagem
                        atividades.remove("mensagem:${amizade.id}")
                        if (msg != null && msg.autorId != social.uid &&
                            preferencias.silenciadoAte(amizade.id) <= System.currentTimeMillis() &&
                            (msg.timestamp == 0L || msg.timestamp > preferencias.ocultoAte(amizade.id))) lifecycleScope.launch {
                            val visto = try { social.mensagemVista(amizade.id) } catch (_: Exception) { null }
                            if (token != versao) return@launch
                            if (msg.id != visto) atividades["mensagem:${amizade.id}"] = Item(
                                "💬 Mensagem de amigo", msg.texto, msg.timestamp) {
                                startActivity(Intent(this@NotificacoesActivity, ChatActivity::class.java)
                                    .putExtra(ChatActivity.EXTRA_AMIZADE_ID, amizade.id)
                                    .putExtra(ChatActivity.EXTRA_NOME, "Amigo"))
                            }
                            mostrar()
                        }
                        mostrar()
                    }
                }
            }
            mostrar()
        }
    }

    override fun onStop() {
        ++versao
        ouvinteAmigos?.remove(); ouvinteAmigos = null
        ouvinteConvites?.remove(); ouvinteConvites = null
        ouvintePedidos?.remove()
        ouvintePedidos = null
        ouvintesMensagens.values.forEach { it.remove() }; ouvintesMensagens.clear()
        super.onStop()
    }


    private fun acompanharPedidos(token: Int) {
        ouvintePedidos?.remove()

        ouvintePedidos = db.collection("pedidosAmizade")
            .whereEqualTo("destinatarioId", social.uid)
            .addSnapshotListener { snapshot, erro ->

                if (token != versao) return@addSnapshotListener

                if (erro != null) {
                    Toast.makeText(
                        this,
                        "Erro ao receber pedidos: ${erro.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addSnapshotListener
                }

                pedidosPendentes = snapshot?.documents.orEmpty()
                    .filter { it.getString("status") == "pendente" }
                    .mapNotNull { doc ->
                        val remetente = doc.getString("remetenteId")
                            ?: return@mapNotNull null

                        PedidoAmizade(
                            id = doc.id,
                            remetenteId = remetente,
                            destinatarioId = social.uid
                        )
                    }

                mostrar()
            }
    }

    private fun responderPedido(
        pedido: PedidoAmizade,
        aceitar: Boolean
    ) {
        if (!pedidosEmResposta.add(pedido.id)) return
        lifecycleScope.launch {
            try {
                val refPedido = db.collection("pedidosAmizade")
                    .document(pedido.id)

                if (aceitar) {
                    val participantes = listOf(
                        pedido.remetenteId,
                        pedido.destinatarioId
                    ).sorted()

                    val amizadeId = participantes.joinToString("_")

                    val refAmizade = db.collection("amizades")
                        .document(amizadeId)

                    // Atualiza o pedido e cria a amizade juntos.
                    val batch = db.batch()

                    batch.update(refPedido, "status", "aceito")

                    batch.set(
                        refAmizade,
                        mapOf(
                            "participantes" to participantes,
                            "criadoEm" to FieldValue.serverTimestamp()
                        )
                    )

                    batch.commit().await()

                    Toast.makeText(
                        this@NotificacoesActivity,
                        "Amizade aceita!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    refPedido.update("status", "recusado").await()

                    Toast.makeText(
                        this@NotificacoesActivity,
                        "Pedido recusado.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@NotificacoesActivity,
                    "Erro: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                pedidosEmResposta.remove(pedido.id)
            }
        }
    }


    private fun buscarPerfilPedido(uid: String) {
        if (uid in perfisPedidos || !buscasPedidos.add(uid)) return
        val token = versao
        lifecycleScope.launch {
            val perfil = runCatching { social.perfilPublico(uid) }.getOrNull()
            buscasPedidos.remove(uid)
            if (token == versao && !isFinishing) {
                perfisPedidos[uid] = perfil
                mostrar()
            }
        }
    }

    private fun mostrar() {
        if (!::lista.isInitialized) return
        lista.removeAllViews()

        // Pedidos de amizade pendentes
        pedidosPendentes.forEach { pedido ->
            buscarPerfilPedido(pedido.remetenteId)
            val perfil = perfisPedidos[pedido.remetenteId]
            val card = layoutInflater.inflate(R.layout.item_pedido_amizade, lista, false)
            val avatar = card.findViewById<ImageView>(R.id.avatarPedido)
            card.findViewById<TextView>(R.id.nomePedido).text = perfil?.nome ?: "Jogador"
            card.findViewById<TextView>(R.id.apelidoPedido).text =
                if (perfil == null) "Quer adicionar você como amigo" else "@${perfil.nickname}"
            card.findViewById<View>(R.id.botaoVerPerfilPedido).setOnClickListener {
                startActivity(Intent(this, PerfilPublicoActivity::class.java)
                    .putExtra(PerfilPublicoActivity.EXTRA_UID, pedido.remetenteId))
            }
            card.findViewById<View>(R.id.botaoAceitarPedido).setOnClickListener { responderPedido(pedido, true) }
            card.findViewById<View>(R.id.botaoRecusarPedido).setOnClickListener { responderPedido(pedido, false) }
            lista.addView(card)
            lifecycleScope.launch {
                AvatarStorage.mostrar(this@NotificacoesActivity, avatar, perfil?.avatar.orEmpty())
            }
        }

        // Outras atividades
        if (atividades.isEmpty() && pedidosPendentes.isEmpty()) {
            lista.addView(TextView(this).apply {
                text = "Ainda não há atividades para mostrar."
                gravity = Gravity.CENTER
                textSize = 15f
                setTextColor(getColor(R.color.texto_secundario))
                setPadding(0, dp(36), 0, 0)
            })
            return
        }

        val hoje = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        atividades.values.sortedByDescending { it.instante }.take(60).forEach { item ->
            val card = layoutInflater.inflate(R.layout.item_atividade, lista, false)
            val icone = when {
                item.titulo.startsWith("✉") -> R.drawable.ic_gt_mail
                item.titulo.startsWith("💬") -> R.drawable.ic_gt_chat
                else -> R.drawable.ic_gt_groups
            }
            card.findViewById<ImageView>(R.id.iconeAtividade).setImageResource(icone)
            card.findViewById<TextView>(R.id.tituloAtividade).text =
                item.titulo.removePrefix("✉").removePrefix("🎮").removePrefix("💬").trim()
            card.findViewById<TextView>(R.id.descricaoAtividade).text = item.descricao
            card.findViewById<TextView>(R.id.horarioAtividade).apply {
                if (item.instante > 0) {
                    val dia = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(item.instante))
                    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.instante))
                    text = if (dia == hoje) "Hoje, $hora" else
                        SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(item.instante)) + ", $hora"
                } else visibility = View.GONE
            }
            card.findViewById<View>(R.id.botaoAbrirAtividade).setOnClickListener { item.abrir() }
            lista.addView(card)
        }
    }

    private fun dp(n: Int) = UI.dp(this, n)
}
