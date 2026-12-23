package com.example.inventariotiendas

import com.google.firebase.Timestamp

/**
 * Modelo de datos para una tienda de campaña
 */
data class Tienda(
    var id: String = "",
    var tipo_tienda: String = "",
    var nombre_tienda: String = "",
    var num_piquetas: Int = 0,
    var num_gomas: Int = 0,
    var estado: String = "",
    var fecha_revision: Timestamp? = null,
    var reparaciones: List<String>? = null,
    var marks: List<Map<String, Any>>? = null,
    var marks_version: Int = 1,  // 1: relativas a la pantalla; 2: relativas al dibujo
    var grupo: String = ""
)
