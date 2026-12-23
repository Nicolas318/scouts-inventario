package com.example.inventariotiendas

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date

@RunWith(AndroidJUnit4::class)
class InformePdfTest {

    @Test
    fun unaPaginaA4PorTienda() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val marcas = listOf("Tienda" to 0.35, "Viento" to 0.85, "Viento" to 0.15)
            .map { (tipo, x) -> mapOf<String, Any>("x" to x, "y" to 0.5, "tipo" to tipo) }
        val tiendas = listOf(
            Tienda(
                nombre_tienda = "Lince", tipo_tienda = "Canadiense", estado = "Reparar", num_piquetas = 11,
                num_gomas = 6, fecha_revision = Timestamp(Date()), reparaciones = listOf("Tienda", "Vientos"),
                marks = marcas, marks_version = 2
            ),
            Tienda(
                nombre_tienda = "Castor con un nombre larguísimo que no cabe en una sola línea de la página",
                tipo_tienda = "Iglú", estado = "Reparar", reparaciones = listOf("Tienda", "Chupetes", "Vientos"),
                marks = marcas, marks_version = 2
            ),
            Tienda(nombre_tienda = "Halcón", tipo_tienda = "Canadiense", estado = "Nueva")
        )

        val archivo = InformePdf(ctx).crear(tiendas, "prueba")

        PdfRenderer(ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            assertEquals(3, pdf.pageCount)
            for (i in 0 until pdf.pageCount) pdf.openPage(i).use { pagina ->
                assertEquals(595 to 842, pagina.width to pagina.height)
            }
        }
    }
}
