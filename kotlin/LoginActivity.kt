package com.example.gametracker

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged

class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etSenha: EditText
    private lateinit var btnEntrar: Button
    private lateinit var btnCriarConta: Button
    private lateinit var tvEsqueciSenha: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        bindViews()
        setupErrorClearing()
        setupListeners()
    }

    // ---------------------------------------------------------------------
    // Views e eventos
    // ---------------------------------------------------------------------

    private fun bindViews() {
        etEmail = findViewById(R.id.etEmail)
        etSenha = findViewById(R.id.etSenha)
        btnEntrar = findViewById(R.id.btnEntrar)
        btnCriarConta = findViewById(R.id.btnCriarConta)
        tvEsqueciSenha = findViewById(R.id.tvEsqueciSenha)
    }

    /** Remove a mensagem de erro assim que o usuário volta a digitar no campo. */
    private fun setupErrorClearing() {
        etEmail.doAfterTextChanged { etEmail.error = null }
        etSenha.doAfterTextChanged { etSenha.error = null }
    }

    private fun setupListeners() {
        btnEntrar.setOnClickListener { onEntrarClicked() }
        tvEsqueciSenha.setOnClickListener { onEsqueciSenhaClicked() }
        btnCriarConta.setOnClickListener { onCriarContaClicked() }

        // Botão "concluído" do teclado dispara o mesmo fluxo do botão Entrar
        etSenha.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onEntrarClicked()
                true
            } else {
                false
            }
        }
    }

    private fun onEntrarClicked() {
        val email = etEmail.text.toString().trim()
        val senha = etSenha.text.toString()

        if (!validateLoginForm(email, senha)) return

        signIn(email, senha)
    }

    private fun onCriarContaClicked() {
        // RegisterActivity foi criada junto com este layout.
        // TODO [NAVEGAÇÃO]: se o projeto usa Navigation Component ou outro mecanismo
        //  de navegação, substituir este Intent pela navegação existente.
        startActivity(Intent(this, RegisterActivity::class.java))
    }

    private fun onEsqueciSenhaClicked() {
        // TODO [FIREBASE-AUTH / RECUPERAÇÃO DE SENHA]: definir o fluxo conforme o projeto.
        //  Este layout só possui o link "Esqueci minha senha"; não existe tela nem campo
        //  de recuperação neste design.
        //  Opção A: abrir a tela de recuperação de senha que já exista no projeto.
        //  Opção B: validar o e-mail digitado em etEmail (FormValidation.isEmailValid)
        //           e chamar FirebaseAuth.getInstance().sendPasswordResetEmail(email).
        Log.w(TAG, "Recuperação de senha: integração pendente.")
    }

    // ---------------------------------------------------------------------
    // Validação
    // ---------------------------------------------------------------------

    /** Valida os campos e exibe o erro no primeiro campo inválido. */
    private fun validateLoginForm(email: String, senha: String): Boolean {
        etEmail.error = null
        etSenha.error = null

        return when {
            email.isEmpty() -> {
                showError(etEmail, FormValidation.ERROR_REQUIRED_EMAIL)
                false
            }
            !FormValidation.isEmailValid(email) -> {
                showError(etEmail, FormValidation.ERROR_INVALID_EMAIL)
                false
            }
            senha.isEmpty() -> {
                showError(etSenha, FormValidation.ERROR_REQUIRED_PASSWORD)
                false
            }
            else -> true
        }
    }

    private fun showError(field: EditText, message: String) {
        field.error = message
        field.requestFocus()
    }

    // ---------------------------------------------------------------------
    // PONTO DE INTEGRAÇÃO COM FIREBASE AUTHENTICATION
    // ---------------------------------------------------------------------

    /**
     * Chamada somente depois que o formulário foi validado.
     *
     * TODO [FIREBASE-AUTH / LOGIN]:
     *  1. Chamar FirebaseAuth.getInstance().signInWithEmailAndPassword(email, senha)
     *     (ou o componente de autenticação que o projeto já utiliza).
     *  2. Enquanto aguarda: setLoading(true). No retorno (sucesso ou falha): setLoading(false).
     *  3. Em caso de falha: exibir a mensagem adequada ao tipo de erro
     *     (credenciais inválidas, usuário inexistente, sem conexão etc.).
     *  4. Em caso de sucesso: navegar para a tela principal do app
     *     (destino a ser definido pelo projeto original).
     *
     * Nenhum sucesso é simulado aqui: sem a integração, nada acontece.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun signIn(email: String, senha: String) {
        Log.w(TAG, "signIn: integração com Firebase Authentication pendente.")
    }

    /**
     * Bloqueia os controles durante uma chamada assíncrona, sem alterar o visual
     * (nenhum ProgressBar foi adicionado ao layout). Será usada na integração.
     */
    @Suppress("unused")
    private fun setLoading(isLoading: Boolean) {
        val enabled = !isLoading
        etEmail.isEnabled = enabled
        etSenha.isEnabled = enabled
        btnEntrar.isEnabled = enabled
        btnCriarConta.isEnabled = enabled
        tvEsqueciSenha.isEnabled = enabled
    }

    private companion object {
        const val TAG = "LoginActivity"
    }
}
