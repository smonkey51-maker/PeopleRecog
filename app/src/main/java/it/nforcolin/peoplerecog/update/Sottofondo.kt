package it.nforcolin.peoplerecog.update

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Ogni ora, anche ad app chiusa ma solo con una rete non a consumo (Wi-Fi), cerca la build nuova e la installa da sola.
 * Se Android non lo permette (prima di Android 12, o manca il consenso) avvisa una volta per build.
 */
object Sottofondo {
    private const val CANALE = "aggiornamenti"

    fun pianifica(ctx: Context) {
        val richiesta = PeriodicWorkRequestBuilder<Controllo>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("aggiornamenti-in-sottofondo", ExistingPeriodicWorkPolicy.UPDATE, richiesta)
    }

    /**
     * Da chiamare in `onResume`: chiede una volta sola di poter avvisare e poi di non essere limitata in
     * background. Una finestra per volta: chiusa la prima, `onResume` torna e arriva la seconda.
     */
    @SuppressLint("BatteryLife")
    fun chiedi(activity: Activity) {
        if (!(activity.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)) return
        val memoria = activity.getSharedPreferences("sottofondo", Context.MODE_PRIVATE)
        if (!permesso(activity) && !memoria.getBoolean("notifiche", false)) {
            memoria.edit().putBoolean("notifiche", true).apply()
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 71)
            return
        }
        if (memoria.getBoolean("batteria", false)) return
        if (activity.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(activity.packageName)) return
        memoria.edit().putBoolean("batteria", true).apply()
        runCatching {
            activity.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${activity.packageName}")),
            )
        }
    }

    fun permesso(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun inPrimoPiano(): Boolean = ActivityManager.RunningAppProcessInfo()
        .also { ActivityManager.getMyMemoryState(it) }
        .importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    /** Android vuole una conferma e l'app è chiusa: la si chiede con una notifica. */
    fun chiediConferma(ctx: Context, conferma: Intent) {
        avvisa(ctx, 72, "Aggiornamento di PeopleRecog pronto", "Tocca per confermare l'installazione.", conferma)
    }

    fun avvisa(ctx: Context, id: Int, titolo: String, testo: String, apri: Intent): Boolean {
        if (!permesso(ctx)) return false
        val gestore = ctx.getSystemService(NotificationManager::class.java)
        gestore.createNotificationChannel(NotificationChannel(CANALE, "Aggiornamenti dell’app", NotificationManager.IMPORTANCE_DEFAULT))
        val tocco = PendingIntent.getActivity(ctx, id, apri, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val avviso = Notification.Builder(ctx, CANALE).setSmallIcon(it.nforcolin.peoplerecog.R.drawable.icona)
            .setContentTitle(titolo).setContentText(testo).setContentIntent(tocco).setAutoCancel(true).build()
        return runCatching { gestore.notify(id, avviso) }.isSuccess
    }

    class Controllo(ctx: Context, parametri: WorkerParameters) : CoroutineWorker(ctx, parametri) {
        override suspend fun doWork(): Result {
            val ctx = applicationContext
            val nuova = runCatching { Aggiornamento.cerca(Aggiornamento.installata(ctx)) }.getOrNull() ?: return Result.success()
            val build = nuova.build
            val memoria = ctx.getSharedPreferences("auto_aggiornamento", Context.MODE_PRIVATE)
            if (installaDaSola(ctx, build) {
                    Aggiornamento.scaricaEInstalla(ctx, nuova)
                }
            ) return Result.success()
            if (memoria.getLong("avvisata", 0) >= build) return Result.success()
            val apri = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: return Result.success()
            if (avvisa(ctx, 73, "Nuova versione di PeopleRecog", "Build $build disponibile: apri l’app per aggiornare.", apri)) {
                memoria.edit().putLong("avvisata", build).apply()
            }
            return Result.success()
        }
    }

    /** Scarica e installa in silenzio, una volta per build. Mai con l'app sullo schermo: installando si chiude. */
    private fun installaDaSola(ctx: Context, build: Long, installa: () -> Unit): Boolean {
        if (Build.VERSION.SDK_INT < 31 || !ctx.packageManager.canRequestPackageInstalls()) return false
        if (inPrimoPiano()) return true
        val memoria = ctx.getSharedPreferences("auto_aggiornamento", Context.MODE_PRIVATE)
        if (memoria.getLong("tentata", 0) >= build) return false
        return runCatching {
            installa()
            memoria.edit().putLong("tentata", build).apply()
        }.isSuccess
    }
}

/** Vero sulla rete mobile e su ogni rete segnata "a consumo". */
fun aConsumo(ctx: Context): Boolean = ctx.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

/** Dopo l'installazione Android chiude l'app: questa notifica dice che è fatta e la riapre. */
class DopoAggiornamento : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Sottofondo.pianifica(context)
        val apri = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        val versione = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        Sottofondo.avvisa(context, 77, "PeopleRecog è aggiornata", "Versione $versione installata. Tocca per aprire.", apri)
    }
}
