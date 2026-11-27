package com.example.gametracker.telas

import android.util.Patterns

/** Validações de interface. A unicidade do nickname continua no Firestore. */
internal object FormValidation {
    const val MIN_PASSWORD_LENGTH = 6
    const val REQUIRED_EMAIL = "Informe seu e-mail."
    const val INVALID_EMAIL = "Digite um e-mail válido."
    const val REQUIRED_PASSWORD = "Informe sua senha."

    fun emailValido(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()

    // As mesmas restrições aplicadas no FirebaseUsuarioRepository.
    fun nicknameValido(nickname: String): Boolean {
        val valor = nickname.trim()
        return valor.length in 3..30 && '/' !in valor && valor != "." && valor != ".."
    }
}
