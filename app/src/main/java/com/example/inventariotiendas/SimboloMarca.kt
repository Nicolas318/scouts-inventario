package com.example.inventariotiendas

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Símbolo de cada tipo de marca, igual en la pantalla y en el informe */
object SimboloMarca {

    val COLORES = mapOf(
        Pieza.TIENDA.marca to R.color.marca_tienda,
        Pieza.CHUPETES.marca to R.color.marca_chupete,
        Pieza.VIENTOS.marca to R.color.marca_viento
    )

    fun pincel(color: Int, grosor: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = grosor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun dibujar(canvas: Canvas, tipo: String, x: Float, y: Float, r: Float, pincel: Paint) {
        when (tipo) {
            Pieza.TIENDA.marca -> {
                canvas.drawLine(x - r, y - r, x + r, y + r, pincel)
                canvas.drawLine(x - r, y + r, x + r, y - r, pincel)
            }
            Pieza.CHUPETES.marca -> canvas.drawCircle(x, y, r, pincel)
            else -> canvas.drawPath(Path().apply {
                moveTo(x, y - r)
                lineTo(x + r, y + r * 0.8f)
                lineTo(x - r, y + r * 0.8f)
                close()
            }, pincel)
        }
    }
}
