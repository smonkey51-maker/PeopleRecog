package it.nforcolin.peoplerecog

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Motore
import it.nforcolin.peoplerecog.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule
    val permesso: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    /** La foto di pubblico dominio dell'astronauta Eileen Collins (NASA). */
    private fun foto(): Bitmap =
        InstrumentationRegistry.getInstrumentation().context.assets.open("astronauta.png").use(BitmapFactory::decodeStream)

    @Test
    fun registraERiconosce() {
        Motore(app).use { motore ->
            val volto = motore.elabora(foto(), emptyList(), 0).single()
            assertTrue(volto.testo, volto.testo.startsWith("Sconosciuto"))
            assertTrue(volto.testo, volto.testo.endsWith("felice"))
            val anni = Regex("circa (\\d+)").find(volto.testo)!!.groupValues[1].toInt()
            assertTrue("età $anni", anni in 25..55)
            assertNotNull(volto.impronta)

            val archivio = Archivio(app, "prova.json")
            archivio.salva(Persona("Eileen", listOf(volto.impronta!!)))
            // Riletto da disco, e con la foto specchiata.
            val specchio = Matrix().apply { setScale(-1f, 1f) }
            val f = foto()
            val specchiata = Bitmap.createBitmap(f, 0, 0, f.width, f.height, specchio, true)
            Motore(app).use { nuovo ->
                val poi = nuovo.elabora(specchiata, Archivio(app, "prova.json").persone, 0).single()
                assertTrue(poi.testo, poi.testo.startsWith("Questo è Eileen"))
            }
            archivio.cancella("Eileen")
            assertEquals(0, archivio.persone.size)
        }
    }

    @Test
    fun siApreEResta() {
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(8000) // il tempo di avviare la fotocamera e analizzare qualche fotogramma
            assertEquals(Lifecycle.State.RESUMED, it.state)
        }
    }
}
