package com.example.inventariotiendas

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import com.example.inventariotiendas.databinding.ActivityLoginBinding
import com.example.inventariotiendas.databinding.DialogoCorreoBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Firebase recuerda la sesión: si ya hay usuario, vamos directos a la lista
        auth = Firebase.auth
        if (auth.currentUser != null) {
            startActivity(Intent(this, ListaTiendasActivity::class.java))
            finish()
            return
        }

        // Usamos View Binding
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.respetarBarras(arriba = false)

        // Botón de login
        binding.btnLogin.setOnClickListener {
            login()
        }

        binding.edtPassword.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE && binding.btnLogin.isEnabled) login()
            false
        }

        // Botón "¿Has olvidado tu contraseña?"
        binding.tvForgotPassword.setOnClickListener {
            showResetPasswordDialog()
        }

        binding.btnPrivacidad.setOnClickListener { abrirPrivacidad() }
    }

    private fun login() {
        val email = binding.edtEmail.text.toString().trim()
        val pass  = binding.edtPassword.text.toString()

        // Validaciones básicas
        if (email.isEmpty() || pass.isEmpty()) {
            showError("Escribe tu correo y tu contraseña")
            return
        }

        // Ocultamos el texto de error
        binding.tvError.visibility = View.GONE
        mostrarEntrando(true)

        auth.signInWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                // Navegamos a la lista y cerramos esta actividad
                startActivity(Intent(this, ListaTiendasActivity::class.java))
                finish()
            }
            .addOnFailureListener { e ->
                mostrarEntrando(false)
                showError(ErroresAcceso.mensaje(e, "No se pudo iniciar sesión"))
            }
    }

    private fun mostrarEntrando(entrando: Boolean) {
        binding.btnLogin.isEnabled = !entrando
        binding.btnLogin.text = if (entrando) "Entrando…" else "Entrar"
    }

    private fun showError(message: String) {
        binding.tvError.visibility = View.VISIBLE
        binding.tvError.text = message
    }

    // Función para mostrar el diálogo de recuperación de contraseña
    private fun showResetPasswordDialog() {
        val dialogBinding = DialogoCorreoBinding.inflate(layoutInflater)
        val emailInput = dialogBinding.edtCorreo
        emailInput.setText(binding.edtEmail.text)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Restablecer contraseña")
            .setMessage("Te enviaremos un correo para elegir una nueva.")
            .setView(dialogBinding.root)
            .setPositiveButton("Enviar") { _, _ ->
                val email = emailInput.text.toString().trim()
                if (email.isNotEmpty()) {
                    sendPasswordResetEmail(email)
                } else {
                    showError("Escribe tu correo para restablecer la contraseña")
                }
            }
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.show()
    }

    // Función para enviar email de recuperación
    private fun sendPasswordResetEmail(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                Snackbar.make(binding.root, "Correo de recuperación enviado", Snackbar.LENGTH_LONG).show()
            }
            .addOnFailureListener { e ->
                showError(ErroresAcceso.mensaje(e, "No se pudo enviar el correo"))
            }
    }
}
