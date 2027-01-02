package it.nforcolin.peoplerecog.ui

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.nforcolin.peoplerecog.motore.Scorta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

private enum class Fase { PREPARA, CHIEDE, SCARICA, ERRORE, PRONTA }

/** Mostra [contenuto] quando i modelli ci sono; al primo avvio li scarica, una volta sola. */
@Composable
fun ConModelli(contenuto: @Composable () -> Unit) {
    val contesto = LocalContext.current.applicationContext
    var fase by remember { mutableStateOf(if (Scorta.pronta(contesto)) Fase.PRONTA else Fase.PREPARA) }
    var restano by remember { mutableLongStateOf(0L) }
    var tentativo by remember { mutableIntStateOf(0) }
    if (fase == Fase.PRONTA) return contenuto()

    LaunchedEffect(tentativo) {
        withContext(Dispatchers.IO) {
            if (tentativo == 0) Scorta.adotta(contesto)
            restano = Scorta.mancano(contesto)
            fase = when {
                Scorta.pronta(contesto) -> Fase.PRONTA
                // Con la rete mobile decide chi usa l'app; il tasto aumenta il tentativo e si parte.
                tentativo == 0 && aConsumo(contesto) -> Fase.CHIEDE
                else -> Fase.SCARICA
            }
            if (fase != Fase.SCARICA) return@withContext
            fase = try {
                Scorta.scarica(contesto) {
                    ensureActive()
                    restano = it
                }
                Fase.PRONTA
            } catch (_: IOException) {
                Fase.ERRORE
            }
        }
    }

    val totale = Scorta.MODELLI.sumOf { it.byte }
    val mega = (restano + 999_999) / 1_000_000
    SfondoMirini()
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when (fase) {
                Fase.ERRORE -> "Download interrotto"
                Fase.CHIEDE -> "Mancano i modelli"
                else -> "Preparo il riconoscimento"
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            when (fase) {
                Fase.CHIEDE -> "Per riconoscere i volti servono $mega MB, da scaricare una volta sola. Ora sei sulla rete mobile."
                Fase.SCARICA -> "Mancano $mega MB. Si scaricano una volta sola."
                Fase.ERRORE -> "Controlla la connessione e lo spazio libero: si riprende da dove era arrivato."
                else -> "Un momento…"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        when (fase) {
            Fase.SCARICA -> LinearProgressIndicator({ 1f - restano / totale.toFloat() }, Modifier.fillMaxWidth())
            Fase.CHIEDE, Fase.ERRORE -> Button({ tentativo++ }, Modifier.heightIn(min = 48.dp)) {
                Text(if (fase == Fase.ERRORE) "Riprova" else "Scarica ora")
            }
            else -> Unit
        }
    }
}

/** Vero sulla rete mobile e su ogni rete segnata "a consumo". */
private fun aConsumo(ctx: Context): Boolean = ctx.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
