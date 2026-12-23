package com.example.inventariotiendas

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import com.example.inventariotiendas.databinding.ActivityDetalleTiendaBinding
import com.google.android.gms.tasks.Task
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

class DetalleTiendaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetalleTiendaBinding
    private val db = FirebaseFirestore.getInstance()
    private var tiendaId: String? = null
    private var escucha: ListenerRegistration? = null

    /** Datos con los que se empezó a editar; null mientras no se hayan leído */
    private var base: Formulario? = null

    /** Última versión recibida del servidor, para detectar cambios de otra persona */
    private var servidor: Formulario? = null
    private var borradaPorOtro = false

    // null solo si se edita una tienda que no tiene fecha guardada
    private var fecha: Long? = null
    private val piezasElegidas = mutableSetOf<Pieza>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetalleTiendaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.respetarBarras()

        tiendaId = intent.getStringExtra("ID")
        binding.tvTitulo.text = if (tiendaId != null) "Editar tienda" else "Añadir tienda"
        binding.btnDelete.visibility = if (tiendaId != null) View.VISIBLE else View.GONE

        binding.btnClose.setOnClickListener { finish() }
        binding.btnDelete.setOnClickListener { confirmarBorrado() }
        binding.btnDate.setOnClickListener { elegirFecha() }
        binding.btnGuardar.setOnClickListener { guardar() }
        binding.edtNombre.doAfterTextChanged { binding.campoNombre.error = null }
        prepararContador(binding.edtPiquetas, binding.btnPiquetasMenos, binding.btnPiquetasMas)
        prepararContador(binding.edtGomas, binding.btnGomasMenos, binding.btnGomasMas)
        binding.grupoTipo.addOnButtonCheckedListener { _, _, _ ->
            binding.annotationView.esIglu = binding.grupoTipo.checkedButtonId == binding.btnIglu.id
        }
        binding.grupoEstado.addOnButtonCheckedListener { _, _, _ -> mostrarReparaciones() }
        prepararReparaciones()

        @Suppress("DEPRECATION")
        base = savedInstanceState?.getSerializable(KEY_BASE) as? Formulario
        if (tiendaId == null) {
            if (base == null) {
                base = Formulario(
                    nombre = "", tipo = Formulario.TIPOS[0], piquetas = 0, gomas = 0, fecha = Date().time,
                    estado = Formulario.ESTADOS[0], reparaciones = emptySet(), marcas = emptyList()
                ).also { mostrar(it) }
            }
        } else {
            escucharTienda()
        }
        actualizarCarga()
    }

    override fun onDestroy() {
        escucha?.remove()
        super.onDestroy()
    }

    // --- Leer la tienda ---

    private fun escucharTienda() {
        val id = tiendaId ?: return
        escucha?.remove()
        escucha = db.collection("tiendas").document(id).addSnapshotListener { doc, error ->
            if (error != null || doc == null) {
                Log.e(TAG, "Error al leer la tienda $id", error)
                if (base == null) avisarErrorDeCarga()
            } else {
                recibirTienda(doc)
            }
        }
    }

    private fun recibirTienda(doc: DocumentSnapshot) {
        val tienda = try {
            doc.toObject(Tienda::class.java)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Tienda ilegible: ${doc.id}", e)
            null
        }
        val inicial = base
        if (tienda == null) {
            if (inicial == null) avisarErrorDeCarga()
            else if (!doc.exists() && !doc.metadata.isFromCache) borradaPorOtro = true
            return
        }

        borradaPorOtro = false
        val recibido = Formulario.desde(tienda, resources.configuration.smallestScreenWidthDp)
        servidor = recibido
        // Si aquí no se ha tocado nada, se muestra lo más reciente sin preguntar
        if (inicial == null || leer().cambiosDesde(inicial).isEmpty()) {
            if (recibido != inicial) {
                base = recibido
                mostrar(recibido)
            }
            actualizarCarga()
        }
    }

    /** Sin los datos originales no se deja editar: guardar los sustituiría por valores vacíos */
    private fun avisarErrorDeCarga() {
        escucha?.remove()
        escucha = null
        MaterialAlertDialogBuilder(this)
            .setTitle("No se pudo cargar la tienda")
            .setMessage("Puede que no haya conexión o que alguien la haya borrado.")
            .setPositiveButton("Reintentar") { _, _ -> escucharTienda() }
            .setNegativeButton("Cerrar") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    private fun actualizarCarga() {
        val lista = base != null
        binding.contenido.visibility = if (lista) View.VISIBLE else View.INVISIBLE
        binding.progressBar.visibility = if (lista) View.GONE else View.VISIBLE
        binding.btnGuardar.isEnabled = lista
        binding.btnGuardar.text = if (lista) "Guardar tienda" else "Cargando…"
    }

    // --- Formulario ---

    private fun botonesTipo() = listOf(binding.btnCanadiense, binding.btnIglu)
    private fun botonesEstado() = listOf(binding.btnNueva, binding.btnUsada, binding.btnReparar)

    private fun botonesPieza(): Map<Pieza, MaterialButton> = mapOf(
        Pieza.TIENDA to binding.btnPiezaTienda as MaterialButton,
        Pieza.CHUPETES to binding.btnPiezaChupetes as MaterialButton,
        Pieza.VIENTOS to binding.btnPiezaVientos as MaterialButton
    )

    private fun mostrar(f: Formulario) {
        binding.edtNombre.setText(f.nombre)
        binding.edtPiquetas.setText(f.piquetas.toString())
        binding.edtGomas.setText(f.gomas.toString())
        binding.grupoTipo.check(botonesTipo()[Formulario.TIPOS.indexOf(f.tipo)].id)
        binding.grupoEstado.check(botonesEstado()[Formulario.ESTADOS.indexOf(f.estado)].id)
        mostrarFecha(f.fecha)
        piezasElegidas.clear()
        piezasElegidas.addAll(Pieza.values().filter { it.reparacion in f.reparaciones })
        binding.annotationView.marcas = f.marcas
        binding.annotationView.tipoActual = piezasElegidas.firstOrNull()?.marca
        mostrarReparaciones()
    }

    /** Lo que hay en pantalla. [completo] incluye también las marcas que ahora están ocultas. */
    private fun leer(completo: Boolean = false): Formulario {
        val f = Formulario(
            nombre = binding.edtNombre.text.toString().let { if (completo) it else it.trim() },
            tipo = Formulario.TIPOS[botonesTipo().indexOfFirst { it.id == binding.grupoTipo.checkedButtonId }.coerceAtLeast(0)],
            piquetas = binding.edtPiquetas.numero(),
            gomas = binding.edtGomas.numero(),
            fecha = fecha,
            estado = estadoElegido(),
            reparaciones = piezasElegidas.map { it.reparacion }.toSet(),
            marcas = binding.annotationView.marcas
        )
        return if (completo) f else f.limpio()
    }

    private fun estadoElegido() = Formulario.ESTADOS[
        botonesEstado().indexOfFirst { it.id == binding.grupoEstado.checkedButtonId }.coerceAtLeast(0)
    ]

    private fun EditText.numero() = text.toString().toIntOrNull() ?: 0

    private fun prepararContador(campo: EditText, menos: View, mas: View) {
        menos.setOnClickListener { campo.setText((campo.numero() - 1).coerceAtLeast(0).toString()) }
        mas.setOnClickListener { campo.setText((campo.numero() + 1).coerceAtMost(9999).toString()) }
    }

    private fun mostrarFecha(nueva: Long?) {
        fecha = nueva
        binding.btnDate.text = nueva
            ?.let { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it)) }
            ?: "Sin fecha"
    }

    private fun elegirFecha() {
        val cal = Calendar.getInstance()
        fecha?.let { cal.timeInMillis = it }
        DatePickerDialog(
            this,
            { _, y, m, d -> mostrarFecha(GregorianCalendar(y, m, d).timeInMillis) },
            cal[Calendar.YEAR], cal[Calendar.MONTH], cal[Calendar.DAY_OF_MONTH]
        ).show()
    }

    // --- Reparaciones ---

    private fun prepararReparaciones() {
        for ((pieza, boton) in botonesPieza()) {
            boton.setOnClickListener { pulsarPieza(pieza) }
        }
        binding.btnUndoMark.setOnClickListener { binding.annotationView.deshacer() }
        binding.annotationView.alCambiar = { mostrarReparaciones() }
        binding.annotationView.alTocarSinPieza = { aviso("Elige primero qué pieza está dañada") }
    }

    /** Elige la pieza para marcarla; si ya era la que se estaba marcando, la quita */
    private fun pulsarPieza(pieza: Pieza) {
        val dibujo = binding.annotationView
        if (pieza in piezasElegidas && dibujo.tipoActual == pieza.marca) {
            piezasElegidas.remove(pieza)
            dibujo.tipoActual = piezasElegidas.firstOrNull()?.marca
        } else {
            piezasElegidas.add(pieza)
            dibujo.tipoActual = pieza.marca
        }
        mostrarReparaciones()
    }

    private fun mostrarReparaciones() {
        binding.repairOptions.visibility = if (estadoElegido() == REPARAR) View.VISIBLE else View.GONE

        val dibujo = binding.annotationView
        dibujo.tiposVisibles = piezasElegidas.map { it.marca }.toSet()
        for ((pieza, boton) in botonesPieza()) {
            val elegida = pieza in piezasElegidas
            val activa = elegida && dibujo.tipoActual == pieza.marca
            val marcas = dibujo.marcas.count { it.tipo == pieza.marca }
            boton.text = if (elegida && marcas > 0) "${pieza.reparacion} $marcas" else pieza.reparacion
            boton.backgroundTintList = ContextCompat.getColorStateList(
                this, if (elegida) R.color.seleccion else R.color.superficie
            )
            boton.strokeColor = ContextCompat.getColorStateList(
                this, if (activa) R.color.primario else R.color.borde
            )
            boton.strokeWidth = ((if (activa) 2 else 1) * resources.displayMetrics.density).toInt()
            ViewCompat.setStateDescription(
                boton, if (activa) "Elegida, marcando" else if (elegida) "Elegida" else "No elegida"
            )
        }
        val actual = Pieza.values().firstOrNull { it.marca == dibujo.tipoActual }
        binding.tvAyudaMarcas.text = if (actual == null) {
            "Elige la pieza dañada y toca el dibujo donde esté el daño."
        } else {
            "Marcando ${actual.reparacion.lowercase(Locale.getDefault())}: toca el dibujo donde esté el daño."
        }
        binding.btnUndoMark.isEnabled = dibujo.marcas.any { it.tipo in dibujo.tiposVisibles }
    }

    // --- Guardar ---

    private fun guardar() {
        val inicial = base ?: return
        val actual = leer()
        if (actual.nombre.isEmpty()) {
            binding.campoNombre.error = "Escribe un nombre"
            binding.edtNombre.requestFocus()
            return
        }
        if (actual.estado == REPARAR && actual.reparaciones.isEmpty()) {
            aviso("Elige al menos una pieza que reparar")
            return
        }

        val id = tiendaId
        if (id == null) {
            crear(actual)
            return
        }
        if (borradaPorOtro) {
            MaterialAlertDialogBuilder(this)
                .setTitle("La tienda ya no existe")
                .setMessage("Otra persona la ha borrado, así que no se pueden guardar tus cambios.")
                .setPositiveButton("Cerrar") { _, _ -> finish() }
                .setNegativeButton("Seguir viendo", null)
                .show()
            return
        }

        val cambios = actual.cambiosDesde(inicial)
        val enServidor = servidor ?: inicial
        val conflictos = actual.conflictosCon(inicial, enServidor)
        if (conflictos.isEmpty()) {
            enviarCambios(id, actual, cambios)
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle("Otra persona ha cambiado esta tienda")
                .setMessage(
                    "También ha cambiado: " + conflictos.joinToString(", ") { it.descripcion } +
                        ". ¿Con qué versión te quedas?"
                )
                .setPositiveButton("Guardar la mía") { _, _ -> enviarCambios(id, actual, cambios) }
                .setNegativeButton("Ver la suya") { _, _ ->
                    base = enServidor
                    mostrar(enServidor)
                }
                .setNeutralButton("Cancelar", null)
                .show()
        }
    }

    /** Envía solo lo cambiado, para no pisar lo que otra persona haya editado a la vez */
    private fun enviarCambios(id: String, actual: Formulario, cambios: Set<Formulario.Parte>) {
        val datos = actual.paraFirestore(cambios)
        if (datos.isEmpty()) {
            finish()
            return
        }
        // update() falla si la tienda ya no existe, en lugar de volver a crearla
        enviarYCerrar(
            db.collection("tiendas").document(id).update(datos),
            "No se pudo guardar «${actual.nombre}»"
        )
    }

    private fun crear(actual: Formulario) {
        val grupo = FirebaseAuth.getInstance().currentUser?.let { GrupoUsuario.guardado(this, it) }
        if (grupo == null) {
            aviso("No se pudo obtener tu grupo. Vuelve a la lista con conexión e inténtalo de nuevo")
            return
        }
        val datos = actual.paraFirestore(Formulario.Parte.values().toSet()) + ("grupo" to grupo)
        enviarYCerrar(
            db.collection("tiendas").document().set(datos),
            "No se pudo guardar «${actual.nombre}»"
        )
    }

    private fun confirmarBorrado() {
        val id = tiendaId ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Borrar esta tienda?")
            .setMessage("Se borrará para todo el grupo y no se puede deshacer.")
            .setPositiveButton("Borrar") { _, _ ->
                enviarYCerrar(
                    db.collection("tiendas").document(id).delete(),
                    "No se pudo borrar la tienda"
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /**
     * Firestore aplica el cambio en el móvil al momento y lo envía cuando hay conexión; la
     * tarea no termina hasta entonces, así que no se espera. Si el servidor lo rechaza, se avisa
     * aunque esta pantalla ya esté cerrada.
     */
    private fun enviarYCerrar(tarea: Task<Void>, mensajeError: String) {
        escucha?.remove()
        escucha = null
        val app = applicationContext
        tarea.addOnFailureListener { e ->
            Log.e(TAG, mensajeError, e)
            Toast.makeText(app, mensajeError, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    private fun aviso(mensaje: String) =
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()

    // --- Girar la pantalla ---

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (base == null) return
        outState.putSerializable(KEY_BASE, base)
        outState.putSerializable(KEY_ACTUAL, leer(completo = true))
        outState.putString(KEY_TIPO_MARCA, binding.annotationView.tipoActual)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        @Suppress("DEPRECATION")
        val actual = savedInstanceState.getSerializable(KEY_ACTUAL) as? Formulario ?: return
        mostrar(actual)
        binding.annotationView.tipoActual = savedInstanceState.getString(KEY_TIPO_MARCA)
        mostrarReparaciones()
    }

    private companion object {
        const val TAG = "DetalleTienda"
        const val KEY_BASE = "base"
        const val KEY_ACTUAL = "actual"
        const val KEY_TIPO_MARCA = "tipoMarca"
    }
}
