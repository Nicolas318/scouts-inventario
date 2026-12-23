package com.example.inventariotiendas

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** La misma dirección que se declara en Google Play. La página está en `docs/privacidad.html`. */
const val URL_PRIVACIDAD = "https://nicolas318.github.io/scouts-inventario/privacidad.html"

fun Activity.abrirPrivacidad() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_PRIVACIDAD)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, URL_PRIVACIDAD, Toast.LENGTH_LONG).show()
    }
}
