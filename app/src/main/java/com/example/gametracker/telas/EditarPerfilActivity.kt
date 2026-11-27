package com.example.gametracker.telas

import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.dados.JogoRepository
import com.example.gametracker.utils.AvatarStorage
import com.example.gametracker.utils.SeletorVisual
import com.example.gametracker.utils.FundoPerfil
import com.example.gametracker.utils.FundosPerfil
import com.example.gametracker.utils.StatusGamer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class EditarPerfilActivity : AppCompatActivity() {
    private val usuarios = FirebaseUsuarioRepository()
    private val jogos by lazy { JogoRepository(this) }
    private var uid: String? = null
    private var avatarAtual = "avatar_1"
    private var fotoNova: Uri? = null
    private var carregamentoAvatar: Job? = null
    private var fundoAtual = FundoPerfil.PADRAO
    private var statusAtual: String? = null
    private var statusNovo: String? = null
    private var emailOriginal = ""
    private lateinit var selecionarFoto: ActivityResultLauncher<PickVisualMediaRequest>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_perfil)

        selecionarFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                fotoNova = uri
                mostrarAvatar("uri:$uri")
            }
        }
        findViewById<ImageButton>(R.id.buttonCancelarEditar).setOnClickListener { finish() }
        listOf(R.id.imagemAvatarPreview, R.id.alterarAvatar).forEach { id ->
            findViewById<android.view.View>(id).setOnClickListener { escolherAvatar() }
        }
        findViewById<TextView>(R.id.alterarFundo).setOnClickListener { escolherFundo() }
        findViewById<Button>(R.id.buttonSalvarEditar).setOnClickListener { salvar() }
        findViewById<TextView>(R.id.editarStatusTexto).setOnClickListener {
            StatusGamer.escolher(this, statusNovo ?: statusAtual) { status ->
                statusNovo = status
                findViewById<TextView>(R.id.editarStatusTexto).text = status
            }
        }
        carregar()
    }

    private fun escolherAvatar() {
        if (uid == null) return
        val avatares = (1..6).map { "avatar_$it" }
        val atual = if (fotoNova == null) avatares.indexOf(avatarAtual) else -1
        val miniaturas = avatares.mapIndexed { indice, chave ->
            SeletorVisual.Miniatura(AvatarStorage.recursoPadrao(chave), "Avatar ${indice + 1}")
        }
        SeletorVisual.exibir(this, "Escolher avatar", miniaturas, atual, circular = true, abrirGaleria = {
            selecionarFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { indice ->
            fotoNova = null
            avatarAtual = avatares[indice]
            mostrarAvatar(avatarAtual)
        }
    }

    private fun mostrarAvatar(codigo: String) {
        carregamentoAvatar?.cancel()
        carregamentoAvatar = lifecycleScope.launch {
            AvatarStorage.mostrar(this@EditarPerfilActivity, findViewById(R.id.imagemAvatarPreview), codigo)
        }
    }

    private fun escolherFundo() {
        val atual = uid ?: return
        val fundos = FundoPerfil.entries
        val miniaturas = fundos.map { SeletorVisual.Miniatura(it.imagem, it.descricao) }
        SeletorVisual.exibir(this, "Alterar fundo", miniaturas, fundoAtual.ordinal, circular = false) { indice ->
            val fundo = fundos[indice]
            if (fundo == fundoAtual) return@exibir
            val botao = findViewById<TextView>(R.id.alterarFundo)
            botao.isEnabled = false
            botao.text = "Salvando fundo…"
            lifecycleScope.launch {
                try {
                    usuarios.salvarFundoPerfil(atual, fundo)
                    FundosPerfil.guardar(this@EditarPerfilActivity, atual, fundo)
                    aplicarFundo(fundo)
                    Toast.makeText(this@EditarPerfilActivity, "Fundo atualizado.", Toast.LENGTH_SHORT).show()
                } catch (cancelado: CancellationException) {
                    throw cancelado
                } catch (_: Exception) {
                    Toast.makeText(this@EditarPerfilActivity, "Não foi possível salvar o fundo.", Toast.LENGTH_LONG).show()
                } finally {
                    botao.text = "Alterar fundo"
                    botao.isEnabled = true
                }
            }
        }
    }

    private fun aplicarFundo(fundo: FundoPerfil) {
        fundoAtual = fundo
        findViewById<ImageView>(R.id.previewFundoPerfil).setImageResource(fundo.imagem)
    }

    private fun carregar() {
        lifecycleScope.launch {
            val atual = usuarios.getCurrentUserUid() ?: run { finish(); return@launch }
            try {
                try { usuarios.sincronizarEmailVerificado() } catch (_: Exception) { }
                val dados = usuarios.carregarUsuarioAtual(atual) ?: error("Perfil inexistente")
                fun texto(campo: String) = dados[campo] as? String ?: ""
                findViewById<EditText>(R.id.inputNome).setText(texto("nome"))
                findViewById<EditText>(R.id.inputNickname).setText(texto("nickname"))
                emailOriginal = texto("email")
                findViewById<EditText>(R.id.inputEmail).setText(emailOriginal)
                findViewById<EditText>(R.id.inputBio).setText(texto("bio"))
                val favorito = findViewById<AutoCompleteTextView>(R.id.inputJogoFavorito)
                favorito.setText(texto("jogoFavorito"))
                avatarAtual = texto("avatar").ifBlank { "avatar_1" }
                aplicarFundo(FundoPerfil.porId(dados[FundosPerfil.CAMPO_USUARIO]))
                uid = atual
                mostrarAvatar(avatarAtual)
                statusAtual = usuarios.lerStatusGamer(atual)
                if (statusNovo == null) {
                    findViewById<TextView>(R.id.editarStatusTexto).text = statusAtual ?: "Definir status"
                }
                try {
                    val titulos = jogos.listar(atual).map { it.titulo }
                    favorito.setAdapter(ArrayAdapter(this@EditarPerfilActivity,
                        android.R.layout.simple_dropdown_item_1line, titulos))
                } catch (_: Exception) { /* edição do perfil independe da biblioteca */ }
            } catch (erro: Exception) {
                Toast.makeText(this@EditarPerfilActivity,
                    "Não foi possível carregar o perfil.", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun salvar() {
        val atual = uid ?: return
        val nome = findViewById<EditText>(R.id.inputNome).text.toString().trim()
        val nickname = findViewById<EditText>(R.id.inputNickname).text.toString().trim()
        val email = findViewById<EditText>(R.id.inputEmail).text.toString().trim()
        val bio = findViewById<EditText>(R.id.inputBio).text.toString().trim()
        val favorito = findViewById<AutoCompleteTextView>(R.id.inputJogoFavorito).text.toString().trim()
        if (nome.isBlank() || nickname.length !in 3..30) {
            Toast.makeText(this, "Informe nome e nickname (3 a 30 caracteres).", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Informe um email válido.", Toast.LENGTH_SHORT).show()
            return
        }
        val botao = findViewById<Button>(R.id.buttonSalvarEditar)
        botao.isEnabled = false
        lifecycleScope.launch {
            try {
                val emailPendente = !email.equals(emailOriginal, ignoreCase = true)
                if (emailPendente) usuarios.solicitarTrocaEmail(email)
                val avatarSalvo = when {
                    fotoNova != null -> AvatarStorage.enviarFoto(this@EditarPerfilActivity, atual, fotoNova!!)
                    else -> avatarAtual
                }
                usuarios.salvarPerfil(
                    uid = atual, nome = nome, nickname = nickname,
                    bio = bio, jogoFavorito = favorito, avatar = avatarSalvo
                )
                statusNovo?.takeIf { it != statusAtual }?.let { escolha ->
                    try {
                        usuarios.salvarStatusGamer(atual, escolha)
                        statusAtual = escolha
                    } catch (_: Exception) {
                        Toast.makeText(this@EditarPerfilActivity,
                            "Perfil salvo. Não foi possível publicar o status.", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                }
                Toast.makeText(this@EditarPerfilActivity,
                    if (emailPendente) "Perfil salvo. Confirme o novo email pelo link enviado."
                    else "Perfil salvo com sucesso!", Toast.LENGTH_LONG).show()
                finish()
            } catch (erro: Exception) {
                Toast.makeText(this@EditarPerfilActivity,
                    erro.localizedMessage ?: "Não foi possível salvar. Tente novamente.",
                    Toast.LENGTH_LONG).show()
            } finally {
                botao.isEnabled = true
            }
        }
    }
}
