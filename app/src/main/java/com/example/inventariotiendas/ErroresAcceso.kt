package com.example.inventariotiendas

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException

/** Mensajes en español para los errores de Firebase Authentication */
object ErroresAcceso {

    fun mensaje(e: Exception, porDefecto: String): String = when (e) {
        is FirebaseNetworkException -> "Sin conexión. Conéctate a internet e inténtalo de nuevo"
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos"
        is FirebaseAuthException -> porCodigo(e.errorCode) ?: porDefecto
        else -> porDefecto
    }

    fun porCodigo(codigo: String): String? = when (codigo) {
        "ERROR_INVALID_EMAIL" -> "El correo no es válido"
        "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL" ->
            "Correo o contraseña incorrectos"
        "ERROR_USER_DISABLED" -> "Esta cuenta está desactivada"
        else -> null
    }
}
