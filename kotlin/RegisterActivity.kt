package com.example.gametracker

import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged

class RegisterActivity : AppCompatActivity() {

    private lateinit var etNome: EditText
    private lateinit var etNickname: EditText
    private lateinit var etEmail: EditText
    private lateinit var etSenha: EditText
    private lateinit var etConfirmarSenha: EditText
    private lateinit var btnCriarConta: Button
    private lateinit var btnVoltar: ImageView
    private lateinit var tvJaTemConta: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        bindViews()
        setupErrorClearing()
        setupListeners()
    }

    // ---------------------------------------------------------------------
    // Views e eventos
    // ---------------------------------------------------------------------

    private fun bindViews() {
        etNome = findViewById(R.id.etNome)
        etNickname = findViewById(R.id.etNickname)
        etEmail = findViewById(R.id.etEmail)
        etSenha = findViewById(R.id.etSenha)
        etConfirmarSenha = findViewById(R.id.etConfirmarSenha)
        btnCriarConta = findViewById(R.id.btnCriarConta)
        btnVoltar = findViewById(R.id.btnVoltar)
        tvJaTemConta = findViewById(R.id.tvJaTemConta)
    }

    /** Remove a mensagem de erro assim que o usuário volta a digitar no campo. */
    private fun setupErrorClearing() {
        listOf(etNome, etNickname, etEmail, etSenha, etConfirmarSenha).forEach { field ->
            field.doAfterTextChanged { field.error = null }
        }
    }

    private fun setupListeners() {
        btnCriarConta.setOnClickListener { onCriarContaClicked() }
        btnVoltar.setOnClickListener { onVoltarClicked() }
        tvJaTemConta.setOnClickListener { onJaTemContaClicked() }

        // Botão "concluído" do teclado dispara o mesmo fluxo do botão Criar conta
        etConfirmarSenha.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onCriarContaClicked()
                true
            } else {
                false
            }
        }
    }

    private fun onCriarContaClicked() {
        val nome = etNome.text.toString().trim()
        val nickname = etNickname.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val senha = etSenha.text.toString()
        val confirmarSenha = etConfirmarSenha.text.toString()

        if (!validateRegisterForm(nome, nickname, email, senha, confirmarSenha)) return

        createAccount(nome, nickname, email, senha)
    }

    private fun onVoltarClicked() {
        // TODO [NAVEGAÇÃO]: se o projeto usa Navigation Component ou outro mecanismo,
        //  substituir por popBackStack()/navigateUp() equivalente.
        finish()
    }

    private fun onJaTemContaClicked() {
        // Esta tela é aberta a partir do Login, então voltar leva ao Login.
        // TODO [NAVEGAÇÃO]: ajustar se o fluxo do projeto for diferente.
        finish()
    }

    // ---------------------------------------------------------------------
    // Validação
    // ---------------------------------------------------------------------

    /** Valida os campos na ordem em que aparecem na tela e exibe o primeiro erro. */
    private fun validateRegisterForm(
        nome: String,
        nickname: String,
        email: String,
        senha: String,
        confirmarSenha: String
    ): Boolean {
        listOf(etNome, etNickname, etEmail, etSenha, etConfirmarSenha).forEach { it.error = null }

        return when {
            nome.isEmpty() -> {
                showError(etNome, FormValidation.ERROR_REQUIRED_NAME)
                false
            }
            // Regras de formato/tamanho do nickname e unicidade dependem do projeto
            // (ver TODO em createAccount). Aqui só se exige o preenchimento.
            nickname.isEmpty() -> {
                showError(etNickname, FormValidation.ERROR_REQUIRED_NICKNAME)
                false
            }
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
            senha.length < FormValidation.MIN_PASSWORD_LENGTH -> {
                showError(etSenha, FormValidation.ERROR_SHORT_PASSWORD)
                false
            }
            confirmarSenha.isEmpty() -> {
                showError(etConfirmarSenha, FormValidation.ERROR_REQUIRED_CONFIRM_PASSWORD)
                false
            }
            senha != confirmarSenha -> {
                showError(etConfirmarSenha, FormValidation.ERROR_PASSWORD_MISMATCH)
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
    // PONTO DE INTEGRAÇÃO COM FIREBASE AUTHENTICATION / CLOUD FIRESTORE
    // ---------------------------------------------------------------------

    /**
     * Chamada somente depois que o formulário foi validado.
     *
     * TODO [FIREBASE-AUTH / CADASTRO]:
     *  1. Criar o usuário com FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, senha)
     *     (ou o componente de autenticação que o projeto já utiliza).
     *  2. Enquanto aguarda: setLoading(true). No retorno: setLoading(false).
     *  3. Em caso de falha: tratar os erros previstos (e-mail já em uso, senha fraca,
     *     sem conexão etc.) e exibir a mensagem no campo/aviso adequado.
     *
     * TODO [FIRESTORE / PERFIL DO USUÁRIO]:
     *  Os dados "nome" e "nickname" precisam ser salvos em algum lugar. A coleção, os
     *  campos e as regras do Firestore NÃO foram definidos aqui, porque dependem do
     *  projeto original. Também depende dele:
     *   - se o nickname deve ser único (exige consulta ao Firestore antes de criar);
     *   - o que fazer se a conta for criada no Auth mas a gravação do perfil falhar.
     *
     * TODO [NAVEGAÇÃO]: definir o destino após cadastro concluído (ex.: tela principal).
     *
     * Nenhum sucesso é simulado aqui: sem a integração, nada acontece.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun createAccount(nome: String, nickname: String, email: String, senha: String) {
        Log.w(TAG, "createAccount: integração com Firebase Auth/Firestore pendente.")
    }

    /**
     * Bloqueia os controles durante uma chamada assíncrona, sem alterar o visual
     * (nenhum ProgressBar foi adicionado ao layout). Será usada na integração.
     */
    @Suppress("unused")
    private fun setLoading(isLoading: Boolean) {
        val enabled = !isLoading
        etNome.isEnabled = enabled
        etNickname.isEnabled = enabled
        etEmail.isEnabled = enabled
        etSenha.isEnabled = enabled
        etConfirmarSenha.isEnabled = enabled
        btnCriarConta.isEnabled = enabled
        btnVoltar.isEnabled = enabled
        tvJaTemConta.isEnabled = enabled
    }

    private companion object {
        const val TAG = "RegisterActivity"
    }
}
