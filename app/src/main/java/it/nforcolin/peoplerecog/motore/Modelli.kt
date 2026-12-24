package it.nforcolin.peoplerecog.motore

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import it.nforcolin.peoplerecog.domain.correggiEta
import it.nforcolin.peoplerecog.domain.etaDalleFasce
import it.nforcolin.peoplerecog.domain.probabilita
import it.nforcolin.peoplerecog.domain.riordina
import it.nforcolin.peoplerecog.domain.senzaDisprezzo
import java.io.File
import java.nio.FloatBuffer

/** I modelli ONNX: impronta del viso, espressione (tre) ed età (due), di cui si fa la media. */
class Modelli(context: Context) : AutoCloseable {
    private val ambiente = OrtEnvironment.getEnvironment()
    private val volto = carica(context, "volto.onnx")
    private val umore = carica(context, "umore.onnx")
    private val umore2 = carica(context, "umore2.onnx")
    private val umore3 = carica(context, "umore3.onnx")
    private val eta = carica(context, "eta.onnx")
    private val etaFasce = carica(context, "eta_fasce.onnx")

    /** ONNX legge da file: caricare decine di MB nella memoria di Java la esaurirebbe. */
    private fun carica(context: Context, nome: String): OrtSession {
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
     * [ritaglio] è il viso raddrizzato con un po' di margine, 224×224. I due modelli sono addestrati su
     * raccolte diverse e sbagliano in modi diversi: la media regge meglio di ciascuno sui visi nuovi.
     */
    fun anni(ritaglio: Bitmap): Float {
        val numero = esegui(eta, ritaglio) { v, canale -> (v / 255f - MEDIE[canale]) / SCARTI[canale] }[0]
        val fasce = esegui(etaFasce, ritaglio) { v, _ -> v / 127.5f - 1f }
        return correggiEta((numero.coerceIn(0f, 100f) + etaDalleFasce(fasce)) / 2f)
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
        val forma = longArrayOf(1, 3, a.toLong(), l.toLong())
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
        etaFasce.close()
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
