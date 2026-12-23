package com.example.inventariotiendas

import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Conecta las pruebas al Firebase local (`firebase emulators:start`) para que nunca toquen
 * los datos reales. Toda prueba que abra una pantalla debe llamar antes a [conectar].
 */
object FirebaseLocal {

    private const val HOST = "10.0.2.2"
    private var conectado = false
    private val proyecto get() = FirebaseApp.getInstance().options.projectId!!

    @Synchronized
    fun conectar() {
        if (conectado) return
        FirebaseFirestore.getInstance().useEmulator(HOST, 8080)
        FirebaseAuth.getInstance().useEmulator(HOST, 9099)
        conectado = true
    }

    /** Vacía los datos locales y entra con un usuario nuevo de [grupo]. Sin Firebase local, omite la prueba. */
    fun empezar(grupo: String) {
        conectar()
        val disponible = try {
            pedir("GET", "http://$HOST:8080/", null); true
        } catch (e: Exception) {
            false
        }
        assumeTrue("Firebase local no está en marcha", disponible)

        pedir("DELETE", "http://$HOST:8080/emulator/v1/projects/$proyecto/databases/(default)/documents", null)
        val auth = FirebaseAuth.getInstance()
        auth.signOut()
        val correo = "prueba${System.nanoTime()}@example.com"
        val uid = Tasks.await(auth.createUserWithEmailAndPassword(correo, "secreto1"), 20, TimeUnit.SECONDS).user!!.uid
        pedir(
            "POST", "http://$HOST:9099/identitytoolkit.googleapis.com/v1/projects/$proyecto/accounts:update",
            JSONObject().put("localId", uid).put("customAttributes", JSONObject().put("group", grupo).toString())
        )
        // El grupo va dentro del token: hay que renovarlo para que las reglas lo vean
        Tasks.await(auth.currentUser!!.getIdToken(true), 20, TimeUnit.SECONDS)
    }

    private fun url(id: String) =
        "http://$HOST:8080/v1/projects/$proyecto/databases/(default)/documents/tiendas/$id"

    /** Escribe como si lo hiciera otra persona: directamente en el servidor */
    fun escribir(id: String, campos: Map<String, Any>) {
        val mascara = campos.keys.joinToString("&") { "updateMask.fieldPaths=$it" }
        val fields = JSONObject()
        campos.forEach { (k, v) -> fields.put(k, valor(v)) }
        pedir("PATCH", "${url(id)}?$mascara", JSONObject().put("fields", fields))
    }

    fun leer(id: String): JSONObject = JSONObject(pedir("GET", url(id), null)).getJSONObject("fields")

    /** Nombres de las tiendas que hay en el servidor */
    fun nombres(): List<String> {
        val docs = JSONObject(pedir("GET", url("").trimEnd('/'), null)).optJSONArray("documents") ?: JSONArray()
        return (0 until docs.length()).map {
            docs.getJSONObject(it).getJSONObject("fields").getJSONObject("nombre_tienda").getString("stringValue")
        }
    }

    private fun valor(v: Any): JSONObject = when (v) {
        is Int -> JSONObject().put("integerValue", v.toString())
        is Double -> JSONObject().put("doubleValue", v)
        is List<*> -> JSONObject().put(
            "arrayValue", JSONObject().put("values", JSONArray(v.map { valor(it!!) }))
        )
        is Map<*, *> -> JSONObject().put("mapValue", JSONObject().put("fields", JSONObject().also { o ->
            v.forEach { (k, x) -> o.put(k as String, valor(x!!)) }
        }))
        else -> JSONObject().put("stringValue", v.toString())
    }

    private fun pedir(metodo: String, direccion: String, cuerpo: JSONObject?): String {
        val c = URL(direccion).openConnection() as HttpURLConnection
        c.connectTimeout = 5_000
        c.readTimeout = 10_000
        c.requestMethod = metodo
        c.setRequestProperty("Authorization", "Bearer owner")
        if (cuerpo != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
        }
        return c.inputStream.bufferedReader().use { it.readText() }
    }
}
