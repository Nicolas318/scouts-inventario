package com.example.inventariotiendas

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Desde Android 15 la app se dibuja detrás de las barras del sistema y del teclado:
 * deja ese espacio libre. En versiones anteriores no hay nada que descontar.
 */
fun View.respetarBarras(arriba: Boolean = true) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val b = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.ime()
        )
        v.updatePadding(left = b.left, top = if (arriba) b.top else 0, right = b.right, bottom = b.bottom)
        WindowInsetsCompat.CONSUMED
    }
}
