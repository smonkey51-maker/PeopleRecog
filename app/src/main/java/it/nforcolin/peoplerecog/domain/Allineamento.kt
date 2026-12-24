package it.nforcolin.peoplerecog.domain

data class Punto(val x: Float, val y: Float)

/** Rotazione, scala e traslazione: x' = a·x − b·y + tx, y' = b·x + a·y + ty. */
data class Similitudine(val a: Float, val b: Float, val tx: Float, val ty: Float) {
    fun applica(p: Punto) = Punto(a * p.x - b * p.y + tx, b * p.x + a * p.y + ty)
}

/** Dove devono finire occhi, naso e angoli della bocca nel ritaglio 112×112 (da sinistra a destra). */
val MODELLO_VISO = listOf(
    Punto(38.2946f, 51.6963f),
    Punto(73.5318f, 51.5014f),
    Punto(56.0252f, 71.7366f),
    Punto(41.5493f, 92.3655f),
    Punto(70.7299f, 92.2041f),
)

/** La similitudine che, ai minimi quadrati, porta [da] sopra [a]. */
fun similitudine(da: List<Punto>, a: List<Punto>): Similitudine {
    require(da.size == a.size && da.size >= 2)
    val mx = da.map { it.x }.average().toFloat()
    val my = da.map { it.y }.average().toFloat()
    val nx = a.map { it.x }.average().toFloat()
    val ny = a.map { it.y }.average().toFloat()
    var diritto = 0f
    var incrociato = 0f
    var norma = 0f
    for (i in da.indices) {
        val x = da[i].x - mx
        val y = da[i].y - my
        val u = a[i].x - nx
        val v = a[i].y - ny
        diritto += x * u + y * v
        incrociato += x * v - y * u
        norma += x * x + y * y
    }
    val c = diritto / norma
    val s = incrociato / norma
    return Similitudine(c, s, nx - (c * mx - s * my), ny - (s * mx + c * my))
}
