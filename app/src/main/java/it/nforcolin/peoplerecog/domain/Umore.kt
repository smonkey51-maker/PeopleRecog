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
 * Media dei due modelli. [primo] sono uscite grezze nell'ordine di [Umore]; [secondo] sono probabilità
 * in ordine rabbia, disprezzo, disgusto, paura, felicità, neutro, tristezza, sorpresa (poi altri valori).
 * Il disprezzo, che qui non si mostra, si toglie e il resto si riporta a 1.
 */
fun fondiUmore(primo: FloatArray, secondo: FloatArray): FloatArray {
    val a = probabilita(primo)
    val b = intArrayOf(0, 2, 3, 4, 5, 6, 7).map { secondo[it] }
    val somma = b.sum().coerceAtLeast(1e-6f)
    return FloatArray(a.size) { (a[it] + b[it] / somma) / 2 }
}
