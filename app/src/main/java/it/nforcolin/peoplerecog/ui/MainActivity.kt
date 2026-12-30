package it.nforcolin.peoplerecog.ui

import androidx.compose.ui.graphics.Color
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.update.Sottofondo

// Fondo nero, superfici antracite e pulsanti bianchi, come nelle altre app.
private val Colori = darkColorScheme(
    primary = Color(0xFFF2F3F5), onPrimary = Color(0xFF101114),
    background = Color.Black, surface = Color.Black, onSurface = Color(0xFFF2F3F5), onSurfaceVariant = Color(0xFFA8ACB6),
    surfaceContainerHigh = Color(0xFF17181C), surfaceContainerHighest = Color(0xFF24262D),
    secondaryContainer = Color(0xFF2B2D34), onSecondaryContainer = Color.White, outline = Color(0xFF8A8F99),
)

class MainActivity : ComponentActivity() {
    private var concesso by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val archivio = Archivio(applicationContext)
        Sottofondo.pianifica(this)
        setContent {
            MaterialTheme(colorScheme = Colori) {
                Surface(Modifier.fillMaxSize()) { ConPermesso(concesso) { ConModelli { Schermata(archivio) } } }
                AggiornamentoAutomatico()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Riletto a ogni ritorno: il permesso si può dare anche dalle impostazioni del telefono.
        concesso = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        Sottofondo.chiedi(this)
    }
}

@Composable
private fun ConPermesso(concesso: Boolean, contenuto: @Composable () -> Unit) {
    val context = LocalContext.current
    // La risposta arriva col ritorno in primo piano, che rilegge il permesso.
    val richiesta = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) richiesta.launch(Manifest.permission.CAMERA)
    }

    if (concesso) {
        contenuto()
    } else {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Per riconoscere le persone serve la fotocamera. Le immagini restano sul telefono.")
            Button(onClick = { richiesta.launch(Manifest.permission.CAMERA) }) { Text("Consenti") }
            Text("Se non succede nulla, attiva il permesso dalle impostazioni del telefono.")
        }
    }
}
