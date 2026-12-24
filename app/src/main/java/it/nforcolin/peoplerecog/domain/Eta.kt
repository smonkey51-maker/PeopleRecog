package it.nforcolin.peoplerecog.domain

/** L'età centrale di ogni fascia del modello: 0-2, 3-9, 10-19 … 60-69, oltre 70. */
private val CENTRI = floatArrayOf(1f, 6f, 15f, 25f, 35f, 45f, 55f, 65f, 75f)

/** La media delle fasce pesata con le loro probabilità: dà un'età continua. */
fun etaDalleFasce(uscite: FloatArray): Float =
    probabilita(uscite).foldIndexed(0f) { i, somma, p -> somma + p * CENTRI[i] }
