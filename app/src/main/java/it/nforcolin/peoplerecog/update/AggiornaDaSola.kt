package it.nforcolin.peoplerecog.update

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.util.Log
import kotlin.concurrent.thread

/**
 * Tiene aggiornata l'app senza che nessuno la apra: ogni ora cerca la build nuova, avvisa con
 * una notifica e, se Android lo concede senza conferme, la installa. Con l'app in uso aspetta. Se non
 * riesce restano la notifica e la finestra all'apertura.
 */
object AggiornaDaSola {
    /** Segna le installazioni partite da qui: il loro esito non deve mostrare niente. */
    const val SOTTOFONDO = "sottofondo"
    private const val LAVORO = 1_917_001
    private const val ORA = 3_600_000L

    @Volatile private var visibili = 0
    private var segue = false

    private fun memoria(ctx: Context) = ctx.getSharedPreferences("aggiorna_da_sola", Context.MODE_PRIVATE)

    /** Da chiamare all'avvio dell'attività: mette in programma il controllo e segue quando l'app è in uso. */
    fun avvia(attivita: Activity) {
        // Un aggiornamento che non si programma non deve mai impedire all'app di aprirsi.
        runCatching { programma(attivita.applicationContext) }.onFailure { Log.w("AggiornaDaSola", it) }
        AvvisoVersione.chiedi(attivita)
        if (segue) return
        segue = true
        attivita.application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { visibili++ }
            override fun onActivityStopped(a: Activity) {
                visibili = (visibili - 1).coerceAtLeast(0)
                memoria(a).edit().putLong("uscita", System.currentTimeMillis()).apply()
            }
            override fun onActivityCreated(a: Activity, stato: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, stato: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
    }

    // Il lavoro è uno solo e ha un numero tutto suo, lontano da quelli di WorkManager.
    @SuppressLint("SpecifyJobSchedulerIdRange")
    fun programma(ctx: Context) {
        val lavori = ctx.getSystemService(JobScheduler::class.java)
        // Rimetterlo in programma a ogni apertura farebbe ripartire il conto da capo.
        if (lavori.getPendingJob(LAVORO)?.intervalMillis == ORA) return
        lavori.schedule(
            JobInfo.Builder(LAVORO, ComponentName(ctx, ControlloVersioni::class.java))
                .setPeriodic(ORA)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build(),
        )
    }

    /** L'app è ferma da mezz'ora: sostituirla adesso non interrompe niente. */
    internal fun ferma(visibile: Boolean, uscita: Long, adesso: Long) = !visibile && (adesso - uscita > ORA / 2 || adesso < uscita)

    /** Una build che Android ha rifiutato si riprova dopo un giorno, per non riscaricarla ogni volta. */
    internal fun daProvare(build: Long, rifiutata: Long, quando: Long, adesso: Long) = build != rifiutata || adesso - quando > 24 * ORA || adesso < quando

    fun ferma(ctx: Context) = ferma(visibili > 0, memoria(ctx).getLong("uscita", 0), System.currentTimeMillis())

    /** Cerca e installa. Gira fuori dal thread principale; restituisce cosa è successo, per il registro. */
    internal fun controlla(ctx: Context): String {
        val nuova = Aggiornamento.cerca(Aggiornamento.installata(ctx)) ?: return "già all'ultima build"
        val build = nuova.build
        // Ad app aperta basta la finestra.
        if (visibili == 0) AvvisoVersione.pronta(ctx, build)
        // Prima di Android 12 ogni installazione chiede conferma: resta la finestra all'apertura.
        if (Build.VERSION.SDK_INT < 31) return "serve la conferma"
        if (!ctx.packageManager.canRequestPackageInstalls()) return "manca il permesso di installare"
        if (!ferma(ctx)) return "app in uso"
        // I modelli pesano: si scarica solo senza consumare i dati del telefono.
        if (ctx.getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered) return "aspetta il Wi-Fi"
        val m = memoria(ctx)
        if (!daProvare(build, m.getLong("rifiutata", 0), m.getLong("quando", 0), System.currentTimeMillis())) return "build $build già rifiutata"
        // Si segna prima: se Android chiude l'app a metà, non si riprova subito. Riuscendo non serve più.
        m.edit().putLong("rifiutata", build).putLong("quando", System.currentTimeMillis()).commit()
        AvvisoVersione.consegnata(ctx, build)
        try {
            if (!Aggiornamento.scaricaEInstalla(ctx, nuova, sottofondo = true)) {
                m.edit().remove("rifiutata").remove("quando").apply()
                return "app riaperta"
            }
        } catch (e: Exception) {
            // La rete è caduta: al prossimo controllo si riprova.
            m.edit().remove("rifiutata").remove("quando").apply()
            throw e
        }
        return "build $build consegnata ad Android"
    }

    /** Se l'esito è di un'installazione in sottofondo lo gestisce in silenzio e risponde vero. */
    fun gestisce(ctx: Context, intent: Intent): Boolean {
        if (!intent.getBooleanExtra(SOTTOFONDO, false)) return false
        val stato = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        Log.i("AggiornaDaSola", "esito $stato ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()}")
        if (stato != PackageInstaller.STATUS_SUCCESS) AvvisoVersione.consegnata(ctx, 0)
        // Android vorrebbe una conferma: la chiederà la finestra, quando l'app si apre.
        if (stato == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            runCatching { ctx.packageManager.packageInstaller.abandonSession(intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)) }
        }
        return true
    }
}

@SuppressLint("SpecifyJobSchedulerIdRange")
class ControlloVersioni : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        thread(name = "controllo-versioni") {
            val esito = runCatching { AggiornaDaSola.controlla(applicationContext) }.getOrElse { it.javaClass.simpleName }
            Log.i("AggiornaDaSola", esito)
            jobFinished(p, false)
        }
        return true
    }

    override fun onStopJob(p: JobParameters) = false
}

/** Appena aggiornata, l'app si rimette in programma anche se non viene aperta. */
class DopoAggiornamento : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching { AggiornaDaSola.programma(ctx.applicationContext) }.onFailure { Log.w("AggiornaDaSola", it) }
        runCatching { AvvisoVersione.aggiornata(ctx) }.onFailure { Log.w("AggiornaDaSola", it) }
    }
}
