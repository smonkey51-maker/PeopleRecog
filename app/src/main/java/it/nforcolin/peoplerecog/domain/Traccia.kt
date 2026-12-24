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

    /** La lettura più frequente, sconosciuto compreso. */
    val nome: String? get() = nomi.groupingBy { it }.eachCount().maxBy { it.value }.key
}

fun frase(nome: String?, anni: Int, umore: Umore): String =
    "${nome?.let { "Questo è $it" } ?: "Sconosciuto"}, circa $anni anni, ${umore.parola}"
