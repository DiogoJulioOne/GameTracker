package com.example.gametracker.telas

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.gametracker.MainActivity
import com.example.gametracker.R
import com.example.gametracker.dados.FirebaseUsuarioRepository
import com.example.gametracker.utils.AnimacoesLeves
import com.example.gametracker.utils.DialogosGameTracker
import com.example.gametracker.utils.FundoPerfil
import com.example.gametracker.utils.FundosPerfil
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Visual do Claude integrado ao fluxo existente de autenticação do GameTracker. */
class LoginActivity : AppCompatActivity() {
    private val usuarios by lazy { FirebaseUsuarioRepository() }
    private lateinit var email: EditText
    private lateinit var senha: EditText
    private lateinit var entrar: Button
    private lateinit var criarConta: Button
    private lateinit var recuperar: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        email = findViewById(R.id.etEmail)
        senha = findViewById(R.id.etSenha)
        entrar = findViewById(R.id.btnEntrar)
        criarConta = findViewById(R.id.btnCriarConta)
        recuperar = findViewById(R.id.tvEsqueciSenha)

        AnimacoesLeves.entrada(findViewById(android.R.id.content))
        email.doAfterTextChanged { email.error = null }
        senha.doAfterTextChanged { senha.error = null }

        entrar.setOnClickListener { fazerLogin() }
        senha.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                fazerLogin()
                true
            } else false
        }
        criarConta.setOnClickListener {
            startActivity(Intent(this, CadastroActivity::class.java))
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            finish()
        }
        recuperar.setOnClickListener { recuperarSenha() }
        validarSessaoAtiva()
    }

    override fun onResume() {
        super.onResume()
        findViewById<ImageView>(R.id.bannerFundoLogin).setImageResource(FundosPerfil.doLogin(this).imagem)
    }

    private fun fazerLogin() {
        val endereco = email.text.toString().trim()
        val password = senha.text.toString()
        when {
            endereco.isEmpty() -> mostrarErro(email, FormValidation.REQUIRED_EMAIL)
            !FormValidation.emailValido(endereco) -> mostrarErro(email, FormValidation.INVALID_EMAIL)
            password.isEmpty() -> mostrarErro(senha, FormValidation.REQUIRED_PASSWORD)
            else -> {
                bloquearFormulario(true)
                lifecycleScope.launch {
                    try {
                        val uid = usuarios.fazerLogin(endereco, password)
                        val perfil = usuarios.carregarUsuarioAtual(uid)
                        if (perfil == null) {
                            usuarios.signOut()
                            error("Seu perfil não foi encontrado.")
                        }
                        FundosPerfil.guardar(this@LoginActivity, uid, FundoPerfil.porId(perfil[FundosPerfil.CAMPO_USUARIO]))
                        abrirBiblioteca()
                    } catch (_: Exception) {
                        Toast.makeText(this@LoginActivity,
                            "Não foi possível entrar. Confira o e-mail, a senha e sua conexão.",
                            Toast.LENGTH_LONG).show()
                        bloquearFormulario(false)
                    }
                }
            }
        }
    }

    private fun recuperarSenha() {
        val campo = EditText(this).apply {
            hint = "E-mail"
            setText(email.text.toString().trim())
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine()
            setTextColor(getColor(R.color.texto))
            setHintTextColor(getColor(R.color.texto_secundario))
            setBackgroundResource(R.drawable.bg_campo)
            val margem = (12 * resources.displayMetrics.density).toInt()
            setPadding(margem, margem, margem, margem)
        }
        DialogosGameTracker.exibir(this, "Recuperar senha", "Enviaremos um link para o e-mail da conta.",
            "Enviar link", { enviarRecuperacao(campo.text.toString().trim()) }, validar = {
                FormValidation.emailValido(campo.text.toString().trim()).also { valido ->
                    if (!valido) mostrarErro(campo, FormValidation.INVALID_EMAIL)
                }
            }) { corpo -> corpo.addView(campo) }
    }

    private fun enviarRecuperacao(endereco: String) {
        bloquearFormulario(true)
        lifecycleScope.launch {
            try {
                FirebaseAuth.getInstance().sendPasswordResetEmail(endereco).await()
                Toast.makeText(this@LoginActivity,
                    "Se o e-mail estiver cadastrado, você receberá um link de recuperação.",
                    Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this@LoginActivity,
                    "Não foi possível solicitar a recuperação agora.",
                    Toast.LENGTH_LONG).show()
            } finally {
                bloquearFormulario(false)
            }
        }
    }

    private fun validarSessaoAtiva() {
        val uid = usuarios.getCurrentUserUid() ?: return
        lifecycleScope.launch {
            try {
                val perfil = usuarios.carregarUsuarioAtual(uid)
                if (perfil != null) {
                    FundosPerfil.guardar(this@LoginActivity, uid, FundoPerfil.porId(perfil[FundosPerfil.CAMPO_USUARIO]))
                    abrirBiblioteca()
                } else usuarios.signOut()
            } catch (_: Exception) {
                // Conexão ausente não invalida a sessão já autenticada.
            }
        }
    }

    private fun bloquearFormulario(ocupado: Boolean) {
        email.isEnabled = !ocupado
        senha.isEnabled = !ocupado
        entrar.isEnabled = !ocupado
        criarConta.isEnabled = !ocupado
        recuperar.isEnabled = !ocupado
    }

    private fun mostrarErro(campo: EditText, mensagem: String) {
        campo.error = mensagem
        campo.requestFocus()
    }

    private fun abrirBiblioteca() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
