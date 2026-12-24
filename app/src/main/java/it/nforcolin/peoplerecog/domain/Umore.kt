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
