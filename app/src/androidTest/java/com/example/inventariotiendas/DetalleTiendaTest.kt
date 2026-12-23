package com.example.inventariotiendas

import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.inventariotiendas.ui.AnnotationView
import com.google.android.material.textfield.TextInputLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Formulario de una tienda, sin guardar nada. */
@RunWith(AndroidJUnit4::class)
class DetalleTiendaTest {

    @Before
    fun conectar() = FirebaseLocal.conectar()

    private fun esperar() = InstrumentationRegistry.getInstrumentation().waitForIdleSync()

    private fun View.tocar(x: Float, y: Float, hastaY: Float = y) {
        val t = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to y, MotionEvent.ACTION_UP to hastaY).forEach { (accion, posY) ->
            MotionEvent.obtain(t, t, accion, x, posY, 0).also { dispatchTouchEvent(it); it.recycle() }
        }
    }

    private fun ActivityScenario<DetalleTiendaActivity>.ponerEnReparar() {
        onActivity { it.findViewById<View>(R.id.btnReparar).performClick() }
        esperar()
    }

    @Test
    fun lasMarcasUsanElTipoElegidoYSobrevivenAlGiro() {
        ActivityScenario.launch(DetalleTiendaActivity::class.java).use { s ->
            s.ponerEnReparar()
            var fecha = ""
            s.onActivity {
                it.findViewById<View>(R.id.btnPiezaVientos).performClick()
                val v = it.findViewById<AnnotationView>(R.id.annotationView)
                v.tocar(v.width * 0.5f, v.height * 0.5f)
                fecha = it.findViewById<TextView>(R.id.btnDate).text.toString()
            }
            s.recreate()
            esperar()
            s.onActivity {
                val v = it.findViewById<AnnotationView>(R.id.annotationView)
                val marca = v.marcas.single()
                assertEquals("Viento", marca.tipo)
                assertEquals(0.5f, marca.x, 0.01f)
                assertEquals(0.5f, marca.y, 0.01f)
                assertEquals("Viento", v.tipoActual)
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.repairOptions).visibility)
                assertEquals(fecha, it.findViewById<TextView>(R.id.btnDate).text.toString())
            }
        }
    }

    @Test
    fun arrastrarNoAnadeMarcas() {
        ActivityScenario.launch(DetalleTiendaActivity::class.java).use { s ->
            s.ponerEnReparar()
            s.onActivity {
                it.findViewById<View>(R.id.btnPiezaTienda).performClick()
                val v = it.findViewById<AnnotationView>(R.id.annotationView)
                v.tocar(100f, 50f, hastaY = 300f)
                assertEquals(0, v.marcas.size)
            }
        }
    }

    @Test
    fun noSeGuardaSinNombre() {
        ActivityScenario.launch(DetalleTiendaActivity::class.java).use { s ->
            s.onActivity {
                it.findViewById<View>(R.id.btnGuardar).performClick()
                assertNotNull(it.findViewById<TextInputLayout>(R.id.campoNombre).error)
                assertFalse(it.isFinishing)
            }
        }
    }

    @Test
    fun noSePuedeGuardarSiLaTiendaNoSeHaCargado() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), DetalleTiendaActivity::class.java)
            .putExtra("ID", "id-que-no-existe")
        ActivityScenario.launch<DetalleTiendaActivity>(intent).use { s ->
            // Al abrir y cuando la lectura ya ha fallado
            repeat(2) {
                s.onActivity { a ->
                    assertFalse(a.findViewById<View>(R.id.btnGuardar).isEnabled)
                    assertFalse(a.isFinishing)
                }
                SystemClock.sleep(12_000)
            }
        }
    }

    @Test
    fun elDibujoCambiaConElTipoYSobreviveAlGiro() {
        ActivityScenario.launch(DetalleTiendaActivity::class.java).use { s ->
            s.onActivity {
                val v = it.findViewById<AnnotationView>(R.id.annotationView)
                assertFalse(v.esIglu)
                it.findViewById<View>(R.id.btnIglu).performClick()
                assertTrue(v.esIglu)
            }
            s.recreate()
            s.onActivity {
                assertTrue(it.findViewById<AnnotationView>(R.id.annotationView).esIglu)
                it.findViewById<View>(R.id.btnCanadiense).performClick()
                assertFalse(it.findViewById<AnnotationView>(R.id.annotationView).esIglu)
            }
        }
    }
}
