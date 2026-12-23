package com.example.inventariotiendas

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.inventariotiendas.databinding.ActivityListaTiendasBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class ListaTiendasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListaTiendasBinding
    private val db = FirebaseFirestore.getInstance()
    private val adapter = TiendaAdapter { tienda ->
        startActivity(Intent(this, DetalleTiendaActivity::class.java).putExtra("ID", tienda.id))
    }

    /** Tiendas del grupo; null mientras no haya llegado ninguna respuesta */
    private var tiendas: List<Tienda>? = null

    private var escucha: ListenerRegistration? = null
    private var grupoEscuchado: String? = null

    // Al abrir, los datos del móvil llegan antes que los del servidor: el aviso espera un poco
    private val reloj = Handler(Looper.getMainLooper())
    private val avisarSinConexion = Runnable { binding.tvSinConexion.visibility = View.VISIBLE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListaTiendasBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.respetarBarras()

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            irALogin()
            return
        }

        binding.rvTiendas.layoutManager = LinearLayoutManager(this)
        binding.rvTiendas.adapter = adapter
        binding.edtBuscar.doAfterTextChanged { mostrarTiendas() }
        binding.filtros.setOnCheckedStateChangeListener { _, _ -> mostrarTiendas() }
        binding.fabAdd.setOnClickListener {
            startActivity(Intent(this, DetalleTiendaActivity::class.java))
        }
        binding.btnMenu.setOnClickListener { boton ->
            PopupMenu(this, boton).apply {
                inflate(R.menu.lista)
                setOnMenuItemClickListener { opcion ->
                    when (opcion.itemId) {
                        R.id.informePdf -> elegirInforme()
                        R.id.privacidad -> abrirPrivacidad()
                        R.id.cerrarSesion -> confirmarCierreDeSesion()
                    }
                    true
                }
            }.show()
        }

        cargarTiendas(currentUser)
    }

    private fun elegirInforme() {
        val todas = tiendas
        if (todas.isNullOrEmpty()) {
            mostrarError("No hay tiendas para el informe", null)
            return
        }
        val opciones = listOf<String?>(null) + Formulario.ESTADOS
        val textos = opciones.map { "${it ?: "Todas"} (${FiltroTiendas.contar(todas, it)})" }
        // Se propone el estado por el que ya se está filtrando
        var elegida = when (binding.filtros.checkedChipId) {
            R.id.chipNueva -> 1
            R.id.chipUsada -> 2
            R.id.chipReparar -> 3
            else -> 0
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Informe en PDF: una página por tienda")
            .setSingleChoiceItems(textos.toTypedArray(), elegida) { _, i -> elegida = i }
            .setPositiveButton("Abrir") { _, _ -> crearInforme(todas, opciones[elegida], compartir = false) }
            .setNegativeButton("Compartir") { _, _ -> crearInforme(todas, opciones[elegida], compartir = true) }
            .setNeutralButton("Cancelar", null)
            .show()
    }

    private fun crearInforme(todas: List<Tienda>, estado: String?, compartir: Boolean) {
        val elegidas = FiltroTiendas.paraInforme(todas, estado)
        if (elegidas.isEmpty()) {
            mostrarError("No hay ninguna tienda con el estado «$estado»", null)
            return
        }
        val aviso = Snackbar.make(binding.root, "Preparando el informe…", Snackbar.LENGTH_INDEFINITE)
            .setAnchorView(binding.fabAdd)
        aviso.show()
        val fecha = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nombre = "Tiendas ${estado ?: "todas"} $fecha"
        thread {
            val archivo = try {
                InformePdf(this).crear(elegidas, nombre)
            } catch (e: Exception) {
                Log.e(TAG, "Error al crear el informe", e)
                null
            }
            runOnUiThread {
                aviso.dismiss()
                if (isDestroyed) return@runOnUiThread
                if (archivo == null) mostrarError("No se pudo crear el informe", null)
                else enviarInforme(archivo, compartir)
            }
        }
    }

    private fun enviarInforme(archivo: File, compartir: Boolean) {
        val uri = FileProvider.getUriForFile(this, "$packageName.archivos", archivo)
        val enviar = Intent(Intent.ACTION_SEND).setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        enviar.clipData = ClipData.newRawUri(archivo.name, uri)
        if (!compartir) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
                return
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No hay ninguna app para ver PDF: se ofrece compartir", e)
            }
        }
        startActivity(Intent.createChooser(enviar, "Compartir informe"))
    }

    private fun confirmarCierreDeSesion() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cerrar sesión")
            .setMessage("Para volver a entrar necesitarás conexión.")
            .setPositiveButton("Cerrar sesión") { _, _ ->
                escucha?.remove()
                escucha = null
                FirebaseAuth.getInstance().signOut()
                irALogin()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroy() {
        reloj.removeCallbacks(avisarSinConexion)
        escucha?.remove()
        super.onDestroy()
    }

    private fun irALogin() {
        val intent = Intent(this, LoginActivity::class.java)
        // Evitar que el usuario pueda volver con el botón atrás
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }

    /**
     * Muestra enseguida las tiendas del último grupo conocido (Firestore las sirve de su
     * copia local si no hay conexión) y comprueba en segundo plano si el grupo ha cambiado.
     */
    private fun cargarTiendas(user: FirebaseUser) {
        val guardado = GrupoUsuario.guardado(this, user)
        if (guardado != null) escucharGrupo(user, guardado)

        GrupoUsuario.actualizar(this, user,
            onResult = { grupo ->
                if (!isDestroyed && FirebaseAuth.getInstance().currentUser?.uid == user.uid) {
                    if (grupo != null) {
                        escucharGrupo(user, grupo)
                    } else {
                        dejarDeEscuchar()
                        binding.progreso.visibility = View.GONE
                        mostrarError("Tu cuenta no tiene un grupo asignado", user)
                    }
                }
            },
            onError = { e ->
                Log.w(TAG, "No se pudo actualizar el grupo", e)
                if (!isDestroyed && guardado == null) {
                    binding.progreso.visibility = View.GONE
                    mostrarError("No se pudieron cargar las tiendas. Revisa la conexión", user)
                }
            }
        )
    }

    private fun dejarDeEscuchar() {
        escucha?.remove()
        escucha = null
        grupoEscuchado = null
        tiendas = null
        mostrarTiendas()
    }

    private fun escucharGrupo(user: FirebaseUser, grupo: String) {
        if (escucha != null && grupoEscuchado == grupo) return
        dejarDeEscuchar()
        grupoEscuchado = grupo

        escucha = db.collection("tiendas")
            .whereEqualTo("grupo", grupo)
            .orderBy("nombre_tienda", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null) {
                    // Tras un error Firestore cancela la escucha: hay que volver a crearla
                    Log.e(TAG, "Error al leer las tiendas", error)
                    escucha = null
                    binding.progreso.visibility = View.GONE
                    mostrarError("No se pudieron cargar las tiendas", user)
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener

                val deCopiaLocal = snap.metadata.isFromCache
                reloj.removeCallbacks(avisarSinConexion)
                if (deCopiaLocal) {
                    reloj.postDelayed(avisarSinConexion, 2_000)
                    // Sin copia local todavía no se sabe si el inventario está vacío
                    if (snap.isEmpty && tiendas == null) return@addSnapshotListener
                } else {
                    binding.tvSinConexion.visibility = View.GONE
                }

                val leidas = mutableListOf<Tienda>()
                var ilegibles = 0
                snap.documents.forEach { doc ->
                    try {
                        doc.toObject(Tienda::class.java)?.let { t ->
                            t.id = doc.id
                            leidas.add(t)
                        }
                    } catch (e: RuntimeException) {
                        Log.e(TAG, "Tienda ilegible: ${doc.id}", e)
                        ilegibles++
                    }
                }
                tiendas = leidas
                mostrarTiendas()
                if (ilegibles > 0 && snap.documentChanges.isNotEmpty()) {
                    mostrarError("Tiendas con datos dañados que no se muestran: $ilegibles", null)
                }
            }
    }

    /** Si se indica [reintentarCon], el aviso se queda en pantalla con un botón para reintentar. */
    private fun mostrarError(mensaje: String, reintentarCon: FirebaseUser?) {
        val duracion = if (reintentarCon != null) Snackbar.LENGTH_INDEFINITE else Snackbar.LENGTH_LONG
        val aviso = Snackbar.make(binding.root, mensaje, duracion).setAnchorView(binding.fabAdd)
        if (reintentarCon != null) aviso.setAction("Reintentar") { cargarTiendas(reintentarCon) }
        aviso.show()
    }

    /** Aplica la búsqueda y el filtro elegidos en pantalla */
    private fun mostrarTiendas() {
        val todas = tiendas
        val chips = listOf(
            binding.chipTodas to null,
            binding.chipNueva to "Nueva",
            binding.chipUsada to "Usada",
            binding.chipReparar to REPARAR
        )
        for ((chip, estado) in chips) {
            val nombre = estado ?: "Todas"
            chip.text = if (todas == null) nombre else "$nombre ${FiltroTiendas.contar(todas, estado)}"
        }

        val estado = chips.firstOrNull { it.first.isChecked }?.second
        val visibles = FiltroTiendas.filtrar(todas.orEmpty(), binding.edtBuscar.text.toString(), estado)
        adapter.submitList(visibles)

        binding.progreso.visibility = if (todas == null) View.VISIBLE else View.GONE
        binding.tvVacio.visibility = if (todas != null && visibles.isEmpty()) View.VISIBLE else View.GONE
        binding.tvVacio.text = if (todas.isNullOrEmpty()) {
            "Todavía no hay tiendas. Pulsa «Añadir tienda» para registrar la primera."
        } else {
            "Ninguna tienda coincide. Prueba con otro nombre o quita el filtro."
        }
    }

    private companion object {
        const val TAG = "ListaTiendas"
    }
}
