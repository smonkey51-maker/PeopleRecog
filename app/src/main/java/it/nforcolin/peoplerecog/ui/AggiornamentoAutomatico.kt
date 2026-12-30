package it.nforcolin.peoplerecog.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import it.nforcolin.peoplerecog.update.Aggiornamento
import it.nforcolin.peoplerecog.update.Versione
import it.nforcolin.peoplerecog.update.aConsumo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * All'apertura, se c'è una build nuova la scarica e la installa da sola, dicendolo; sulla rete mobile prima chiede. Ci prova una volta
 * per build: se l'installazione viene annullata, poi propone il tasto invece di insistere.
 */
@Composable
fun AggiornamentoAutomatico() {
    val contesto = LocalContext.current
    val ambito = rememberCoroutineScope()
    val memoria = remember { contesto.getSharedPreferences("auto_aggiornamento", Context.MODE_PRIVATE) }
    var nuova by remember { mutableStateOf<Versione?>(null) }
    var consentito by remember { mutableStateOf(contesto.packageManager.canRequestPackageInstalls()) }
    var inCorso by remember { mutableStateOf(false) }
    var fallito by remember { mutableStateOf(false) }
    var chiuso by remember { mutableStateOf(false) }
    // Si torna dalle Impostazioni di Android con il permesso appena dato.
    val ciclo = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(ciclo) {
        val osservatore = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) consentito = contesto.packageManager.canRequestPackageInstalls()
        }
        ciclo.addObserver(osservatore)
        onDispose { ciclo.removeObserver(osservatore) }
    }
    LaunchedEffect(Unit) {
        nuova = withContext(Dispatchers.IO) {
            runCatching { Aggiornamento.cerca(Aggiornamento.installata(contesto)) }.getOrNull()
        }
    }
    val versione = nuova ?: return

    fun avvia() {
        if (inCorso) return
        inCorso = true
        fallito = false
        chiuso = false
        ambito.launch {
            val applicazione = contesto.applicationContext
            withContext(Dispatchers.IO) { runCatching { Aggiornamento.scaricaEInstalla(applicazione, versione) } }
                .onSuccess { memoria.edit().putLong("tentata", versione.build).apply() }
                .onFailure { fallito = true; inCorso = false }
        }
    }

    LaunchedEffect(versione, consentito) {
        if (consentito && !aConsumo(contesto) && memoria.getLong("tentata", 0) < versione.build) avvia()
    }

    if (chiuso) return
    AlertDialog(
        onDismissRequest = { if (!inCorso) chiuso = true },
        title = { Text(if (inCorso) "Sto aggiornando PeopleRecog" else "Nuova versione di PeopleRecog") },
        text = {
            Text(
                when {
                    inCorso -> "Scarico e installo la build ${versione.build}. L’app si chiuderà da sola: la riapri dall’icona."
                    fallito -> "Aggiornamento non riuscito: controlla la connessione."
                    !consentito -> "Per aggiornarsi da sola, PeopleRecog ha bisogno del permesso di installare app. Si dà una volta sola."
                    aConsumo(contesto) -> "La build ${versione.build} è disponibile. Sei sulla rete mobile: aggiorna ora o aspetta il Wi-Fi."
                    else -> "La build ${versione.build} è pronta da installare."
                },
            )
        },
        confirmButton = {
            if (!inCorso) TextButton({
                if (consentito) {
                    avvia()
                } else {
                    contesto.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contesto.packageName}")),
                    )
                }
            }) { Text(if (consentito) "Aggiorna ora" else "Consenti") }
        },
        dismissButton = { TextButton({ chiuso = true }) { Text(if (inCorso) "Nascondi" else "Più tardi") } },
    )
}
