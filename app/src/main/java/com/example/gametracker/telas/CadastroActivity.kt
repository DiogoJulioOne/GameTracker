package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.R
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.utils.AnimacoesLeves
import com.example.gametracker.utils.FundosPerfil
import kotlinx.coroutines.launch

/** Cadastro do Claude adaptado ao Firestore e à navegação do GameTracker original. */
class CadastroActivity : AppCompatActivity() {
    private val usuarios by lazy { FirebaseUsuarioRepository() }
    private lateinit var nome: EditText
    private lateinit var nickname: EditText
    private lateinit var email: EditText
    private lateinit var senha: EditText
    private lateinit var confirmar: EditText
    private lateinit var cadastrar: Button
    private lateinit var jaTemConta: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_cadastro)
        val rolagem = findViewById<ScrollView>(R.id.rolagemCadastro)
        ViewCompat.setOnApplyWindowInsetsListener(rolagem) { view, insets ->
            val areaOcupada = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.setPadding(areaOcupada.left, areaOcupada.top, areaOcupada.right, areaOcupada.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rolagem)
        AnimacoesLeves.entrada(findViewById(android.R.id.content))
        nome = findViewById(R.id.etNome)
        nickname = findViewById(R.id.etNickname)
        email = findViewById(R.id.etEmail)
        senha = findViewById(R.id.etSenha)
        confirmar = findViewById(R.id.etConfirmarSenha)
        cadastrar = findViewById(R.id.btnCriarConta)
        jaTemConta = findViewById(R.id.tvJaTemConta)

        listOf(nome, nickname, email, senha, confirmar).forEach { campo ->
            campo.doAfterTextChanged { campo.error = null }
        }
        cadastrar.setOnClickListener { cadastrarConta() }
        jaTemConta.setOnClickListener { voltarParaLogin() }
        confirmar.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                cadastrarConta()
                true
            } else false
        }
    }

    override fun onResume() {
        super.onResume()
        findViewById<ImageView>(R.id.bannerFundoLogin).setImageResource(FundosPerfil.doLogin(this).imagem)
    }

    private fun cadastrarConta() {
        val nomeDigitado = nome.text.toString().trim()
        val nickDigitado = nickname.text.toString().trim()
        val emailDigitado = email.text.toString().trim().lowercase()
        val senhaDigitada = senha.text.toString()
        val confirmacaoDigitada = confirmar.text.toString()
        when {
            nomeDigitado.isBlank() -> mostrarErro(nome, "Informe seu nome.")
            nomeDigitado.length < 3 -> mostrarErro(nome, "O nome deve ter pelo menos 3 caracteres.")
            !FormValidation.nicknameValido(nickDigitado) -> mostrarErro(nickname,
                "O nickname deve ter entre 3 e 30 caracteres, sem '/'.")
            emailDigitado.isEmpty() -> mostrarErro(email, FormValidation.REQUIRED_EMAIL)
            !FormValidation.emailValido(emailDigitado) -> mostrarErro(email, FormValidation.INVALID_EMAIL)
            senhaDigitada.isEmpty() -> mostrarErro(senha, FormValidation.REQUIRED_PASSWORD)
            senhaDigitada.length < FormValidation.MIN_PASSWORD_LENGTH -> mostrarErro(senha,
                "A senha deve ter pelo menos 6 caracteres.")
            confirmacaoDigitada.isEmpty() -> mostrarErro(confirmar, "Confirme sua senha.")
            confirmacaoDigitada != senhaDigitada -> mostrarErro(confirmar, "As senhas não coincidem.")
            else -> {
                bloquearFormulario(true)
                lifecycleScope.launch {
                    try {
                        usuarios.cadastrarComEmailESenha(
                            nome = nomeDigitado,
                            email = emailDigitado,
                            senha = senhaDigitada,
                            nicknameOpcional = nickDigitado
                        )
                        Toast.makeText(this@CadastroActivity, "Conta criada com sucesso.",
                            Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this@CadastroActivity, PerfilActivity::class.java))
                        finish()
                    } catch (erro: Exception) {
                        val mensagem = erro.localizedMessage ?: "Não foi possível criar sua conta."
                        if (mensagem.contains("nickname", ignoreCase = true))
                            mostrarErro(nickname, mensagem)
                        else Toast.makeText(this@CadastroActivity, mensagem, Toast.LENGTH_LONG).show()
                        bloquearFormulario(false)
                    }
                }
            }
        }
    }

    private fun bloquearFormulario(ocupado: Boolean) {
        listOf(nome, nickname, email, senha, confirmar).forEach { it.isEnabled = !ocupado }
        cadastrar.isEnabled = !ocupado
        jaTemConta.isEnabled = !ocupado
    }

    private fun mostrarErro(campo: EditText, mensagem: String) {
        campo.error = mensagem
        campo.requestFocus()
    }

    private fun voltarParaLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        finish()
    }
}
