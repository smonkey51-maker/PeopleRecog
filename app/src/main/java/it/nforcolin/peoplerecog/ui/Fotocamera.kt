package it.nforcolin.peoplerecog.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.motore.Motore
import it.nforcolin.peoplerecog.motore.Volto
import java.util.concurrent.Executors

/** Anteprima e analisi condividono lo stesso ritaglio, così i riquadri cadono sopra i visi. */
@Composable
fun Fotocamera(frontale: Boolean, archivio: Archivio, suVolti: (List<Volto>) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val proprietario = LocalLifecycleOwner.current
    val vista = remember { PreviewView(context) }
    val consegna by rememberUpdatedState(suVolti)

    DisposableEffect(frontale) {
        val analisi = Executors.newSingleThreadExecutor()
        val principale = ContextCompat.getMainExecutor(context)
        var motore: Motore? = null
        var chiuso = false
        val futuro = ProcessCameraProvider.getInstance(context)

        futuro.addListener({
            if (chiuso) return@addListener
            vista.post {
                if (chiuso) return@post
                val anteprima = Preview.Builder().build().apply { surfaceProvider = vista.surfaceProvider }
                val lettura = ImageAnalysis.Builder()
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        ResolutionSelector.Builder().setResolutionStrategy(
                            ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                        ).build(),
                    )
                    .build()
                var ultimaAnalisi = 0L
                lettura.setAnalyzer(analisi) { fotogramma ->
                    fotogramma.use {
                        // Al più una quindicina di letture al secondo: l'anteprima resta fluida e il telefono non scalda.
                        val adesso = SystemClock.elapsedRealtime()
                        if (adesso - ultimaAnalisi < 70) return@use
                        ultimaAnalisi = adesso
                        val m = motore ?: Motore(context.applicationContext).also { nuovo -> motore = nuovo }
                        val volti = m.elabora(it.diritto(), archivio.persone, SystemClock.elapsedRealtime())
                        principale.execute { if (!chiuso) consegna(volti) }
                    }
                }
                val gruppo = UseCaseGroup.Builder().addUseCase(anteprima).addUseCase(lettura)
                vista.viewPort?.let { gruppo.setViewPort(it) }
                futuro.get().apply {
                    unbindAll()
                    bindToLifecycle(
                        proprietario,
                        if (frontale) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
                        gruppo.build(),
                    )
                }
            }
        }, principale)

        onDispose {
            chiuso = true
            if (futuro.isDone) futuro.get().unbindAll()
            analisi.execute { motore?.close() }
            analisi.shutdown()
        }
    }

    AndroidView(factory = { vista }, modifier = modifier)
}

/** La parte visibile del fotogramma, ruotata come la si vede sullo schermo. */
private fun ImageProxy.diritto(): Bitmap {
    val intero = toBitmap()
    val rotazione = Matrix().apply { postRotate(imageInfo.rotationDegrees.toFloat()) }
    val r = cropRect
    return Bitmap.createBitmap(intero, r.left, r.top, r.width(), r.height(), rotazione, true)
}
