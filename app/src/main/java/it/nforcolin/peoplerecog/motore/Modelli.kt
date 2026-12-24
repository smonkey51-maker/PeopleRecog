package it.nforcolin.peoplerecog.motore

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import it.nforcolin.peoplerecog.domain.probabilita
import it.nforcolin.peoplerecog.domain.riordina
import it.nforcolin.peoplerecog.domain.senzaDisprezzo
import java.io.File
import java.nio.FloatBuffer

/** I modelli ONNX: impronta del viso, espressione (tre, di cui si fa la media) ed età. */
class Modelli(context: Context) : AutoCloseable {
    private val ambiente = OrtEnvironment.getEnvironment()
    private val volto = carica(context, "volto.onnx")
    private val umore = carica(context, "umore.onnx")
    private val umore2 = carica(context, "umore2.onnx")
    private val umore3 = carica(context, "umore3.onnx")
    private val eta = carica(context, "eta.onnx")

    /** ONNX legge da file: caricare decine di MB nella memoria di Java la esaurirebbe. */
    private fun carica(context: Context, nome: String): OrtSession {
        // La copia di un modello che non si usa più occuperebbe solo spazio.
        context.noBackupFilesDir.listFiles { f -> f.name.endsWith("-eta_fasce.onnx") }?.forEach { it.delete() }
        val versione = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val file = File(context.noBackupFilesDir, "$versione-$nome")
        if (!file.exists()) {
            context.noBackupFilesDir.listFiles { f -> f.name.endsWith("-$nome") }?.forEach { it.delete() }
            val provvisorio = File(file.path + ".tmp")
            context.assets.open(nome).use { dati -> provvisorio.outputStream().use { dati.copyTo(it) } }
            check(provvisorio.renameTo(file)) { "Non riesco a preparare $nome" }
        }
        return ambiente.createSession(file.path)
    }

    /** [viso] è il ritaglio allineato 112×112. */
    fun impronta(viso: Bitmap): FloatArray = esegui(volto, viso) { v, _ -> v }

    /** I due modelli leggeri: [allineato] 112×112 per il primo, [ritaglio] 224×224 per il secondo. */
    fun espressioneRapida(allineato: Bitmap, ritaglio: Bitmap): List<FloatArray> = listOf(
        probabilita(esegui(umore, allineato) { v, _ -> v / 127.5f - 1f }),
        senzaDisprezzo(esegui(umore2, ritaglio) { v, _ -> v / 255f }),
    )

    /** Il modello più pesante, sullo stesso [ritaglio] 224×224. */
    fun espressioneLenta(ritaglio: Bitmap): FloatArray =
        riordina(probabilita(esegui(umore3, ritaglio) { v, _ -> v / 127.5f - 1f }))

    /**
     * [viso] è il riquadro del volto con un po' di margine, in un quadrato 384×384 a bande nere. Il modello (MiVOLO)
     * accetta anche il corpo, che qui resta nero: la seconda metà dell'ingresso vale zero in partenza.
     */
    fun anni(viso: Bitmap): Float {
        val l = viso.width
        val a = viso.height
        val pixel = IntArray(l * a)
        viso.getPixels(pixel, 0, l, 0, 0, l, a)
        val dati = FloatArray(6 * l * a)
        for (canale in 0 until 3) {
            val nero = -MEDIE[canale] / SCARTI[canale]
            for (i in pixel.indices) {
                val v = (pixel[i] shr (16 - 8 * canale) and 0xFF) / 255f
                dati[canale * l * a + i] = (v - MEDIE[canale]) / SCARTI[canale]
                dati[(canale + 3) * l * a + i] = nero
            }
        }
        // Le prime due uscite sono il genere, che non si usa; la terza è l'età, centrata su 61 anni.
        return (lancia(eta, dati, longArrayOf(1, 6, a.toLong(), l.toLong()))[2] * 122f + 61f).coerceIn(0f, 100f)
    }

    private fun esegui(sessione: OrtSession, immagine: Bitmap, scala: (valore: Float, canale: Int) -> Float): FloatArray {
        val l = immagine.width
        val a = immagine.height
        val pixel = IntArray(l * a)
        immagine.getPixels(pixel, 0, l, 0, 0, l, a)
        val dati = FloatArray(3 * l * a)
        for (i in pixel.indices) {
            val p = pixel[i]
            dati[i] = scala((p shr 16 and 0xFF).toFloat(), 0)
            dati[l * a + i] = scala((p shr 8 and 0xFF).toFloat(), 1)
            dati[2 * l * a + i] = scala((p and 0xFF).toFloat(), 2)
        }
        return lancia(sessione, dati, longArrayOf(1, 3, a.toLong(), l.toLong()))
    }

    private fun lancia(sessione: OrtSession, dati: FloatArray, forma: LongArray): FloatArray {
        OnnxTensor.createTensor(ambiente, FloatBuffer.wrap(dati), forma).use { ingresso ->
            sessione.run(mapOf(sessione.inputNames.first() to ingresso)).use { uscite ->
                @Suppress("UNCHECKED_CAST")
                return (uscite[0].value as Array<FloatArray>)[0]
            }
        }
    }

    override fun close() {
        volto.close()
        umore.close()
        umore2.close()
        umore3.close()
        eta.close()
    }

    private companion object {
        val MEDIE = floatArrayOf(0.485f, 0.456f, 0.406f)
        val SCARTI = floatArrayOf(0.229f, 0.224f, 0.225f)
    }
}

/** Disegna la parte di [origine] scelta da [trasformazione] in un quadrato di lato [lato]. */
fun ritaglia(origine: Bitmap, trasformazione: Matrix, lato: Int): Bitmap {
    val uscita = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888)
    Canvas(uscita).drawBitmap(origine, trasformazione, Paint(Paint.FILTER_BITMAP_FLAG))
    return uscita
}
