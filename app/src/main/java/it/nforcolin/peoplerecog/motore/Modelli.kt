package it.nforcolin.peoplerecog.motore

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import java.nio.FloatBuffer

/** I tre modelli ONNX: impronta del viso, espressione, età. */
class Modelli(context: Context) : AutoCloseable {
    private val ambiente = OrtEnvironment.getEnvironment()
    private val volto = carica(context, "volto.onnx")
    private val umore = carica(context, "umore.onnx")
    private val eta = carica(context, "eta.onnx")

    private fun carica(context: Context, nome: String): OrtSession =
        ambiente.createSession(context.assets.open(nome).use { it.readBytes() })

    /** [viso] è il ritaglio allineato 112×112. */
    fun impronta(viso: Bitmap): FloatArray = esegui(volto, viso) { it }

    /** Uscite grezze, una per espressione. */
    fun espressione(viso: Bitmap): FloatArray = esegui(umore, viso) { it / 127.5f - 1f }

    /** [ritaglio] è il viso con margine, 96×96. Il terzo valore del modello è l'età divisa per 100. */
    fun anni(ritaglio: Bitmap): Float = esegui(eta, ritaglio) { it }[2] * 100f

    private fun esegui(sessione: OrtSession, immagine: Bitmap, scala: (Float) -> Float): FloatArray {
        val l = immagine.width
        val a = immagine.height
        val pixel = IntArray(l * a)
        immagine.getPixels(pixel, 0, l, 0, 0, l, a)
        val dati = FloatArray(3 * l * a)
        for (i in pixel.indices) {
            val p = pixel[i]
            dati[i] = scala((p shr 16 and 0xFF).toFloat())
            dati[l * a + i] = scala((p shr 8 and 0xFF).toFloat())
            dati[2 * l * a + i] = scala((p and 0xFF).toFloat())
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
        eta.close()
    }
}

/** Disegna la parte di [origine] scelta da [trasformazione] in un quadrato di lato [lato]. */
fun ritaglia(origine: Bitmap, trasformazione: Matrix, lato: Int): Bitmap {
    val uscita = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888)
    Canvas(uscita).drawBitmap(origine, trasformazione, Paint(Paint.FILTER_BITMAP_FLAG))
    return uscita
}
