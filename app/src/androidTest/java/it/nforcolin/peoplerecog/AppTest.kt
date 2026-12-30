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
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Motore
import it.nforcolin.peoplerecog.motore.Volto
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

    /** Il rilevatore insegue i visi da un fotogramma all'altro: gliene si danno alcuni, come dalla fotocamera. */
    private fun Motore.guarda(immagine: Bitmap, persone: List<Persona>): Volto {
        var volti = emptyList<Volto>()
        for (n in 0 until 10) {
            volti = elabora(immagine, persone, n * 100L)
            if (volti.isNotEmpty()) return volti.single()
        }
        throw AssertionError("Nessun viso. Senza inseguimento: ${diagnosi(immagine)}")
    }

    private fun diagnosi(immagine: Bitmap): String = listOf(1, 2).joinToString { modo ->
        val rilevatore = FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(modo).build())
        "modo $modo: " + Tasks.await(rilevatore.process(InputImage.fromBitmap(immagine, 0))).size
    }

    @Test
    fun registraERiconosce() {
        Motore(app).use { motore ->
            val volto = motore.guarda(foto(), emptyList())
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
                val poi = nuovo.guarda(specchiata, Archivio(app, "prova.json").persone)
                assertTrue(poi.testo, poi.testo.startsWith("Questo è Eileen"))
            }
            archivio.cancella("Eileen")
            assertEquals(0, archivio.persone.size)
        }
    }

    @Test
    fun siApreEResta() {
        // Le richieste del primo avvio (notifiche, batteria) coprirebbero l'app: qui risultano già fatte.
        app.getSharedPreferences("sottofondo", android.content.Context.MODE_PRIVATE).edit()
            .putBoolean("notifiche", true).putBoolean("batteria", true).commit()
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(8000) // il tempo di avviare la fotocamera e analizzare qualche fotogramma
            assertEquals(Lifecycle.State.RESUMED, it.state)
        }
    }
}
