package it.nforcolin.peoplerecog.ui

import it.nforcolin.peoplerecog.update.Aggiornamento
import it.nforcolin.peoplerecog.update.Versione
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.UnknownHostException

private const val RIPROVA = "Qualcosa è andato storto. Riprova."

/** Quante volte Android non ha installato (o si è annullato): la finestra smette di aspettare. */
internal object Rifiuti {
    var volte by mutableIntStateOf(0)
}

/** Cosa dire quando la ricerca o lo scaricamento non riescono. */
internal fun spiega(e: Throwable): String = when (e) {
    is UnknownHostException -> "Manca la connessione."
    else -> RIPROVA
}

/**
 * La finestra «C’è una versione nuova», uguale in tutte le app: si sceglie «Aggiorna» e resta solo la
 * barra, finché Android installa. `installa` scarica e consegna l'APK; gira fuori dal thread principale.
 */
@Composable
fun PropostaAggiornamento(build: Long, onChiudi: () -> Unit, installa: (Context) -> Unit) {
    val ctx = LocalContext.current
    val ambito = rememberCoroutineScope()
    var inCorso by remember { mutableStateOf(false) }
    var errore by remember { mutableStateOf<String?>(null) }
    val prima = remember { Rifiuti.volte }
    LaunchedEffect(Rifiuti.volte) {
        if (Rifiuti.volte > prima) {
            inCorso = false
            errore = RIPROVA
        }
    }
    AlertDialog(
        onDismissRequest = { if (!inCorso) onChiudi() },
        title = { Text("C’è una versione nuova") },
        text = {
            if (inCorso) LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text(errore ?: "La build $build si installa da sola. L’app si chiude: poi riaprila.")
        },
        confirmButton = {
            if (!inCorso) TextButton({
                if (!ctx.packageManager.canRequestPackageInstalls()) {
                    errore = "Prima consenti a PeopleRecog di installare app, poi torna qui."
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
                } else {
                    inCorso = true
                    errore = null
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { installa(ctx.applicationContext) } }
                            .onFailure { errore = spiega(it); inCorso = false }
                    }
                }
            }) { Text("Aggiorna") }
        },
        dismissButton = { if (!inCorso) TextButton(onChiudi) { Text("Più tardi") } },
    )
}

/** All'apertura cerca una build nuova e la propone. Senza rete non disturba. */
@Composable
fun AggiornamentoAllAvvio() {
    val ctx = LocalContext.current
    var nuova by remember { mutableStateOf<Versione?>(null) }
    LaunchedEffect(Unit) {
        nuova = withContext(Dispatchers.IO) { runCatching { Aggiornamento.cerca(Aggiornamento.installata(ctx)) }.getOrNull() }
    }
    nuova?.let { n -> PropostaAggiornamento(n.build, { nuova = null }) { Aggiornamento.scaricaEInstalla(it, n) } }
}
