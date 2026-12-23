package com.example.inventariotiendas

import android.content.Context
import com.google.firebase.auth.FirebaseUser

/**
 * Grupo scout del usuario. Viene en el token de Firebase, que no se puede renovar
 * sin conexión, así que se recuerda el último valor conocido de cada usuario.
 */
object GrupoUsuario {

    private const val PREFS = "grupo_usuario"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun guardado(context: Context, user: FirebaseUser): String? =
        prefs(context).getString(user.uid, null)

    /** Pide el grupo al servidor. [onResult] recibe null si la cuenta no tiene grupo. */
    fun actualizar(
        context: Context,
        user: FirebaseUser,
        onResult: (String?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        user.getIdToken(true)
            .addOnSuccessListener { result ->
                val grupo = (result.claims["group"] as? String)?.takeIf { it.isNotBlank() }
                prefs(context).edit().putString(user.uid, grupo).apply()
                onResult(grupo)
            }
            .addOnFailureListener(onError)
    }
}
