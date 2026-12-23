package com.example.inventariotiendas.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import com.example.inventariotiendas.Formulario
import com.example.inventariotiendas.Marca
import com.example.inventariotiendas.Pieza
import com.example.inventariotiendas.R
import kotlin.math.abs

/**
 * Dibujo de la tienda sobre el que se señalan los daños. Las marcas se guardan relativas al
 * dibujo, así que caen en el mismo sitio en cualquier pantalla.
 */
class AnnotationView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    /** Todas las marcas, incluidas las de piezas que ahora no están elegidas */
    var marcas: List<Marca> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    /** Tipos de marca que se ven */
    var tiposVisibles: Set<String> = emptySet()
        set(value) {
            field = value
            invalidate()
        }

    /** Tipo de las marcas nuevas; null si no hay ninguna pieza elegida */
    var tipoActual: String? = null

    var alCambiar: () -> Unit = {}
    var alTocarSinPieza: () -> Unit = {}

    private val dp = resources.displayMetrics.density
    private val dibujo = AppCompatResources.getDrawable(ctx, R.drawable.tienda_base)!!
    private val zona = RectF()
    private val triangulo = Path()
    private val pinceles = mapOf(
        Pieza.TIENDA.marca to R.color.marca_tienda,
        Pieza.CHUPETES.marca to R.color.marca_chupete,
        Pieza.VIENTOS.marca to R.color.marca_viento
    ).mapValues { (_, color) ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ContextCompat.getColor(ctx, color)
            strokeWidth = 4 * dp
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }

    private val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val margen = 12 * dp
        val escala = minOf(
            (w - 2 * margen) / Formulario.ANCHO_DIBUJO,
            (h - 2 * margen) / Formulario.ALTO_DIBUJO
        )
        val ancho = Formulario.ANCHO_DIBUJO * escala
        val alto = Formulario.ALTO_DIBUJO * escala
        zona.set((w - ancho) / 2, (h - alto) / 2, (w + ancho) / 2, (h + alto) / 2)
        dibujo.setBounds(zona.left.toInt(), zona.top.toInt(), zona.right.toInt(), zona.bottom.toInt())
    }

    // La marca se añade al levantar el dedo sin arrastrar; así desplazar la pantalla no marca nada
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP -> {
                val esToque = abs(event.x - downX) <= touchSlop && abs(event.y - downY) <= touchSlop
                if (esToque && zona.width() > 0) {
                    marcar(event.x, event.y)
                    performClick()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun marcar(x: Float, y: Float) {
        val tipo = tipoActual
        if (tipo == null) {
            alTocarSinPieza()
            return
        }
        marcas = marcas + Marca((x - zona.left) / zona.width(), (y - zona.top) / zona.height(), tipo)
        alCambiar()
    }

    fun deshacer() {
        val ultima = marcas.indexOfLast { it.tipo in tiposVisibles }
        if (ultima < 0) return
        marcas = marcas.filterIndexed { i, _ -> i != ultima }
        alCambiar()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        dibujo.draw(canvas)
        val r = 9 * dp
        val borde = r + 3 * dp
        for (m in marcas) {
            if (m.tipo !in tiposVisibles) continue
            val pincel = pinceles[m.tipo] ?: continue
            // Una marca fuera del dibujo se enseña en el borde en vez de perderse de vista
            val x = (zona.left + m.x * zona.width()).coerceIn(borde, maxOf(borde, width - borde))
            val y = (zona.top + m.y * zona.height()).coerceIn(borde, maxOf(borde, height - borde))
            when (m.tipo) {
                Pieza.TIENDA.marca -> {
                    canvas.drawLine(x - r, y - r, x + r, y + r, pincel)
                    canvas.drawLine(x - r, y + r, x + r, y - r, pincel)
                }
                Pieza.CHUPETES.marca -> canvas.drawCircle(x, y, r, pincel)
                else -> {
                    triangulo.rewind()
                    triangulo.moveTo(x, y - r)
                    triangulo.lineTo(x + r, y + r * 0.8f)
                    triangulo.lineTo(x - r, y + r * 0.8f)
                    triangulo.close()
                    canvas.drawPath(triangulo, pincel)
                }
            }
        }
    }
}
