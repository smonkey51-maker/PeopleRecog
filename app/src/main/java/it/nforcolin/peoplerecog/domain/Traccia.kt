package it.nforcolin.peoplerecog.domain

/** Ricorda le ultime letture di un volto inseguito, così nome, età e umore non saltellano. */
class Traccia(private val memoriaEta: Int = 7, private val memoriaUmore: Int = 5, private val memoriaNomi: Int = 7) {
    private val eta = ArrayDeque<Float>()
    private val umori = ArrayDeque<FloatArray>()
    private val nomi = ArrayDeque<String?>()

    fun aggiungi(anni: Float?, probUmore: FloatArray, nome: String?) {
        anni?.let { eta.aggiungi(it, memoriaEta) }
        umori.aggiungi(probUmore, memoriaUmore)
        nomi.aggiungi(nome, memoriaNomi)
    }

    private fun <T> ArrayDeque<T>.aggiungi(valore: T, massimo: Int) {
        addLast(valore)
        while (size > massimo) removeFirst()
    }

    val anni: Int get() = eta.sorted()[eta.size / 2].toInt()

    val umore: Umore
        get() = Umore.entries.maxBy { u -> umori.sumOf { it[u.ordinal].toDouble() } }

    /** Probabilità media dell'umore scelto, da 0 a 1. */
    val sicurezza: Float get() = umori.map { it[umore.ordinal] }.average().toFloat()

    /** La lettura più frequente, sconosciuto compreso. */
    val nome: String? get() = nomi.groupingBy { it }.eachCount().maxBy { it.value }.key
}

fun frase(nome: String?, anni: Int, umore: Umore, sicurezza: Float): String {
    // Le soglie vengono da una prova su foto con l'espressione nota: sotto 0,5 il modello sbaglia quasi sempre.
    val espressione = when {
        sicurezza < 0.5f -> "espressione incerta"
        sicurezza < 0.65f -> "forse ${umore.parola}"
        else -> umore.parola
    }
    return "${nome?.let { "Questo è $it" } ?: "Sconosciuto"}, circa $anni anni, $espressione"
}
