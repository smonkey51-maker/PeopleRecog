package it.nforcolin.peoplerecog

import it.nforcolin.peoplerecog.domain.Corpo
import it.nforcolin.peoplerecog.domain.MODELLO_VISO
import it.nforcolin.peoplerecog.domain.Movimenti
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.domain.Punto
import it.nforcolin.peoplerecog.domain.Similitudine
import it.nforcolin.peoplerecog.domain.Traccia
import it.nforcolin.peoplerecog.domain.Umore
import it.nforcolin.peoplerecog.domain.chiE
import it.nforcolin.peoplerecog.domain.etaDalleFasce
import it.nforcolin.peoplerecog.domain.correggiEta
import it.nforcolin.peoplerecog.domain.media
import it.nforcolin.peoplerecog.domain.riordina
import it.nforcolin.peoplerecog.domain.senzaDisprezzo
import it.nforcolin.peoplerecog.domain.frase
import it.nforcolin.peoplerecog.domain.probabilita
import it.nforcolin.peoplerecog.domain.similitudine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DominioTest {
    @Test
    fun allineamentoRitrovaLaTrasformazione() {
        val nota = Similitudine(1.8f, 0.6f, 40f, -15f)
        val trovata = similitudine(MODELLO_VISO, MODELLO_VISO.map(nota::applica))
        assertEquals(nota.a, trovata.a, 0.001f)
        assertEquals(nota.b, trovata.b, 0.001f)
        assertEquals(nota.tx, trovata.tx, 0.01f)
        assertEquals(nota.ty, trovata.ty, 0.01f)
    }

    @Test
    fun riconosceSoloChiSomigliaAbbastanza() {
        val persone = listOf(
            Persona("Marco", listOf(floatArrayOf(1f, 0f, 0f))),
            Persona("Anna", listOf(floatArrayOf(0f, 1f, 0f))),
        )
        assertEquals("Marco", chiE(floatArrayOf(0.9f, 0.2f, 0f), persone))
        assertNull(chiE(floatArrayOf(0f, 0f, 1f), persone))
        assertNull(chiE(floatArrayOf(1f, 0f, 0f), emptyList()))
    }

    @Test
    fun laTracciaNonSaltella() {
        val traccia = Traccia()
        val felice = probabilita(floatArrayOf(0f, 0f, 0f, 9f, 0f, 0f, 0f))
        val triste = probabilita(floatArrayOf(0f, 0f, 0f, 0f, 0f, 2f, 0f))
        traccia.aggiungi(30f, felice, "Marco")
        traccia.aggiungi(31f, felice, "Marco")
        traccia.aggiungi(55f, triste, null)
        assertEquals("Questo è Marco, circa 31 anni, felice", frase(traccia.nome, traccia.anni, traccia.umore, traccia.sicurezza))
        assertEquals("Sconosciuto, circa 40 anni, arrabbiato", frase(null, 40, Umore.RABBIA, 0.9f))
        assertEquals("Sconosciuto, circa 40 anni, forse triste", frase(null, 40, Umore.TRISTEZZA, 0.55f))
        assertEquals("Sconosciuto, circa 40 anni, espressione incerta", frase(null, 40, Umore.PAURA, 0.3f))
    }

    @Test
    fun etaDalleFasce() {
        assertEquals(35f, etaDalleFasce(floatArrayOf(0f, 0f, 0f, 0f, 30f, 0f, 0f, 0f, 0f)), 0.01f)
        assertEquals(30f, etaDalleFasce(floatArrayOf(0f, 0f, 0f, 30f, 30f, 0f, 0f, 0f, 0f)), 0.01f)
    }

    @Test
    fun umoreDaPiuModelli() {
        // Felicità e un po' di disprezzo, che va tolto.
        val secondo = senzaDisprezzo(floatArrayOf(0f, 0.5f, 0f, 0f, 0.5f, 0f, 0f, 0f, 0.9f, 0.1f))
        assertEquals(1f, secondo[Umore.FELICITA.ordinal], 0.001f)
        val terzo = riordina(floatArrayOf(0f, 0f, 1f, 0f, 0f, 0f, 0f))
        assertEquals(1f, terzo[Umore.RABBIA.ordinal], 0.001f)
        assertEquals(0.5f, media(listOf(secondo, terzo))[Umore.RABBIA.ordinal], 0.001f)
    }

    @Test
    fun correzioneSoloPerLeEtaAlte() {
        assertEquals(34f, correggiEta(34f), 0.001f)
        assertEquals(75f, correggiEta(66.67f), 0.01f)
    }

    private fun corpo(polsoA: Punto?, polsoB: Punto? = null) =
        Corpo(Punto(100f, 100f), Punto(60f, 160f), Punto(140f, 160f), polsoA, polsoB)

    @Test
    fun gesti() {
        val m = Movimenti()
        assertNull(m.leggi(corpo(Punto(50f, 300f)), 0))
        assertEquals("mano alzata", m.leggi(corpo(Punto(50f, 50f)), 100))
        assertEquals("braccia alzate", m.leggi(corpo(Punto(50f, 50f), Punto(150f, 50f)), 200))
    }

    @Test
    fun saluto() {
        val m = Movimenti()
        val esiti = listOf(40f, 70f, 40f, 70f, 40f).mapIndexed { i, x -> m.leggi(corpo(Punto(x, 50f)), i * 200L) }
        assertEquals("sta salutando", esiti.last())
    }
}
