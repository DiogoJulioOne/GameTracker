package com.example.gametracker

import android.util.Patterns

/**
 * Regras de validação de formulário usadas pelas telas de Login e Cadastro.
 *
 * Este arquivo é novo e independente: usa apenas a API do Android e NÃO depende de
 * nenhuma classe do projeto original. Pode ser removido ou movido sem afetar mais nada.
 *
 * As regras abaixo são apenas as básicas de formulário. Regras de negócio
 * (ex.: tamanho mínimo/máximo do nickname, caracteres permitidos) NÃO foram
 * inventadas: precisam ser definidas pelo projeto.
 */
object FormValidation {

    /** Mínimo exigido pelo Firebase Authentication para senhas de e-mail/senha. */
    const val MIN_PASSWORD_LENGTH = 6

    const val ERROR_REQUIRED_NAME = "Informe seu nome completo"
    const val ERROR_REQUIRED_NICKNAME = "Informe seu nickname"
    const val ERROR_REQUIRED_EMAIL = "Informe seu e-mail"
    const val ERROR_INVALID_EMAIL = "E-mail inválido"
    const val ERROR_REQUIRED_PASSWORD = "Informe sua senha"
    const val ERROR_SHORT_PASSWORD = "A senha deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres"
    const val ERROR_REQUIRED_CONFIRM_PASSWORD = "Confirme sua senha"
    const val ERROR_PASSWORD_MISMATCH = "As senhas não coincidem"

    fun isEmailValid(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()
}
