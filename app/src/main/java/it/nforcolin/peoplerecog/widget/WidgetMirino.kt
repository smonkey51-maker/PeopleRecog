package it.nforcolin.peoplerecog.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import it.nforcolin.peoplerecog.R
import it.nforcolin.peoplerecog.data.Archivio
import it.nforcolin.peoplerecog.ui.MainActivity

/** Il mirino in home: un tocco e si inquadra. Dice quante persone si conoscono, mai chi sono. */
class WidgetMirino : AppWidgetProvider() {
    override fun onUpdate(context: Context, gestore: AppWidgetManager, ids: IntArray) = mostra(context, gestore, ids)
    override fun onAppWidgetOptionsChanged(context: Context, gestore: AppWidgetManager, id: Int, opzioni: Bundle) = mostra(context, gestore, intArrayOf(id))

    companion object {
        /** Da chiamare quando cambiano i dati: senza widget in home non fa niente. */
        fun aggiorna(ctx: Context) {
            val gestore = AppWidgetManager.getInstance(ctx) ?: return
            mostra(ctx, gestore, gestore.getAppWidgetIds(ComponentName(ctx, WidgetMirino::class.java)))
        }

        private fun mostra(ctx: Context, gestore: AppWidgetManager, ids: IntArray) = ids.forEach {
            gestore.updateAppWidget(it, vista(ctx, Archivio(ctx).persone.size, gestore.getAppWidgetOptions(it).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)))
        }

        fun vista(ctx: Context, persone: Int, alto: Int = 0) = RemoteViews(ctx.packageName, R.layout.widget).apply {
            setTextViewText(R.id.sopra, when (persone) { 0 -> "Ancora nessuna persona"; 1 -> "1 persona conosciuta"; else -> "$persone persone conosciute" })
            setTextViewText(R.id.grande, if (persone == 0) "Aggiungi la prima" else "Chi ho davanti?")
            setTextViewText(R.id.sotto, "Tocca e inquadra")
            // Se è basso l'ultima riga non ci sta; se è alto può andare a capo. Zero: misura sconosciuta.
            if (alto in 1 until (76 * ctx.resources.configuration.fontScale).toInt()) setViewVisibility(R.id.sotto, View.GONE)
            if (alto >= 120) setInt(R.id.sotto, "setMaxLines", 3)
            setOnClickPendingIntent(
                R.id.radice,
                PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }
    }
}
