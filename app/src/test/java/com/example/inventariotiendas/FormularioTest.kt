package com.example.inventariotiendas

import com.example.inventariotiendas.Formulario.Parte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormularioTest {

    private val base = Formulario(
        nombre = "Lince", tipo = "Canadiense", piquetas = 12, gomas = 6, fecha = 1_000L,
        estado = REPARAR, reparaciones = setOf("Tienda"), marcas = listOf(Marca(0.5f, 0.5f, "Tienda"))
    )

    @Test
    fun soloSeGuardaLoCambiado() {
        val mio = base.copy(piquetas = 11)
        assertEquals(mapOf<String, Any>("num_piquetas" to 11), mio.paraFirestore(mio.cambiosDesde(base)))
        assertTrue(base.cambiosDesde(base.copy()).isEmpty())
    }

    @Test
    fun cambiosEnPartesDistintasNoSonConflicto() =
        assertTrue(base.copy(piquetas = 11).conflictosCon(base, base.copy(gomas = 5)).isEmpty())

    @Test
    fun laMismaParteConValoresDistintosEsConflicto() {
        val mio = base.copy(piquetas = 11, nombre = "Lince 2")
        assertEquals(setOf(Parte.PIQUETAS), mio.conflictosCon(base, base.copy(piquetas = 10)))
        // Si ambos han llegado al mismo valor no hay nada que preguntar
        assertTrue(mio.conflictosCon(base, base.copy(piquetas = 11)).isEmpty())
    }

    @Test
    fun alDejarDeRepararSeBorranReparacionesYMarcas() {
        val limpio = base.copy(estado = "Usada").limpio()
        assertTrue(limpio.reparaciones.isEmpty() && limpio.marcas.isEmpty())
    }

    @Test
    fun lasMarcasNuevasSeLeenTalCual() {
        val datos = base.paraFirestore(setOf(Parte.ESTADO))
        @Suppress("UNCHECKED_CAST")
        val tienda = Tienda(
            estado = REPARAR, reparaciones = listOf("Tienda"),
            marks = datos["marks"] as List<Map<String, Any>>, marks_version = datos["marks_version"] as Int
        )
        assertEquals(base.marcas, Formulario.desde(tienda, 411).marcas)
    }

    @Test
    fun lasMarcasAntiguasCaenEnElMismoPuntoDelDibujo() {
        // El centro de la vista era el centro del dibujo en cualquier pantalla
        for (ancho in listOf(320, 360, 411, 600)) {
            val m = Formulario.marcaAntigua(Marca(0.5f, 0.5f, "Tienda"), ancho)
            assertEquals(0.5f, m.x, 0.001f)
            assertEquals(0.5f, m.y, 0.001f)
        }
        // 411dp: vista de 379dp y dibujo de 264,4dp centrado, con su borde izquierdo en 57,3dp
        val borde = Formulario.marcaAntigua(Marca(57.28f / 379f, 0f, "Tienda"), 411)
        assertEquals(0f, borde.x, 0.001f)
        assertEquals(0f, borde.y, 0.001f)
    }

    @Test
    fun lasMarcasAntiguasMalEtiquetadasNoSePierden() {
        val marks = listOf(mapOf<String, Any>("x" to 0.5, "y" to 0.5, "tipo" to "Tienda"))
        val una = Formulario.desde(Tienda(estado = REPARAR, reparaciones = listOf("Vientos"), marks = marks), 411)
        assertEquals("Viento", una.marcas.single().tipo)
        val dos = Formulario.desde(
            Tienda(estado = REPARAR, reparaciones = listOf("Vientos", "Chupetes"), marks = marks), 411
        )
        assertEquals("Tienda", dos.marcas.single().tipo)
        assertTrue("Tienda" in dos.reparaciones)
    }

    @Test
    fun erroresDeAccesoEnEspanol() {
        assertEquals("Correo o contraseña incorrectos", ErroresAcceso.porCodigo("ERROR_INVALID_CREDENTIAL"))
        assertNull(ErroresAcceso.porCodigo("OTRO"))
        assertEquals("No se pudo", ErroresAcceso.mensaje(RuntimeException("in English"), "No se pudo"))
    }
}
