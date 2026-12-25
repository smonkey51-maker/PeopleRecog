package it.nforcolin.peoplerecog.ui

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import it.nforcolin.peoplerecog.data.Archivio

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val archivio = Archivio(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { ConPermesso { Schermata(archivio) } }
                AggiornamentoAutomatico()
            }
        }
    }
}

@Composable
private fun ConPermesso(contenuto: @Composable () -> Unit) {
    val context = LocalContext.current
    var concesso by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val richiesta = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concesso = it }
    LaunchedEffect(Unit) { if (!concesso) richiesta.launch(Manifest.permission.CAMERA) }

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
