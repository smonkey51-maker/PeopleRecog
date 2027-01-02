package it.nforcolin.peoplerecog

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.system.Os
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Modelli
import it.nforcolin.peoplerecog.motore.Motore
import it.nforcolin.peoplerecog.motore.Scorta
import it.nforcolin.peoplerecog.motore.Volto
import it.nforcolin.peoplerecog.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.net.URL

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
        throw AssertionError("Nessun viso")
    }

    /** Li scarica davvero, dagli stessi indirizzi del telefono. */
    @Before
    fun modelli() = Scorta.scarica(app) { }

    /** Un nome sbagliato si corregge senza registrare di nuovo, e due persone non possono avere lo stesso. */
    @Test
    fun ilNomeSiCorregge() {
        val archivio = Archivio(app, "prova-nomi.json")
        archivio.persone.forEach { archivio.cancella(it.nome) }
        archivio.salva(Persona("Mrio", listOf(floatArrayOf(1f, 2f))))
        archivio.salva(Persona("Anna", listOf(floatArrayOf(3f, 4f))))
        assertFalse(archivio.rinomina("Mrio", "Anna"))
        assertTrue(archivio.rinomina("Mrio", "Mario"))
        val riletto = Archivio(app, "prova-nomi.json").persone
        assertEquals(setOf("Mario", "Anna"), riletto.map { it.nome }.toSet())
        assertEquals(2f, riletto.first { it.nome == "Mario" }.impronte.single()[1])
    }

    /** Chi aggiorna da una versione con i modelli nell'APK ha già le copie: si tengono, e il resto si butta. */
    @Test
    fun leCopieBuoneSiTengono() {
        val m = Scorta.MODELLI.first { it.nome == "umore.onnx" }
        val buono = Scorta.file(app, m)
        val vecchio = File(app.noBackupFilesDir, "1767100000000-umore.onnx")
        val inutile = File(app.noBackupFilesDir, "1767100000000-eta_fasce.onnx").apply { writeText("x") }
        assertTrue(buono.renameTo(vecchio))
        assertEquals(m.byte, Scorta.mancano(app))
        Scorta.adotta(app)
        assertTrue(Scorta.pronta(app))
        assertFalse(vecchio.exists() || inutile.exists())

        // Una copia rovinata non passa, anche se la misura è giusta.
        buono.renameTo(vecchio)
        RandomAccessFile(vecchio, "rw").use { it.seek(1000); it.writeInt(42) }
        Scorta.adotta(app)
        assertFalse(buono.exists() || vecchio.exists())

        // Un download a metà riprende e arriva intero.
        File(buono.path + ".tmp").writeBytes(URL(m.indirizzo).openStream().use { it.readNBytes(1_000_000) })
        assertEquals(m.byte - 1_000_000, Scorta.mancano(app))
        Scorta.scarica(app) { }
        assertTrue(Scorta.pronta(app))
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

    /** Niente statistiche d'uso: né da ONNX Runtime né da ML Kit. */
    @Test
    fun nonInviaStatistiche() {
        Modelli(app).close()
        assertEquals("1", Os.getenv("ORT_DISABLE_TELEMETRY"))
        val dentro = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PROVIDERS or PackageManager.GET_SERVICES)
        val nomi = dentro.providers.orEmpty().map { it.name } + dentro.services.orEmpty().map { it.name }
        assertEquals(emptyList<String>(), nomi.filter { "Telemetry" in it || "TransportBackendDiscovery" in it })
    }

    @Test
    fun siApreEResta() {
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(8000) // il tempo di avviare la fotocamera e analizzare qualche fotogramma
            assertEquals(Lifecycle.State.RESUMED, it.state)
        }
    }
}
