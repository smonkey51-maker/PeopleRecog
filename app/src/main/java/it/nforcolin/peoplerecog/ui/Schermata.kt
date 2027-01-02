package it.nforcolin.peoplerecog.ui

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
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
    var appena by remember { mutableStateOf<String?>(null) }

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
            appena = r.nome
        }
    }
    LaunchedEffect(appena) { if (appena != null) { delay(6_000); appena = null } }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            Fotocamera(frontale, archivio, ::ricevi, Modifier.fillMaxSize())
            Text(
                "PeopleRecog", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                    .background(Color(0x99000000), CircleShape).padding(horizontal = 16.dp, vertical = 6.dp),
            )
            // Sta sull'immagine: sotto, su uno schermo piccolo, spingerebbe fuori i tasti.
            val avviso = appena?.let { "Fatto: da ora riconosco $it." }
                ?: if (archivio.persone.isEmpty()) "Non conosco ancora nessuno. Aggiungi una persona: poi la riconosco quando la inquadri." else null
            if (avviso != null && registrazione == null) Text(
                avviso, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            )
            // I bordi dell'immagine si accendono quando in scena c'è una persona registrata.
            val luce by animateFloatAsState(if (volti.any { it.riconosciuto }) 1f else 0f, tween(if (volti.any { it.riconosciuto }) 400 else 250), label = "luce")
            Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = luce }.bordiAccesi(Color(0xFF3DDC97), RoundedCornerShape(0.dp)))
            val larghezza = maxWidth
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
                        // Sotto il viso, ma sempre tutta dentro l'immagine.
                        .layout { misurabile, spazio ->
                            val p = misurabile.measure(spazio.copy(minWidth = 0, minHeight = 0))
                            layout(spazio.maxWidth, spazio.maxHeight) {
                                val x = (sinistra * spazio.maxWidth).toInt()
                                val y = (v.riquadro.bottom * spazio.maxHeight).toInt() + 4.dp.roundToPx()
                                p.place(
                                    x.coerceIn(0, (spazio.maxWidth - p.width).coerceAtLeast(0)),
                                    y.coerceIn(0, (spazio.maxHeight - p.height).coerceAtLeast(0)),
                                )
                            }
                        }
                        .widthIn(max = larghezza * 0.55f)
                        .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            // Tra i tre tasti e la registrazione si passa in dissolvenza.
            AnimatedContent(registrazione, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "comandi") { r ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (r != null) {
                        val avanzamento by animateFloatAsState(raccolti / CAMPIONI.toFloat(), tween(PAUSA_CAMPIONI_MS.toInt()), label = "raccolta")
                        Text("Registro ${r.nome}: guarda la fotocamera e muovi piano la testa", color = Color.White, textAlign = TextAlign.Center)
                        LinearProgressIndicator(progress = { avanzamento })
                        // Se la barra è ferma si dice perché.
                        Text(
                            when { volti.isEmpty() -> "Non vedo nessun volto: avvicinati"; volti.size > 1 -> "Vedo ${volti.size} persone: ne serve una sola"; else -> "Così va bene, resta lì" },
                            color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
                        )
                        OutlinedButton(onClick = { registrazione = null }) { Text("Annulla") }
                    } else {
                        Button(onClick = { chiediNome = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Aggiungi persona") }
                        // Alti uguali anche quando un nome va a capo.
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                volti = emptyList()
                                frontale = !frontale
                            }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Gira fotocamera", textAlign = TextAlign.Center) }
                            OutlinedButton(onClick = { mostraPersone = true }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Persone") }
                        }
                    }
                }
            }
        }
    }

    if (chiediNome) {
        DialogoNome(
            esistenti = archivio.persone.map { it.nome },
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
private fun DialogoNome(esistenti: List<String>, annulla: () -> Unit, conferma: (String) -> Unit) {
    var nome by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = annulla,
        title = { Text("Chi è?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                if (nome.trim() in esistenti) Text("${nome.trim()} c'è già: la registrazione nuova prende il posto di quella vecchia.")
                Text("Registra solo chi è d'accordo. Dopo «Registra» inquadra solo questa persona.")
            }
        },
        confirmButton = { TextButton(enabled = nome.isNotBlank(), onClick = { conferma(nome.trim()) }) { Text("Registra") } },
        dismissButton = { TextButton(onClick = annulla) { Text("Annulla") } },
    )
}

@Composable
private fun DialogoPersone(archivio: Archivio, chiudi: () -> Unit) {
    var persone by remember { mutableStateOf(archivio.persone) }
    // Una registrazione cancellata non si recupera: serve un secondo tocco.
    var daTogliere by remember { mutableStateOf<String?>(null) }
    var daRinominare by remember { mutableStateOf<String?>(null) }
    daRinominare?.let { prima ->
        var nome by rememberSaveable(prima) { mutableStateOf(prima) }
        val occupato = nome.trim() != prima && persone.any { it.nome == nome.trim() }
        AlertDialog(
            onDismissRequest = { daRinominare = null },
            title = { Text("Correggi il nome") },
            text = {
                OutlinedTextField(
                    value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true, isError = occupato,
                    supportingText = if (occupato) { { Text("Questo nome è già di un'altra persona.") } } else null,
                )
            },
            confirmButton = {
                TextButton(enabled = nome.isNotBlank() && !occupato, onClick = {
                    archivio.rinomina(prima, nome.trim())
                    persone = archivio.persone
                    daRinominare = null
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { daRinominare = null }) { Text("Annulla") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = chiudi,
        title = { Text("Persone registrate") },
        text = {
            if (persone.isEmpty()) {
                Text("Ancora nessuno. Chiudi e tocca «Aggiungi persona».")
            } else {
                LazyColumn {
                    items(persone, key = { it.nome }) { p ->
                        Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.nome, Modifier.weight(1f))
                            if (daTogliere != p.nome) TextButton(onClick = { daRinominare = p.nome }) { Text("Modifica") }
                            TextButton(onClick = {
                                if (daTogliere == p.nome) {
                                    archivio.cancella(p.nome)
                                    persone = archivio.persone
                                    daTogliere = null
                                } else daTogliere = p.nome
                            }) { Text(if (daTogliere == p.nome) "Sì, cancella" else "Cancella") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = chiudi) { Text("Chiudi") } },
    )
}
