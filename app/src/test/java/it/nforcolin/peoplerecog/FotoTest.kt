package it.nforcolin.peoplerecog

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import it.nforcolin.peoplerecog.widget.WidgetMirino
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Volto
import it.nforcolin.peoplerecog.ui.Colori
import it.nforcolin.peoplerecog.ui.ConPermesso
import it.nforcolin.peoplerecog.ui.Schermata
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Le foto delle schermate, con l'astronauta delle prove al posto della fotocamera: ./gradlew testProvaUnitTest --tests '*FotoTest' -Pfoto=cartella */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = Application::class)
class FotoTest {
    @get:Rule val regola = createAndroidComposeRule<ComponentActivity>()
    private val cartella: String? = System.getProperty("foto")

    @Before fun soloSuRichiesta() = assumeTrue(cartella != null)

    private val viso = RectF(.18f, .13f, .58f, .34f)

    private fun apri(volti: List<Volto>, nota: Boolean = true) {
        val archivio = Archivio(regola.activity, "foto.json")
        if (nota) archivio.salva(Persona("Eileen", listOf(floatArrayOf(1f))))
        val immagine = BitmapFactory.decodeFile("src/androidTest/assets/astronauta.png").asImageBitmap()
        mostra { Schermata(archivio) { _, ricevi -> Image(immagine, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop); LaunchedEffect(Unit) { ricevi(volti) } } }
    }

    private fun mostra(c: @Composable () -> Unit) = regola.setContent { MaterialTheme(Colori) { Surface(Modifier.fillMaxSize()) { c() } } }

    private fun foto(nome: String) {
        regola.waitForIdle()
        File(cartella!!).mkdirs()
        File(cartella, "$nome.png").outputStream().use { regola.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun conosciuta() { apri(listOf(Volto(1, viso, "Questo è Eileen, circa 40 anni, felice", "Sta salutando", null, true))); foto("1-conosciuta") }
    @Test fun nuova() { apri(listOf(Volto(1, viso, "Sconosciuto, circa 40 anni, felice", null, null))); foto("2-nuova") }
    @Test fun nessuno() { apri(emptyList(), nota = false); foto("3-nessuno") }
    @Test fun permesso() { mostra { ConPermesso(false) { } }; foto("5-permesso") }
    @Test @Config(qualifiers = "w320dp-h533dp", fontScale = 1.5f) fun piccolo() { apri(listOf(Volto(1, viso, "Questo è Eileen, circa 40 anni, felice", "Sta salutando", null, true))); foto("6-piccolo") }

    /** Il widget a una e a due righe, come sta nella schermata Home. */
    private fun widget(nome: String, vararg viste: (Int) -> android.widget.RemoteViews) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val d = ctx.resources.displayMetrics.density
        val casa = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.VERTICAL; setBackgroundColor(0xFF7A8FA6.toInt()); setPadding(40, 40, 40, 16) }
        for (v in viste) for (alto in listOf(70, 84, 150)) casa.addView(
            v(alto).apply(ctx, casa), android.widget.LinearLayout.LayoutParams((330 * d).toInt(), (alto * d).toInt()).apply { bottomMargin = 24 },
        )
        casa.measure(0, 0)
        casa.layout(0, 0, casa.measuredWidth, casa.measuredHeight)
        val b = Bitmap.createBitmap(casa.width, casa.height, Bitmap.Config.ARGB_8888)
        casa.draw(android.graphics.Canvas(b))
        File(cartella!!).mkdirs()
        File(cartella, "$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun widgetHome() = widget("widget", { alto -> WidgetMirino.vista(regola.activity, 0, alto) }, { alto -> WidgetMirino.vista(regola.activity, 12, alto) })
}
