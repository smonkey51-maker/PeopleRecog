package it.nforcolin.peoplerecog.domain

import kotlin.math.exp

/** Nell'ordine delle uscite del modello. */
enum class Umore(val parola: String) {
    RABBIA("arrabbiato"),
    DISGUSTO("disgustato"),
    PAURA("spaventato"),
    FELICITA("felice"),
    NEUTRO("tranquillo"),
    TRISTEZZA("triste"),
    SORPRESA("sorpreso"),
}

fun probabilita(uscite: FloatArray): FloatArray {
    val massimo = uscite.max()
    val e = uscite.map { exp(it - massimo) }
    val somma = e.sum()
    return FloatArray(uscite.size) { e[it] / somma }
}

/**
 * Da probabilità in ordine rabbia, disprezzo, disgusto, paura, felicità, neutro, tristezza, sorpresa
 * (poi altri valori) all'ordine di [Umore]: il disprezzo, che qui non si mostra, si toglie.
 */
fun senzaDisprezzo(uscite: FloatArray): FloatArray {
    val scelte = intArrayOf(0, 2, 3, 4, 5, 6, 7).map { uscite[it] }
    val somma = scelte.sum().coerceAtLeast(1e-6f)
    return FloatArray(scelte.size) { scelte[it] / somma }
}

/** Da tristezza, disgusto, rabbia, neutro, paura, sorpresa, felicità all'ordine di [Umore]. */
fun riordina(uscite: FloatArray): FloatArray {
    val posto = intArrayOf(2, 1, 4, 6, 3, 0, 5)
    return FloatArray(posto.size) { uscite[posto[it]] }
}

/** Media delle probabilità dei modelli: a pesi uguali, nelle prove, sbaglia meno di ciascuno. */
fun media(letture: List<FloatArray>): FloatArray =
    FloatArray(letture.first().size) { i -> letture.map { it[i] }.average().toFloat() }
