package com.example.inventariotiendas

import com.google.firebase.Timestamp
import java.io.Serializable
import java.util.Date

const val REPARAR = "Reparar"

/** Piezas que se pueden reparar: cómo se guardan en "reparaciones" y en el tipo de sus marcas */
enum class Pieza(val reparacion: String, val marca: String) {
    TIENDA("Tienda", "Tienda"),
    CHUPETES("Chupetes", "Chupete"),
    VIENTOS("Vientos", "Viento")
}

/** Daño señalado en el dibujo. [x] e [y] van de 0 a 1 dentro del dibujo, no de la pantalla. */
data class Marca(val x: Float, val y: Float, val tipo: String) : Serializable

/** Lo que se edita de una tienda. Se compara para guardar solo lo que ha cambiado. */
data class Formulario(
    val nombre: String,
    val tipo: String,
    val piquetas: Int,
    val gomas: Int,
    val fecha: Long?,
    val estado: String,
    val reparaciones: Set<String>,
    val marcas: List<Marca>
) : Serializable {

    /** Partes que se guardan juntas; [descripcion] es para los avisos */
    enum class Parte(val descripcion: String) {
        NOMBRE("nombre"),
        TIPO("tipo"),
        PIQUETAS("piquetas"),
        GOMAS("gomas"),
        FECHA("fecha de revisión"),
        ESTADO("estado y reparaciones")
    }

    private fun valor(parte: Parte): Any? = when (parte) {
        Parte.NOMBRE -> nombre
        Parte.TIPO -> tipo
        Parte.PIQUETAS -> piquetas
        Parte.GOMAS -> gomas
        Parte.FECHA -> fecha
        Parte.ESTADO -> Triple(estado, reparaciones, marcas)
    }

    fun cambiosDesde(base: Formulario): Set<Parte> =
        Parte.values().filter { valor(it) != base.valor(it) }.toSet()

    /** Partes que se han cambiado aquí y también en el servidor, con resultados distintos */
    fun conflictosCon(base: Formulario, servidor: Formulario): Set<Parte> =
        cambiosDesde(base) intersect servidor.cambiosDesde(base) intersect cambiosDesde(servidor)

    /** Quita las reparaciones y marcas que ya no corresponden al estado elegido */
    fun limpio(): Formulario {
        if (estado != REPARAR) return copy(reparaciones = emptySet(), marcas = emptyList())
        val tipos = Pieza.values().filter { it.reparacion in reparaciones }.map { it.marca }
        return copy(marcas = marcas.filter { it.tipo in tipos })
    }

    fun paraFirestore(partes: Set<Parte>): Map<String, Any> {
        val datos = mutableMapOf<String, Any>()
        for (parte in partes) when (parte) {
            Parte.NOMBRE -> datos["nombre_tienda"] = nombre
            Parte.TIPO -> datos["tipo_tienda"] = tipo
            Parte.PIQUETAS -> datos["num_piquetas"] = piquetas
            Parte.GOMAS -> datos["num_gomas"] = gomas
            Parte.FECHA -> fecha?.let { datos["fecha_revision"] = Timestamp(Date(it)) }
            Parte.ESTADO -> {
                datos["estado"] = estado
                datos["reparaciones"] = Pieza.values().map { it.reparacion }.filter { it in reparaciones }
                datos["marks"] = marcas.map {
                    mapOf("x" to it.x.toDouble(), "y" to it.y.toDouble(), "tipo" to it.tipo)
                }
                datos["marks_version"] = 2
            }
        }
        return datos
    }

    companion object {
        val TIPOS = listOf("Canadiense", "Iglú")
        val ESTADOS = listOf("Nueva", "Usada", REPARAR)

        const val ANCHO_DIBUJO = 238f
        const val ALTO_DIBUJO = 270f

        /** [anchoPantallaDp] solo hace falta para situar las marcas guardadas por versiones antiguas */
        fun desde(tienda: Tienda, anchoPantallaDp: Int): Formulario {
            var reparaciones = tienda.reparaciones.orEmpty().toSet()
            var marcas = tienda.marks.orEmpty().mapNotNull { m ->
                val x = (m["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                val y = (m["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                Marca(x, y, m["tipo"] as? String ?: Pieza.TIENDA.marca)
            }
            if (tienda.marks_version < 2) {
                marcas = marcas.map { marcaAntigua(it, anchoPantallaDp) }
                // La versión antigua guardaba como "Tienda" todas las marcas de una tienda nueva.
                // Con una sola reparación se sabe cuál era; si no, se muestra la que falta.
                val unica = Pieza.values().singleOrNull { it.reparacion in reparaciones }
                if (unica != null) {
                    marcas = marcas.map { it.copy(tipo = unica.marca) }
                } else {
                    reparaciones = reparaciones + Pieza.values()
                        .filter { p -> marcas.any { it.tipo == p.marca } }
                        .map { it.reparacion }
                }
            }
            return Formulario(
                nombre = tienda.nombre_tienda,
                tipo = tienda.tipo_tienda.takeIf { it in TIPOS } ?: TIPOS[0],
                piquetas = tienda.num_piquetas,
                gomas = tienda.num_gomas,
                fecha = tienda.fecha_revision?.toDate()?.time,
                estado = tienda.estado.takeIf { it in ESTADOS } ?: ESTADOS[0],
                reparaciones = reparaciones,
                marcas = marcas
            ).limpio()
        }

        /**
         * Las marcas antiguas eran relativas a una vista de 300dp de alto y del ancho de la
         * pantalla menos 32dp de márgenes, con el dibujo centrado dentro.
         */
        fun marcaAntigua(m: Marca, anchoPantallaDp: Int): Marca {
            val ancho = anchoPantallaDp - 32f
            val alto = 300f
            val escala = minOf(ancho / ANCHO_DIBUJO, alto / ALTO_DIBUJO)
            val anchoDibujado = ANCHO_DIBUJO * escala
            val altoDibujado = ALTO_DIBUJO * escala
            return m.copy(
                x = (m.x * ancho - (ancho - anchoDibujado) / 2) / anchoDibujado,
                y = (m.y * alto - (alto - altoDibujado) / 2) / altoDibujado
            )
        }
    }
}
