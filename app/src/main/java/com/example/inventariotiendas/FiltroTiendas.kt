package com.example.inventariotiendas

import java.util.Locale

/** Búsqueda por texto y estado de la lista */
object FiltroTiendas {

    /** Cada palabra de [texto] debe aparecer en el nombre, el tipo o el estado. [estado] null: todos. */
    fun filtrar(tiendas: List<Tienda>, texto: String, estado: String?): List<Tienda> {
        val palabras = texto.lowercase(Locale.getDefault()).split("\\s+".toRegex()).filter { it.isNotEmpty() }
        return tiendas.filter { t ->
            (estado == null || t.estado.equals(estado, ignoreCase = true)) && palabras.all { palabra ->
                listOf(t.nombre_tienda, t.tipo_tienda, t.estado)
                    .any { it.lowercase(Locale.getDefault()).contains(palabra) }
            }
        }
    }

    /** Tiendas del informe: las de [estado], o todas agrupadas por estado si es null */
    fun paraInforme(tiendas: List<Tienda>, estado: String?): List<Tienda> =
        filtrar(tiendas, "", estado).sortedBy { t ->
            Formulario.ESTADOS.indexOf(t.estado).let { if (it < 0) Formulario.ESTADOS.size else it }
        }

    fun contar(tiendas: List<Tienda>, estado: String?): Int = filtrar(tiendas, "", estado).size
}
