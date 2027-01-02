package it.nforcolin.peoplerecog.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.nforcolin.peoplerecog.R
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.domain.Persona
import it.nforcolin.peoplerecog.motore.Volto
import kotlinx.coroutines.delay

private const val CAMPIONI = 15
private const val PAUSA_CAMPIONI_MS = 250L

/** Verde per chi si conosce, azzurro per chi no. */
internal val Conosciuto = Color(0xFF3DDC97)
internal val Nuovo = Color(0xFF8FD3FF)

private class Registrazione(val nome: String) {
    val impronte = mutableListOf<FloatArray>()
    var ultima = 0L
}

@Composable
fun Schermata(
    archivio: Archivio,
    /** Nelle prove al posto della fotocamera si mette un'immagine. */
    fotocamera: @Composable (Boolean, (List<Volto>) -> Unit) -> Unit = { frontale, ricevi -> Fotocamera(frontale, archivio, ricevi, Modifier.fillMaxSize()) },
) {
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

    // La fotocamera prende tutto lo schermo: il resto le sta sopra, e solo quando serve.
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        fotocamera(frontale, ::ricevi)
        SopraLaFotocamera(volti, frontale, maxWidth)
        // Due veli, sopra e sotto: i comandi si leggono anche puntando il cielo.
        Spacer(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(0f to Color(0x99000000), .16f to Color.Transparent, .68f to Color.Transparent, 1f to Color(0xCC000000)))
        })

        // In alto un avviso solo: chi vede, oppure che cosa fare.
        val noti = volti.count { it.riconosciuto }
        val avviso = when {
            registrazione != null -> null
            appena != null -> "Fatto: da ora riconosco $appena."
            archivio.persone.isEmpty() -> "Non conosco ancora nessuno. Inquadra una persona e tocca il tasto rotondo: poi la riconosco."
            volti.isEmpty() -> "Cerco un volto…"
            volti.size == 1 -> if (noti == 1) "Ti conosco" else "Volto nuovo"
            else -> "${volti.size} volti" + if (noti > 0) ", $noti ${if (noti == 1) "conosciuto" else "conosciuti"}" else ""
        }
        AnimatedContent(
            avviso, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp),
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "avviso",
        ) { testo ->
            if (testo != null) Row(
                Modifier.background(Color(0xB3000000), RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Spacer(Modifier.size(8.dp).background(if (noti > 0 || appena != null) Conosciuto else Nuovo, CircleShape))
                Text(testo, color = Color.White)
            }
        }

        // In basso i comandi, come in una fotocamera: il tasto rotondo registra, ai lati persone e giro.
        AnimatedContent(
            registrazione, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "comandi",
        ) { r ->
            if (r != null) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val avanzamento by animateFloatAsState(raccolti / CAMPIONI.toFloat(), tween(PAUSA_CAMPIONI_MS.toInt()), label = "raccolta")
                Text("Registro ${r.nome}: guarda la fotocamera e muovi piano la testa", color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                // Se l'anello è fermo si dice perché.
                Text(
                    when { volti.isEmpty() -> "Non vedo nessun volto: avvicinati"; volti.size > 1 -> "Vedo ${volti.size} persone: ne serve una sola"; else -> "Così va bene, resta lì" },
                    color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                )
                Otturatore("Annulla la registrazione", avanzamento) { registrazione = null }
                Text("Tocca per annullare", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TastoTondo(R.drawable.ic_persone, "Persone", archivio.persone.size.takeIf { it > 0 }) { mostraPersone = true }
                Otturatore("Aggiungi persona", null) { chiediNome = true }
                TastoTondo(R.drawable.ic_gira, "Gira fotocamera") { volti = emptyList(); frontale = !frontale }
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

/** Attorno a ogni viso quattro angoli da mirino, verdi se lo conosco, e sotto il cartellino con quello che so. */
@Composable
private fun SopraLaFotocamera(volti: List<Volto>, frontale: Boolean, larghezza: Dp) {
    // I bordi dell'immagine si accendono quando in scena c'è una persona registrata.
    val luce by animateFloatAsState(if (volti.any { it.riconosciuto }) 1f else 0f, tween(if (volti.any { it.riconosciuto }) 400 else 250), label = "luce")
    Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = luce }.bordiAccesi(Conosciuto, RoundedCornerShape(0.dp)))
    volti.forEach { v ->
        // La fotocamera frontale è specchiata nell'anteprima.
        val sinistra = if (frontale) 1f - v.riquadro.right else v.riquadro.left
        val colore = if (v.riconosciuto) Conosciuto else Nuovo
        Canvas(Modifier.fillMaxSize()) {
            val x = sinistra * size.width; val y = v.riquadro.top * size.height
            val w = v.riquadro.width() * size.width; val h = v.riquadro.height() * size.height
            val l = minOf(w, h) * .24f; val r = minOf(14.dp.toPx(), l)
            fun angolo(cx: Float, cy: Float, dx: Float, dy: Float) = Path().apply { moveTo(cx, cy + dy * l); lineTo(cx, cy + dy * r); quadraticTo(cx, cy, cx + dx * r, cy); lineTo(cx + dx * l, cy) }
            val segni = listOf(angolo(x, y, 1f, 1f), angolo(x + w, y, -1f, 1f), angolo(x, y + h, 1f, -1f), angolo(x + w, y + h, -1f, -1f))
            segni.forEach { drawPath(it, Color(0x66000000), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round)) }
            segni.forEach { drawPath(it, colore, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round)) }
        }
        // Il nome sta da solo sulla prima riga, grande; il resto sotto.
        val righe = listOf(v.testo.substringBefore(", "), v.testo.substringAfter(", ", "")).filter { it.isNotEmpty() }
        Column(
            Modifier
                // Sotto il viso, ma sempre tutto dentro l'immagine e sopra i comandi.
                .layout { misurabile, spazio ->
                    val p = misurabile.measure(spazio.copy(minWidth = 0, minHeight = 0))
                    layout(spazio.maxWidth, spazio.maxHeight) {
                        val x = ((sinistra + v.riquadro.width() / 2) * spazio.maxWidth).toInt() - p.width / 2
                        val y = (v.riquadro.bottom * spazio.maxHeight).toInt() + 10.dp.roundToPx()
                        p.place(
                            x.coerceIn(0, (spazio.maxWidth - p.width).coerceAtLeast(0)),
                            y.coerceIn(0, (spazio.maxHeight - p.height - 150.dp.roundToPx()).coerceAtLeast(0)),
                        )
                    }
                }
                .widthIn(max = larghezza * 0.6f)
                .background(Color(0xCC0B1118), RoundedCornerShape(14.dp))
                .border(1.dp, colore.copy(alpha = .7f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(righe.first(), color = Color.White, fontWeight = FontWeight.Bold)
            (righe.drop(1) + listOfNotNull(v.movimento)).forEach { Text(it, color = Color.White.copy(alpha = .88f), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** Il tasto rotondo della fotocamera. Con [avanzamento] l'anello si riempie mentre si registra. */
@Composable
private fun Otturatore(descrizione: String, avanzamento: Float?, tocca: () -> Unit) {
    Canvas(
        Modifier.size(84.dp).clip(CircleShape).clickable(role = Role.Button, onClick = tocca).semantics { contentDescription = descrizione },
    ) {
        val d = 1.dp.toPx()
        drawCircle(Color.White.copy(alpha = if (avanzamento == null) 1f else .35f), 39 * d, style = Stroke(4 * d))
        if (avanzamento == null) {
            drawCircle(Color.White, 32 * d)
            // Una persona col più.
            val c = Color(0xFF12202E)
            drawCircle(c, 6.5f * d, center + Offset(-3 * d, -7 * d))
            drawPath(Path().apply { moveTo(center.x - 16 * d, center.y + 13 * d); quadraticTo(center.x - 15 * d, center.y + 2 * d, center.x - 3 * d, center.y + 2 * d); quadraticTo(center.x + 9 * d, center.y + 2 * d, center.x + 10 * d, center.y + 13 * d); close() }, c)
            drawLine(c, center + Offset(9 * d, -6 * d), center + Offset(19 * d, -6 * d), 3 * d, StrokeCap.Round)
            drawLine(c, center + Offset(14 * d, -11 * d), center + Offset(14 * d, -1 * d), 3 * d, StrokeCap.Round)
        } else {
            drawArc(Conosciuto, -90f, 360f * avanzamento, false, center - Offset(39 * d, 39 * d), Size(78 * d, 78 * d), style = Stroke(6 * d, cap = StrokeCap.Round))
            drawRoundRect(Color(0xFFFF6B6B), center - Offset(13 * d, 13 * d), Size(26 * d, 26 * d), CornerRadius(6 * d))
        }
    }
}

@Composable
private fun TastoTondo(icona: Int, descrizione: String, numero: Int? = null, tocca: () -> Unit) {
    Box {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Color(0x99000000)).border(1.dp, Color.White.copy(alpha = .35f), CircleShape).clickable(role = Role.Button, onClick = tocca),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icona), descrizione, tint = Color.White) }
        if (numero != null) Text(
            "$numero", color = Color(0xFF06281A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopEnd).background(Conosciuto, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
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
                Text("Ancora nessuno. Chiudi e tocca il tasto rotondo.")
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
