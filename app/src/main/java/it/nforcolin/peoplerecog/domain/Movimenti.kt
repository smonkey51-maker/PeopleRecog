package it.nforcolin.peoplerecog.domain

import kotlin.math.abs

/** Punti del corpo nell'immagine (y cresce verso il basso). Null se il punto non si vede bene. */
data class Corpo(
    val naso: Punto?,
    val spallaA: Punto?,
    val spallaB: Punto?,
    val polsoA: Punto?,
    val polsoB: Punto?,
)

/** Riconosce pochi gesti; il saluto richiede di ricordare come si è mosso il polso. */
class Movimenti(private val finestraMs: Long = 1500) {
    private val polsi = ArrayDeque<Pair<Long, Float>>()

    fun leggi(c: Corpo, tempoMs: Long): String? {
        val naso = c.naso
        val spalle = if (c.spallaA != null && c.spallaB != null) abs(c.spallaA.x - c.spallaB.x) else null
        // Una mano è alzata quando il polso sta un po' sopra le spalle.
        val soglia = if (c.spallaA != null && c.spallaB != null && spalle != null) {
            minOf(c.spallaA.y, c.spallaB.y) - spalle * 0.15f
        } else {
            naso?.y
        }
        val alzati = listOfNotNull(c.polsoA, c.polsoB).filter { soglia != null && it.y < soglia }

        if (alzati.size == 1) polsi.addLast(tempoMs to alzati[0].x) else polsi.clear()
        while (polsi.isNotEmpty() && tempoMs - polsi.first().first > finestraMs) polsi.removeFirst()

        return when {
            alzati.size == 2 -> "braccia alzate"
            alzati.size == 1 && spalle != null && inversioni(polsi.map { it.second }, spalle * 0.15f) >= 2 -> "sta salutando"
            alzati.size == 1 -> "mano alzata"
            else -> null
        }
    }

    /** Quante volte il movimento cambia verso, ignorando i tremolii più piccoli di [minimo]. */
    private fun inversioni(x: List<Float>, minimo: Float): Int {
        var riferimento = x.firstOrNull() ?: return 0
        var verso = 0
        var cambi = 0
        for (v in x) {
            val d = v - riferimento
            if (verso == 0) {
                if (abs(d) >= minimo) {
                    verso = if (d > 0) 1 else -1
                    riferimento = v
                }
            } else if (d * verso > 0) {
                riferimento = v
            } else if (abs(d) >= minimo) {
                verso = -verso
                cambi++
                riferimento = v
            }
        }
        return cambi
    }
}
