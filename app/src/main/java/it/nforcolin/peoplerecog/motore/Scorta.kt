package it.nforcolin.peoplerecog.motore

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Un modello, a una revisione fissa: [impronta] è lo SHA-256 del file. */
data class Modello(val nome: String, val byte: Long, val impronta: String, val indirizzo: String)

/**
 * I modelli non stanno nell'APK: si scaricano una volta sola e gli aggiornamenti dell'app non li toccano.
 * Un file col nome definitivo è già stato controllato; se cambia l'impronta cambia il nome e si riscarica.
 */
object Scorta {
    val MODELLI = listOf(
        Modello(
            "volto.onnx", 38_696_353, "0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79",
            "https://huggingface.co/opencv/face_recognition_sface/resolve/3d7082438a6e4551e840c9b2bb60b71e8da4b524/face_recognition_sface_2021dec.onnx",
        ),
        Modello(
            "umore.onnx", 4_791_892, "4f61307602fc089ce20488a31d4e4614e3c9753a7d6c41578c854858b183e1a9",
            "https://huggingface.co/opencv/facial_expression_recognition/resolve/b473270576eabddaacffd08adb4bed27b3fc54e6/" +
                "facial_expression_recognition_mobilefacenet_2022july.onnx",
        ),
        Modello(
            "umore2.onnx", 16_050_276, "ffc8192eeb97fdd8137175c165abd237dff165dd0e6250ae5f7c80e3fe228bc0",
            "https://huggingface.co/GlucoseDao/face-expression-emotiefflib/resolve/c3fab53fdaa083258050431b00507d651c447658/face_expression.onnx",
        ),
        Modello(
            "umore3.onnx", 87_485_840, "539b7b281d5fa35315c0cd0e54f2d1d5434c9bddfcf824488f355ae1dd1921c3",
            "https://huggingface.co/Xenova/facial_emotions_image_detection/resolve/e039a363ab5d9e1b82eb08b3af90b4648cb8f696/onnx/model_quantized.onnx",
        ),
        Modello(
            "eta.onnx", 57_871_837, "c9442deec6b1fe5f9784958aa771cfb9d9ce49414ba428e02c049564424b5938",
            "https://raw.githubusercontent.com/smonkey51-maker/PeopleRecog/405858e457693affb8c289583dc01f63a4ede84b/modelli/eta.onnx",
        ),
    )

    fun file(contesto: Context, nome: String): File = file(contesto, MODELLI.first { it.nome == nome })

    fun file(contesto: Context, m: Modello) = File(contesto.noBackupFilesDir, "${m.impronta.take(12)}-${m.nome}")

    fun pronta(contesto: Context) = MODELLI.all { file(contesto, it).exists() }

    /** Quanti byte restano da scaricare. */
    fun mancano(contesto: Context): Long =
        MODELLI.filter { !file(contesto, it).exists() }.sumOf { it.byte - parziale(contesto, it).length().coerceAtMost(it.byte) }

    /** Le versioni prima di questa copiavano i modelli dall'APK: se la copia è buona si tiene, senza riscaricarla. */
    fun adotta(contesto: Context) {
        for (m in MODELLI) {
            val definitivo = file(contesto, m)
            if (definitivo.exists()) continue
            contesto.noBackupFilesDir.listFiles { f -> f.name.endsWith("-${m.nome}") && f.length() == m.byte }
                ?.firstOrNull { impronta(it) == m.impronta }
                ?.renameTo(definitivo)
        }
        // Ciò che resta con quel genere di nome è di una versione passata e occupa solo spazio.
        val buoni = MODELLI.flatMap { listOf(file(contesto, it), parziale(contesto, it)) }.map { it.name }
        contesto.noBackupFilesDir
            .listFiles { f -> (f.name.endsWith(".onnx") || f.name.endsWith(".onnx.tmp")) && f.name !in buoni }
            ?.forEach { it.delete() }
    }

    /** Scarica quello che manca, riprendendo da dove era arrivata. [suByte] riceve i byte che restano. */
    fun scarica(contesto: Context, suByte: (Long) -> Unit) {
        for (m in MODELLI) {
            val definitivo = file(contesto, m)
            if (definitivo.exists()) continue
            val provvisorio = parziale(contesto, m)
            if (provvisorio.length() < m.byte) scarica(m, provvisorio) { suByte(mancano(contesto)) }
            if (impronta(provvisorio) != m.impronta) {
                provvisorio.delete()
                throw IOException("${m.nome} è arrivato rovinato")
            }
            if (!provvisorio.renameTo(definitivo)) throw IOException("Non riesco a salvare ${m.nome}")
        }
    }

    private fun parziale(contesto: Context, m: Modello) = File(file(contesto, m).path + ".tmp")

    private fun scarica(m: Modello, dove: File, suPasso: () -> Unit) {
        val fatti = dove.length()
        val c = URL(m.indirizzo).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        if (fatti > 0) c.setRequestProperty("Range", "bytes=$fatti-")
        try {
            val riprende = c.responseCode == HttpURLConnection.HTTP_PARTIAL
            if (!riprende && c.responseCode != HttpURLConnection.HTTP_OK) throw IOException("${m.nome}: risposta ${c.responseCode}")
            c.inputStream.use { dati ->
                FileOutputStream(dove, riprende).use { uscita ->
                    val pezzo = ByteArray(256 * 1024)
                    var daDire = 0L
                    while (true) {
                        val n = dati.read(pezzo)
                        if (n < 0) break
                        uscita.write(pezzo, 0, n)
                        daDire += n
                        if (daDire >= 1_000_000) {
                            daDire = 0
                            suPasso()
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        // La rete si è interrotta senza errore: il pezzo resta e il prossimo tentativo riprende da lì.
        if (dove.length() < m.byte) throw IOException("${m.nome}: scaricato a metà")
    }

    private fun impronta(file: File): String {
        val somma = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { dati ->
            val pezzo = ByteArray(256 * 1024)
            while (true) {
                val n = dati.read(pezzo)
                if (n < 0) break
                somma.update(pezzo, 0, n)
            }
        }
        return somma.digest().joinToString("") { "%02x".format(it) }
    }
}
