package com.example.inventariotiendas

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Lista, guardado y conflictos contra el Firebase local. Se omiten si no está en marcha. */
@RunWith(AndroidJUnit4::class)
class TiendasLocalTest {

    private fun tienda(nombre: String, estado: String, grupo: String = GRUPO) = mapOf(
        "nombre_tienda" to nombre, "tipo_tienda" to "Canadiense", "estado" to estado,
        "num_piquetas" to 12, "num_gomas" to 6, "grupo" to grupo
    )

    @Before
    fun preparar() {
        FirebaseLocal.empezar(GRUPO)
        FirebaseLocal.escribir("lince", tienda("Lince", "Usada"))
        FirebaseLocal.escribir("aguila", tienda("Aguila", "Nueva"))
        FirebaseLocal.escribir("ajena", tienda("Ajena", "Nueva", grupo = "otro"))
    }

    @After
    fun reconectar() {
        Tasks.await(FirebaseFirestore.getInstance().enableNetwork())
    }

    private fun esperarA(que: String, condicion: () -> Boolean) {
        val limite = SystemClock.elapsedRealtime() + 15_000
        while (!condicion()) {
            assertTrue("No ha ocurrido: $que", SystemClock.elapsedRealtime() < limite)
            SystemClock.sleep(100)
        }
    }

    private fun ActivityScenario<ListaTiendasActivity>.nombres(): List<String> {
        val salida = mutableListOf<String>()
        onActivity {
            val rv = it.findViewById<RecyclerView>(R.id.rvTiendas)
            for (i in 0 until rv.childCount) {
                salida += rv.getChildAt(i).findViewById<TextView>(R.id.tvNombre).text.toString()
            }
        }
        return salida
    }

    /** Abre la lista (que recuerda el grupo) y espera a que cargue */
    private fun abrirLista() = ActivityScenario.launch(ListaTiendasActivity::class.java).also { s ->
        esperarA("la lista muestra las tiendas del grupo") { s.nombres() == listOf("Aguila", "Lince") }
    }

    private fun abrirLince(): ActivityScenario<DetalleTiendaActivity> {
        val intent = Intent(ApplicationProvider.getApplicationContext(), DetalleTiendaActivity::class.java)
            .putExtra("ID", "lince")
        return ActivityScenario.launch<DetalleTiendaActivity>(intent).also { s ->
            esperarA("se carga la tienda") { s.leer { it.findViewById<View>(R.id.btnGuardar).isEnabled } }
        }
    }

    private fun <T> ActivityScenario<DetalleTiendaActivity>.leer(f: (DetalleTiendaActivity) -> T): T {
        var r: T? = null
        onActivity { r = f(it) }
        @Suppress("UNCHECKED_CAST")
        return r as T
    }

    private fun ActivityScenario<DetalleTiendaActivity>.escribir(id: Int, texto: String) =
        onActivity { it.findViewById<EditText>(id).setText(texto) }

    private fun ActivityScenario<DetalleTiendaActivity>.guardar() =
        onActivity { it.findViewById<View>(R.id.btnGuardar).performClick() }

    private fun entero(campo: String) =
        FirebaseLocal.leer("lince").getJSONObject(campo).getString("integerValue").toInt()

    @Test
    fun laListaMuestraSoloElGrupoYFiltra() {
        abrirLista().use { s ->
            s.onActivity {
                assertEquals("Todas 2", it.findViewById<TextView>(R.id.chipTodas).text.toString())
                assertEquals("Usada 1", it.findViewById<TextView>(R.id.chipUsada).text.toString())
                it.findViewById<View>(R.id.chipUsada).performClick()
            }
            esperarA("se filtra por estado") { s.nombres() == listOf("Lince") }
            s.recreate()
            esperarA("el filtro sobrevive al giro") { s.nombres() == listOf("Lince") }
        }
    }

    @Test
    fun seCombinanLosCambiosDeDosPersonas() {
        abrirLince().use { s ->
            s.escribir(R.id.edtPiquetas, "11")
            FirebaseLocal.escribir("lince", mapOf("num_gomas" to 3))
            SystemClock.sleep(1_000)
            s.guardar()
            esperarA("se guardan mis piquetas") { entero("num_piquetas") == 11 }
            assertEquals(3, entero("num_gomas"))
        }
    }

    @Test
    fun siAmbosCambianLoMismoSePregunta() {
        abrirLince().use { s ->
            s.escribir(R.id.edtPiquetas, "11")
            FirebaseLocal.escribir("lince", mapOf("num_piquetas" to 9))
            SystemClock.sleep(1_000)
            s.guardar()
            SystemClock.sleep(1_000)
            assertFalse(s.leer { it.isFinishing })
            assertEquals(9, entero("num_piquetas"))
        }
    }

    @Test
    fun siNoHeTocadoNadaVeoLosCambiosDelOtro() {
        abrirLince().use { s ->
            FirebaseLocal.escribir("lince", mapOf("num_piquetas" to 9))
            esperarA("aparece el valor nuevo") {
                s.leer { it.findViewById<EditText>(R.id.edtPiquetas).text.toString() } == "9"
            }
        }
    }

    @Test
    fun sinConexionSeVeLaListaYSeGuardaParaLuego() {
        abrirLista().close()
        Tasks.await(FirebaseFirestore.getInstance().disableNetwork())

        abrirLista().use { s ->
            esperarA("se avisa de que no hay conexión") {
                var visible = false
                s.onActivity { visible = it.findViewById<View>(R.id.tvSinConexion).visibility == View.VISIBLE }
                visible
            }
        }
        ActivityScenario.launch(DetalleTiendaActivity::class.java).use { s ->
            s.escribir(R.id.edtNombre, "Bosque")
            s.guardar()
            esperarA("se cierra sin esperar al servidor") { s.state == Lifecycle.State.DESTROYED }
        }
        assertFalse("Bosque" in FirebaseLocal.nombres())

        Tasks.await(FirebaseFirestore.getInstance().enableNetwork())
        esperarA("llega al servidor al reconectar") { "Bosque" in FirebaseLocal.nombres() }
    }

    private companion object {
        const val GRUPO = "grupo-prueba"
    }
}
