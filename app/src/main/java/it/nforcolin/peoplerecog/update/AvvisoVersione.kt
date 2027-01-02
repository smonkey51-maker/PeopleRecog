package it.nforcolin.peoplerecog.update

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import it.nforcolin.peoplerecog.R

/** La notifica di Android quando una versione nuova è pronta, e quella di quando si è installata da sola. */
object AvvisoVersione {
    internal const val NUMERO = 1_917_100
    private const val CANALE = "aggiornamenti"

    private fun memoria(ctx: Context) = ctx.getSharedPreferences("aggiorna_da_sola", Context.MODE_PRIVATE)
    private fun notifiche(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
    private fun permesso(ctx: Context) = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Il permesso si chiede una volta sola, e solo a chi lascia che l'app si aggiorni da sé. */
    fun chiedi(attivita: Activity) {
        if (Build.VERSION.SDK_INT < 33 || permesso(attivita) || !attivita.packageManager.canRequestPackageInstalls()) return
        val m = memoria(attivita)
        if (m.getBoolean("permesso_chiesto", false)) return
        m.edit().putBoolean("permesso_chiesto", true).apply()
        attivita.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 917)
    }

    /** Una volta per versione: chi scarta la notifica non la rivede fino alla build dopo. */
    fun pronta(ctx: Context, build: Long) {
        val m = memoria(ctx)
        if (m.getLong("avvisata", 0) == build || !permesso(ctx)) return
        mostra(ctx, "${nome(ctx)}: aggiornamento pronto", "C’è una versione nuova. Tocca per installarla.")
        m.edit().putLong("avvisata", build).apply()
    }

    /** La build è stata consegnata ad Android senza conferme: se riesce, lo si dice ad app aggiornata. */
    internal fun consegnata(ctx: Context, build: Long) = memoria(ctx).edit().putLong("consegnata", build).commit()

    /** Dopo ogni installazione «pronta» non vale più; se l'app ha fatto tutto da sola lo racconta. */
    internal fun aggiornata(ctx: Context, installata: Long = installata(ctx)) {
        notifiche(ctx).cancel(NUMERO)
        val m = memoria(ctx)
        val daSola = m.getLong("consegnata", 0) == installata
        m.edit().remove("consegnata").apply()
        if (daSola && permesso(ctx)) mostra(ctx, "${nome(ctx)} aggiornata", "La versione nuova è già installata.")
    }

    private fun installata(ctx: Context): Long = ctx.packageManager.getPackageInfo(ctx.packageName, 0).let {
        if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong()
    }

    private fun nome(ctx: Context) = ctx.applicationInfo.loadLabel(ctx.packageManager).toString()

    private fun mostra(ctx: Context, titolo: String, testo: String) {
        val n = notifiche(ctx)
        n.createNotificationChannel(NotificationChannel(CANALE, "Aggiornamenti", NotificationManager.IMPORTANCE_DEFAULT))
        // L'app riparte da capo: all'apertura cerca la versione e mostra la finestra con «Aggiorna».
        val apri = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ?.let { PendingIntent.getActivity(ctx, NUMERO, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val icona = ctx.packageManager.getApplicationIcon(ctx.applicationInfo)
        val grande = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        icona.setBounds(0, 0, 192, 192)
        icona.draw(Canvas(grande))
        n.notify(
            NUMERO,
            Notification.Builder(ctx, CANALE).setSmallIcon(R.drawable.ic_persone).setLargeIcon(grande).setContentTitle(titolo).setContentText(testo)
                .setContentIntent(apri).setAutoCancel(true).build(),
        )
    }
}
