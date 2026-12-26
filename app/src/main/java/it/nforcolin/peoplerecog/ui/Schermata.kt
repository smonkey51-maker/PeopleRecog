package it.nforcolin.peoplerecog.ui

import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Volto

private const val CAMPIONI = 15
private const val PAUSA_CAMPIONI_MS = 250L

private class Registrazione(val nome: String) {
    val impronte = mutableListOf<FloatArray>()
    var ultima = 0L
}

@Composable
fun Schermata(archivio: Archivio) {
    var frontale by rememberSaveable { mutableStateOf(false) }
    var volti by remember { mutableStateOf(emptyList<Volto>()) }
    var registrazione by remember { mutableStateOf<Registrazione?>(null) }
    var raccolti by remember { mutableStateOf(0) }
    var chiediNome by remember { mutableStateOf(false) }
    var mostraPersone by remember { mutableStateOf(false) }

    fun ricevi(nuovi: List<Volto>) {
        volti = nuovi
        val r = registrazione ?: return
        // Si raccoglie solo con un volto in scena, per non mescolare due persone.
        val impronta = nuovi.singleOrNull()?.impronta ?: return
        val ora = System.currentTimeMillis()
        if (ora - r.ultima < PAUSA_CAMPIONI_MS || r.impronte.lastOrNull() === impronta) return
        r.ultima = ora
        r.impronte.add(impronta)
        raccolti = r.impronte.size
        if (raccolti >= CAMPIONI) {
            archivio.salva(Persona(r.nome, r.impronte.toList()))
            registrazione = null
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            Fotocamera(frontale, archivio, ::ricevi, Modifier.fillMaxSize())
            val larghezza = maxWidth
            val altezza = maxHeight
            volti.forEach { v ->
                // La fotocamera frontale è specchiata nell'anteprima.
                val sinistra = if (frontale) 1f - v.riquadro.right else v.riquadro.left
                Canvas(Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(sinistra * size.width, v.riquadro.top * size.height),
                        size = Size(v.riquadro.width() * size.width, v.riquadro.height() * size.height),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        style = Stroke(2.dp.toPx()),
                    )
                }
                Text(
                    text = listOfNotNull(v.testo, v.movimento).joinToString("\n"),
                    color = Color.White,
                    modifier = Modifier
                        .offset(
                            x = larghezza * sinistra.coerceIn(0f, 0.45f),
                            y = altezza * v.riquadro.bottom.coerceIn(0f, 0.88f) + 4.dp,
                        )
                        .widthIn(max = larghezza * 0.55f)
                        .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                )
            }
        }
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            // Tra i tre tasti e la registrazione si passa in dissolvenza.
            AnimatedContent(registrazione, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "comandi") { r ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (r != null) {
                        val avanzamento by animateFloatAsState(raccolti / CAMPIONI.toFloat(), tween(PAUSA_CAMPIONI_MS.toInt()), label = "raccolta")
                        Text("Registro ${r.nome}: guarda la fotocamera e muovi piano la testa", color = Color.White)
                        LinearProgressIndicator(progress = { avanzamento })
                        OutlinedButton(onClick = { registrazione = null }) { Text("Annulla") }
                    } else {
                        Button(onClick = { chiediNome = true }) { Text("Aggiungi persona") }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = {
                                volti = emptyList()
                                frontale = !frontale
                            }) { Text("Gira fotocamera") }
                            OutlinedButton(onClick = { mostraPersone = true }) { Text("Persone") }
                        }
                    }
                }
            }
        }
    }

    if (chiediNome) {
        DialogoNome(
            annulla = { chiediNome = false },
            conferma = { nome ->
                chiediNome = false
                raccolti = 0
                registrazione = Registrazione(nome)
            },
        )
    }
    if (mostraPersone) DialogoPersone(archivio) { mostraPersone = false }
}

@Composable
private fun DialogoNome(annulla: () -> Unit, conferma: (String) -> Unit) {
    var nome by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = annulla,
        title = { Text("Chi è?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                Text("Registra solo chi è d'accordo. Inquadra una persona alla volta.")
            }
        },
        confirmButton = { TextButton(enabled = nome.isNotBlank(), onClick = { conferma(nome.trim()) }) { Text("Registra") } },
        dismissButton = { TextButton(onClick = annulla) { Text("Annulla") } },
    )
}

@Composable
private fun DialogoPersone(archivio: Archivio, chiudi: () -> Unit) {
    var persone by remember { mutableStateOf(archivio.persone) }
    AlertDialog(
        onDismissRequest = chiudi,
        title = { Text("Persone registrate") },
        text = {
            if (persone.isEmpty()) {
                Text("Nessuna persona registrata.")
            } else {
                LazyColumn {
                    items(persone, key = { it.nome }) { p ->
                        Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.nome, Modifier.weight(1f))
                            TextButton(onClick = {
                                archivio.cancella(p.nome)
                                persone = archivio.persone
                            }) { Text("Cancella") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = chiudi) { Text("Chiudi") } },
    )
}
