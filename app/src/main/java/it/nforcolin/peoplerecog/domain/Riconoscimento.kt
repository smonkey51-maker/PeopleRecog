package it.nforcolin.peoplerecog.domain

import kotlin.math.sqrt

/** Sotto questa somiglianza il volto è di uno sconosciuto. SFace consiglia 0,363: qui si è un po' più severi. */
const val SOGLIA = 0.40f

class Persona(val nome: String, val impronte: List<FloatArray>)

fun coseno(a: FloatArray, b: FloatArray): Float {
    var prodotto = 0f
    var na = 0f
    var nb = 0f
    for (i in a.indices) {
        prodotto += a[i] * b[i]
        na += a[i] * a[i]
        nb += b[i] * b[i]
    }
    return if (na == 0f || nb == 0f) 0f else prodotto / sqrt(na * nb)
}

/** Il nome della persona più somigliante, o null. Conta la media delle tre impronte migliori. */
fun chiE(impronta: FloatArray, persone: List<Persona>, soglia: Float = SOGLIA): String? =
    persone
        .filter { it.impronte.isNotEmpty() }
        .map { p -> p.nome to p.impronte.map { coseno(impronta, it) }.sortedDescending().take(3).average() }
        .maxByOrNull { it.second }
        ?.takeIf { it.second >= soglia }
        ?.first
