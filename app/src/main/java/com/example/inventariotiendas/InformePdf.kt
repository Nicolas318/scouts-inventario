package com.example.inventariotiendas

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Informe en A4 con una página por tienda. Tarda: hay que llamarlo fuera del hilo principal. */
class InformePdf(contexto: Context) {

    // Siempre con los colores claros: el papel es blanco aunque el móvil esté en modo oscuro
    private val ctx: Context = contexto.createConfigurationContext(
        Configuration(contexto.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
        }
    )
    private val anchoPantallaDp = contexto.resources.configuration.smallestScreenWidthDp

    private val normal = fuente(R.font.barlow_regular)
    private val negrita = fuente(R.font.barlow_semibold)
    private val titular = fuente(R.font.barlow_semi_condensed_bold)
    private val formatoFecha = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val dibujos = mutableMapOf<Int, Bitmap>()

    private fun fuente(id: Int): Typeface = ResourcesCompat.getFont(ctx, id) ?: Typeface.DEFAULT
    private fun color(id: Int) = ContextCompat.getColor(ctx, id)

    private fun texto(fuente: Typeface, puntos: Float, color: Int = R.color.tinta) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fuente
            textSize = puntos
            this.color = color(color)
        }

    /** Escribe el informe en la caché de la app, en lugar del anterior */
    fun crear(tiendas: List<Tienda>, nombre: String): File {
        val carpeta = File(ctx.cacheDir, "informes")
        carpeta.deleteRecursively()
        carpeta.mkdirs()
        return File(carpeta, "$nombre.pdf").also { f -> f.outputStream().use { escribir(tiendas, it) } }
    }

    private fun escribir(tiendas: List<Tienda>, salida: OutputStream) {
        val pdf = PdfDocument()
        try {
            tiendas.forEachIndexed { i, tienda ->
                val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, i + 1).create())
                dibujarPagina(pagina.canvas, tienda, i + 1, tiendas.size)
                pdf.finishPage(pagina)
            }
            pdf.writeTo(salida)
        } finally {
            pdf.close()
        }
    }

    private fun dibujarPagina(c: Canvas, tienda: Tienda, numero: Int, total: Int) {
        val f = Formulario.desde(tienda, anchoPantallaDp)
        val derecha = ANCHO - MARGEN
        val pie = texto(normal, 10f, R.color.tinta_suave)
        c.drawText("Inventario de tiendas", MARGEN, 48f, pie)
        "Informe del ${formatoFecha.format(Date())}".let { c.drawText(it, derecha - pie.measureText(it), 48f, pie) }

        // Estado, a la derecha del nombre
        val (fondo, tinta) = when (f.estado) {
            "Usada" -> R.color.usada_fondo to R.color.usada_texto
            REPARAR -> R.color.reparar_fondo to R.color.reparar_texto
            else -> R.color.nueva_fondo to R.color.nueva_texto
        }
        val etiqueta = texto(negrita, 15f, tinta)
        val anchoEstado = etiqueta.measureText(f.estado) + 24
        c.drawRoundRect(
            RectF(derecha - anchoEstado, 70f, derecha, 98f), 6f, 6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(fondo) }
        )
        c.drawText(f.estado, derecha - anchoEstado + 12, 89f, etiqueta)

        // Un nombre largo se encoge y, si aun así no cabe, se recorta
        val nombre = texto(titular, 34f)
        val hueco = derecha - MARGEN - anchoEstado - 16
        while (nombre.measureText(f.nombre) > hueco && nombre.textSize > 18f) nombre.textSize -= 1f
        c.drawText(TextUtils.ellipsize(f.nombre, nombre, hueco, TextUtils.TruncateAt.END).toString(), MARGEN, 96f, nombre)

        val linea = Paint().apply { color = color(R.color.borde); strokeWidth = 1f }
        c.drawLine(MARGEN, 114f, derecha, 114f, linea)

        val datos = listOf(
            "Tipo" to f.tipo,
            "Piquetas" to f.piquetas.toString(),
            "Gomas" to f.gomas.toString(),
            "Última revisión" to (f.fecha?.let { formatoFecha.format(Date(it)) } ?: "Sin fecha")
        )
        val ancho = (derecha - MARGEN) / datos.size
        datos.forEachIndexed { i, (titulo, valor) ->
            c.drawText(titulo, MARGEN + i * ancho, 136f, texto(normal, 11f, R.color.tinta_suave))
            c.drawText(valor, MARGEN + i * ancho, 155f, texto(negrita, 16f))
        }
        c.drawLine(MARGEN, 170f, derecha, 170f, linea)

        dibujarReparaciones(c, f)
        dibujarTienda(c, f)

        "Página $numero de $total".let { c.drawText(it, derecha - pie.measureText(it), ALTO - 34f, pie) }
    }

    private fun dibujarReparaciones(c: Canvas, f: Formulario) {
        val piezas = Pieza.values().filter { it.reparacion in f.reparaciones }
        if (piezas.isEmpty()) {
            val aviso = if (f.estado == REPARAR) "Por reparar, sin piezas indicadas" else "Sin reparaciones pendientes"
            c.drawText(aviso, MARGEN, 200f, texto(negrita, 14f))
            return
        }
        c.drawText("Qué hay que reparar", MARGEN, 196f, texto(negrita, 14f))
        val ancho = (ANCHO - 2 * MARGEN) / Pieza.values().size
        piezas.forEachIndexed { i, pieza ->
            val x = MARGEN + i * ancho
            val marcas = f.marcas.count { it.tipo == pieza.marca }
            val detalle = when (marcas) {
                0 -> "sin marcar"
                1 -> "1 marca"
                else -> "$marcas marcas"
            }
            SimboloMarca.dibujar(c, pieza.marca, x + 8, 214f, 6f, pincel(pieza.marca, 2.5f))
            c.drawText("${pieza.reparacion}: $detalle", x + 22, 219f, texto(normal, 14f))
        }
    }

    private fun pincel(tipo: String, grosor: Float) =
        SimboloMarca.pincel(color(SimboloMarca.COLORES[tipo] ?: R.color.tinta), grosor)

    private fun dibujarTienda(c: Canvas, f: Formulario) {
        val alto = 530f
        val ancho = alto * Formulario.ANCHO_DIBUJO / Formulario.ALTO_DIBUJO
        val izquierda = (ANCHO - ancho) / 2
        val zona = RectF(izquierda, 244f, izquierda + ancho, 244f + alto)
        val dibujo = if (f.tipo == "Iglú") R.drawable.tienda_iglu else R.drawable.tienda_base
        c.drawBitmap(imagen(dibujo, ancho, alto), null, zona, Paint(Paint.FILTER_BITMAP_FLAG))

        for (m in f.marcas) {
            val x = (zona.left + m.x * ancho).coerceIn(MARGEN, ANCHO - MARGEN)
            val y = (zona.top + m.y * alto).coerceIn(zona.top, zona.bottom)
            SimboloMarca.dibujar(c, m.tipo, x, y, 11f, pincel(m.tipo, 4.5f))
        }
    }

    /** Un vector dibujado directamente en el PDF sale a 72 ppp; así se imprime nítido */
    private fun imagen(id: Int, ancho: Float, alto: Float): Bitmap = dibujos.getOrPut(id) {
        val escala = 3
        val bitmap = Bitmap.createBitmap((ancho * escala).toInt(), (alto * escala).toInt(), Bitmap.Config.ARGB_8888)
        AppCompatResources.getDrawable(ctx, id)!!.apply {
            setBounds(0, 0, bitmap.width, bitmap.height)
            draw(Canvas(bitmap))
        }
        bitmap
    }

    private companion object {
        // A4 en puntos
        const val ANCHO = 595
        const val ALTO = 842
        const val MARGEN = 42f
    }
}
