package it.nforcolin.peoplerecog.update

import it.nforcolin.peoplerecog.ui.Rifiuti
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Versione(val build: Long, val indirizzo: String)

/**
 * Aggiornamento dall'app: cerca nell'ultima Release un APK più nuovo, lo scarica e lo passa
 * all'installatore di Android. Non si invia niente, si scarica e basta.
 */
object Aggiornamento {
    private const val ULTIMA = "https://api.github.com/repos/smonkey51-maker/PeopleRecog/releases/latest"

    /** Il numero di build sta nel nome del file: `PeopleRecog-12.apk` è la build 12. */
    fun buildDi(nome: String): Long? = Regex("""-(\d+)\.apk$""").find(nome)?.groupValues?.get(1)?.toLongOrNull()

    fun installata(contesto: Context): Long =
        contesto.packageManager.getPackageInfo(contesto.packageName, 0).longVersionCode

    private fun apri(indirizzo: String): HttpURLConnection {
        val c = URL(indirizzo).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        if (c.responseCode != 200) throw IOException("GitHub ${c.responseCode}")
        return c
    }

    fun cerca(installata: Long): Versione? {
        val assets = JSONObject(apri(ULTIMA).inputStream.use { it.readBytes().decodeToString() }).getJSONArray("assets")
        return (0 until assets.length()).map(assets::getJSONObject)
            .mapNotNull { a -> buildDi(a.getString("name"))?.let { Versione(it, a.getString("browser_download_url")) } }
            .filter { it.build > installata }
            .maxByOrNull { it.build }
    }

    /** Falso se in sottofondo l'app è stata riaperta nel frattempo: non si installa niente. */
    fun scaricaEInstalla(contesto: Context, versione: Versione, sottofondo: Boolean = false): Boolean {
        val c = apri(versione.indirizzo)
        val installatore = contesto.packageManager.packageInstaller
        val parametri = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        parametri.setAppPackageName(contesto.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            parametri.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installatore.createSession(parametri)
        try {
            installatore.openSession(id).use { sessione ->
                sessione.openWrite("aggiornamento.apk", 0, -1).use { uscita ->
                    c.inputStream.use { it.copyTo(uscita) }
                    sessione.fsync(uscita)
                }
                if (sottofondo && !AggiornaDaSola.ferma(contesto)) {
                    sessione.abandon()
                    return false
                }
                val esito = PendingIntent.getBroadcast(
                    contesto, id, Intent(contesto, EsitoInstallazione::class.java).putExtra(AggiornaDaSola.SOTTOFONDO, sottofondo),
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
                )
                sessione.commit(esito.intentSender)
            }
        } catch (e: IOException) {
            installatore.abandonSession(id)
            throw e
        }
        return true
    }
}

/** Riceve l'esito: chiede la conferma quando serve, o avvisa dell'errore. */
class EsitoInstallazione : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (AggiornaDaSola.gestisce(context, intent)) return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val conferma = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                conferma?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                Rifiuti.volte++
                Toast.makeText(context, "Aggiornamento non riuscito", Toast.LENGTH_LONG).show()
            }
        }
    }
}
