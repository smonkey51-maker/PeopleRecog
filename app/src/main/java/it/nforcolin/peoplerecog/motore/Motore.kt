package it.nforcolin.peoplerecog.motore

import android.content.Context
import android.graphics.Bitmap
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
import it.nforcolin.peoplerecog.domain.probabilita
import it.nforcolin.peoplerecog.domain.similitudine
import kotlin.math.abs
import kotlin.math.max

/** [riquadro] è in frazioni dell'immagine (0..1). [impronta] serve a registrare la persona. */
data class Volto(val id: Int, val riquadro: RectF, val testo: String, val movimento: String?, val impronta: FloatArray?)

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

    private class Inseguito(val traccia: Traccia = Traccia(), var ultimaLettura: Long = 0, var ultimaEta: Long = 0, var impronta: FloatArray? = null)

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
                    inseguito.traccia.let { frase(it.nome, it.anni, it.umore) }
                } else {
                    "Avvicinati e guarda la fotocamera"
                },
                movimento = movimento?.takeIf { naso != null && r.contains(naso.x.toInt(), naso.y.toInt()) },
                impronta = inseguito.impronta?.takeIf { abs(viso.headEulerAngleY) < 30 },
            )
        }
    }

    private fun leggiViso(immagine: Bitmap, viso: Face, persone: List<Persona>, inseguito: Inseguito, tempoMs: Long) {
        val allineato = allinea(immagine, viso) ?: return
        val impronta = modelli.impronta(allineato)
        // Il modello dell'età è molto più pesante degli altri: si interroga più di rado.
        val anni = if (inseguito.impronta == null || tempoMs - inseguito.ultimaEta >= INTERVALLO_ETA_MS) {
            inseguito.ultimaEta = tempoMs
            val r = viso.boundingBox
            val scala = 224f / (max(r.width(), r.height()) * 1.3f)
            val largo = Matrix().apply {
                setScale(scala, scala)
                postTranslate(112f - r.exactCenterX() * scala, 112f - r.exactCenterY() * scala)
            }
            modelli.anni(ritaglia(immagine, largo, 224))
        } else {
            null
        }
        inseguito.impronta = impronta
        inseguito.traccia.aggiungi(anni, probabilita(modelli.espressione(allineato)), chiE(impronta, persone))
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
        const val LATO_MINIMO = 80
    }
}
