package com.example.inventariotiendas

import org.junit.Assert.assertEquals
import org.junit.Test

class FiltroTiendasTest {

    private val tiendas = listOf(
        Tienda(nombre_tienda = "Águila", tipo_tienda = "Canadiense", estado = "Usada"),
        Tienda(nombre_tienda = "Lince Azul", tipo_tienda = "Canadiense", estado = "Reparar"),
        Tienda(nombre_tienda = "Zorro", tipo_tienda = "Iglú", estado = "Reparar")
    )

    private fun nombres(texto: String, estado: String? = null) =
        FiltroTiendas.filtrar(tiendas, texto, estado).map { it.nombre_tienda }

    @Test
    fun sinFiltrosSalenTodasEnSuOrden() =
        assertEquals(listOf("Águila", "Lince Azul", "Zorro"), nombres("  "))

    @Test
    fun buscaEnNombreYTipoSinDistinguirMayusculas() {
        assertEquals(listOf("Águila"), nombres("ÁGUI"))
        assertEquals(listOf("Zorro"), nombres("iglú"))
    }

    @Test
    fun todasLasPalabrasDebenCoincidir() {
        assertEquals(listOf("Lince Azul"), nombres("azul canadiense"))
        assertEquals(emptyList<String>(), nombres("azul iglú"))
    }

    @Test
    fun combinaTextoYEstado() {
        assertEquals(listOf("Lince Azul"), nombres("canadiense", "Reparar"))
        assertEquals(2, FiltroTiendas.contar(tiendas, "Reparar"))
        assertEquals(0, FiltroTiendas.contar(tiendas, "Nueva"))
        assertEquals(3, FiltroTiendas.contar(tiendas, null))
    }

    @Test
    fun elInformeFiltraPorEstadoOAgrupaTodas() {
        val nueva = Tienda(nombre_tienda = "Zeta", estado = "Nueva")
        fun informe(estado: String?) =
            FiltroTiendas.paraInforme(tiendas + nueva, estado).map { it.nombre_tienda }
        assertEquals(listOf("Lince Azul", "Zorro"), informe("Reparar"))
        assertEquals(listOf("Zeta", "Águila", "Lince Azul", "Zorro"), informe(null))
    }
}
