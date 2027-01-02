package it.nforcolin.peoplerecog.data

import android.content.Context
import android.util.AtomicFile
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.widget.WidgetMirino
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Le persone registrate, in un file privato dell'app. */
class Archivio(private val context: Context, nomeFile: String = "persone.json") {
    private val file = AtomicFile(File(context.filesDir, nomeFile))

    @Volatile
    var persone: List<Persona> = leggi()
        private set

    /** Registrando di nuovo lo stesso nome si sostituiscono le impronte. */
    @Synchronized
    fun salva(persona: Persona) = scrivi(persone.filter { it.nome != persona.nome } + persona)

    @Synchronized
    fun cancella(nome: String) = scrivi(persone.filter { it.nome != nome })

    /** Falso se il nome nuovo è già di un'altra persona. */
    @Synchronized
    fun rinomina(prima: String, dopo: String): Boolean {
        if (prima == dopo) return true
        if (dopo.isBlank() || persone.any { it.nome == dopo }) return false
        scrivi(persone.map { if (it.nome == prima) Persona(dopo, it.impronte) else it })
        return true
    }

    private fun scrivi(nuove: List<Persona>) {
        val json = JSONArray(
            nuove.map { p ->
                JSONObject().put("nome", p.nome)
                    .put("impronte", JSONArray(p.impronte.map { i -> JSONArray(i.map { it.toDouble() }) }))
            },
        )
        val uscita = file.startWrite()
        try {
            uscita.write(json.toString().toByteArray())
            file.finishWrite(uscita)
        } catch (e: java.io.IOException) {
            file.failWrite(uscita)
            throw e
        }
        persone = nuove
        WidgetMirino.aggiorna(context)
    }

    private fun leggi(): List<Persona> {
        if (!file.baseFile.exists()) return emptyList()
        val json = JSONArray(String(file.readFully()))
        return List(json.length()) { n ->
            val p = json.getJSONObject(n)
            val impronte = p.getJSONArray("impronte")
            Persona(
                p.getString("nome"),
                List(impronte.length()) { i ->
                    val v = impronte.getJSONArray(i)
                    FloatArray(v.length()) { v.getDouble(it).toFloat() }
                },
            )
        }
    }
}
