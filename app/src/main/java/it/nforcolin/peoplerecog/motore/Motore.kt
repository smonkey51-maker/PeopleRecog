package it.nforcolin.peoplerecog.motore

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Matrix
import android.graphics.RectF
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import it.nforcolin.peoplerecog.domain.Corpo
import it.nforcolin.peoplerecog.domain.MODELLO_VISO
import it.nforcolin.peoplerecog.domain.Movimenti
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.domain.Punto
import it.nforcolin.peoplerecog.domain.Traccia
import it.nforcolin.peoplerecog.domain.chiE
import it.nforcolin.peoplerecog.domain.frase
import it.nforcolin.peoplerecog.domain.media
import it.nforcolin.peoplerecog.domain.similitudine
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

/** [riquadro] è in frazioni dell'immagine (0..1). [impronta] serve a registrare la persona. */
data class Volto(val id: Int, val riquadro: RectF, val testo: String, val movimento: String?, val impronta: FloatArray?, val riconosciuto: Boolean = false)

/** Dall'immagine ai volti descritti. Si usa da un solo thread, mai da quello principale. */
class Motore(context: Context) : AutoCloseable {
    private val modelli = Modelli(context)
    private val visi = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setMinFaceSize(0.1f)
            .enableTracking()
            .build(),
    )
    private val pose = PoseDetection.getClient(
        PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build(),
    )
    private val movimenti = Movimenti()

    private class Inseguito(val traccia: Traccia = Traccia(), var ultimaLettura: Long = 0, var ultimaEta: Long = 0, var impronta: FloatArray? = null) {
        var ultimoUmore: Long = 0
        var umoreLento: FloatArray? = null
    }

    private val inseguiti = mutableMapOf<Int, Inseguito>()

    fun elabora(immagine: Bitmap, persone: List<Persona>, tempoMs: Long): List<Volto> {
        val ingresso = InputImage.fromBitmap(immagine, 0)
        val trovati = Tasks.await(visi.process(ingresso))
        val (movimento, naso) = leggiCorpo(ingresso, tempoMs)

        inseguiti.keys.retainAll(trovati.mapNotNull { it.trackingId }.toSet())
        return trovati.mapIndexed { indice, viso ->
            val id = viso.trackingId ?: -(indice + 1)
            val inseguito = inseguiti.getOrPut(id) { Inseguito() }
            // I modelli sono la parte lenta: per ogni volto bastano poche letture al secondo.
            if (inseguito.impronta == null || tempoMs - inseguito.ultimaLettura >= INTERVALLO_MS) {
                leggiViso(immagine, viso, persone, inseguito, tempoMs)
                inseguito.ultimaLettura = tempoMs
            }
            val r = viso.boundingBox
            val letto = inseguito.impronta != null
            Volto(
                id = id,
                riquadro = RectF(
                    r.left.toFloat() / immagine.width,
                    r.top.toFloat() / immagine.height,
                    r.right.toFloat() / immagine.width,
                    r.bottom.toFloat() / immagine.height,
                ),
                testo = if (letto) {
                    inseguito.traccia.let { frase(it.nome, it.anni, it.umore, it.sicurezza) }
                } else {
                    "Avvicinati e guarda la fotocamera"
                },
                movimento = movimento?.takeIf { naso != null && r.contains(naso.x.toInt(), naso.y.toInt()) },
                impronta = inseguito.impronta?.takeIf { abs(viso.headEulerAngleY) < 30 },
                riconosciuto = letto && inseguito.traccia.nome != null,
            )
        }
    }

    private fun leggiViso(immagine: Bitmap, viso: Face, persone: List<Persona>, inseguito: Inseguito, tempoMs: Long) {
        val allineato = allinea(immagine, viso) ?: return
        val impronta = modelli.impronta(allineato)
        // Il modello dell'età è molto più pesante degli altri: si interroga più di rado.
        // Dopo la prima lettura contano solo i visi abbastanza frontali: di lato l'età sbanda.
        val frontale = abs(viso.headEulerAngleY) < 20 && abs(viso.headEulerAngleX) < 20
        val anni = if (inseguito.impronta == null || (frontale && tempoMs - inseguito.ultimaEta >= INTERVALLO_ETA_MS)) {
            inseguito.ultimaEta = tempoMs
            modelli.anni(inBande(immagine, viso, 1.2f))
        } else {
            null
        }
        inseguito.impronta = impronta
        val ritaglio = diritto(immagine, viso, 1.2f)
        // Il terzo modello è pesante: si rilegge di rado e nel frattempo vale la sua ultima risposta.
        val lento = inseguito.umoreLento?.takeIf { tempoMs - inseguito.ultimoUmore < INTERVALLO_UMORE_MS }
            ?: modelli.espressioneLenta(ritaglio).also {
                inseguito.umoreLento = it
                inseguito.ultimoUmore = tempoMs
            }
        val umore = media(modelli.espressioneRapida(allineato, ritaglio) + listOf(lento))
        inseguito.traccia.aggiungi(anni, umore, chiE(impronta, persone))
    }

    /** Il viso raddrizzato in un quadrato 224×224, con il [margine] chiesto attorno al riquadro. */
    private fun diritto(immagine: Bitmap, viso: Face, margine: Float): Bitmap {
        val r = viso.boundingBox
        val scala = 224f / (max(r.width(), r.height()) * margine)
        val matrice = Matrix().apply {
            postTranslate(-r.exactCenterX(), -r.exactCenterY())
            postRotate(inclinazione(viso))
            postScale(scala, scala)
            postTranslate(112f, 112f)
        }
        return ritaglia(immagine, matrice, 224)
    }

    /** Il riquadro del viso allargato di [margine], intero e senza deformarlo, in un quadrato 384×384 nero. */
    private fun inBande(immagine: Bitmap, viso: Face, margine: Float): Bitmap {
        val r = viso.boundingBox
        val zona = RectF(
            r.exactCenterX() - r.width() * margine / 2,
            r.exactCenterY() - r.height() * margine / 2,
            r.exactCenterX() + r.width() * margine / 2,
            r.exactCenterY() + r.height() * margine / 2,
        )
        zona.intersect(0f, 0f, immagine.width.toFloat(), immagine.height.toFloat())
        val scala = 384f / max(zona.width(), zona.height())
        val matrice = Matrix().apply {
            postTranslate(-zona.centerX(), -zona.centerY())
            postScale(scala, scala)
            postTranslate(192f, 192f)
        }
        val uscita = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
        Canvas(uscita).apply {
            drawColor(Color.BLACK)
            concat(matrice)
            clipRect(zona)
            drawBitmap(immagine, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return uscita
    }

    /** Di quanti gradi ruotare l'immagine perché gli occhi stiano in orizzontale. */
    private fun inclinazione(viso: Face): Float {
        val occhi = listOfNotNull(
            viso.getLandmark(FaceLandmark.LEFT_EYE)?.position,
            viso.getLandmark(FaceLandmark.RIGHT_EYE)?.position,
        ).sortedBy { it.x }
        if (occhi.size < 2) return 0f
        return -Math.toDegrees(atan2(occhi[1].y - occhi[0].y, occhi[1].x - occhi[0].x).toDouble()).toFloat()
    }

    /** Raddrizza il viso usando occhi, naso e bocca. Null se è troppo piccolo o coperto. */
    private fun allinea(immagine: Bitmap, viso: Face): Bitmap? {
        if (viso.boundingBox.width() < LATO_MINIMO) return null
        fun punto(tipo: Int) = viso.getLandmark(tipo)?.position?.let { Punto(it.x, it.y) }
        val occhi = listOfNotNull(punto(FaceLandmark.LEFT_EYE), punto(FaceLandmark.RIGHT_EYE)).sortedBy { it.x }
        val bocca = listOfNotNull(punto(FaceLandmark.MOUTH_LEFT), punto(FaceLandmark.MOUTH_RIGHT)).sortedBy { it.x }
        val naso = punto(FaceLandmark.NOSE_BASE)
        if (occhi.size < 2 || bocca.size < 2 || naso == null) return null
        val s = similitudine(occhi + naso + bocca, MODELLO_VISO)
        val matrice = Matrix().apply { setValues(floatArrayOf(s.a, -s.b, s.tx, s.b, s.a, s.ty, 0f, 0f, 1f)) }
        return ritaglia(immagine, matrice, 112)
    }

    /** Il gesto della persona più in vista e dove ha il naso. */
    private fun leggiCorpo(ingresso: InputImage, tempoMs: Long): Pair<String?, Punto?> {
        val corpo = Tasks.await(pose.process(ingresso))
        fun punto(tipo: Int) = corpo.getPoseLandmark(tipo)
            ?.takeIf { it.inFrameLikelihood > 0.7f }
            ?.let { Punto(it.position.x, it.position.y) }
        val naso = punto(PoseLandmark.NOSE)
        val gesto = movimenti.leggi(
            Corpo(
                naso,
                punto(PoseLandmark.LEFT_SHOULDER),
                punto(PoseLandmark.RIGHT_SHOULDER),
                punto(PoseLandmark.LEFT_WRIST),
                punto(PoseLandmark.RIGHT_WRIST),
            ),
            tempoMs,
        )
        return gesto to naso
    }

    override fun close() {
        visi.close()
        pose.close()
        modelli.close()
    }

    private companion object {
        const val INTERVALLO_MS = 300L
        const val INTERVALLO_ETA_MS = 2000L
        const val INTERVALLO_UMORE_MS = 1200L
        const val LATO_MINIMO = 64
    }
}
