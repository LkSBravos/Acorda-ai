package app.acordaai

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

/** Widget da tela inicial. */
class WidgetAcorda : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = Widget.atualizar(ctx)
}

object Widget {
    private var ultimo = 0L

    /** Redesenha o widget (no máximo a cada 3 s durante a viagem). */
    fun atualizar(ctx: Context, forcar: Boolean = true) {
        try {
            val agora = System.currentTimeMillis()
            if (!forcar && agora - ultimo < 3000) return
            ultimo = agora
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, WidgetAcorda::class.java))
            if (ids.isEmpty()) return
            val rv = RemoteViews(ctx.packageName, R.layout.widget_acorda)
            val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.w_raiz, abrir)
            val s = TripBus.state.value
            if (s.ativa) {
                rv.setTextViewText(R.id.w_titulo, "⏰ Indo para ${s.destino}")
                rv.setTextViewText(R.id.w_grande, when {
                    s.alarmeTocando -> "Acorda! Chegando"
                    s.distanciaKm != null -> formatarKm(s.distanciaKm)
                    else -> "Procurando GPS…"
                })
                rv.setTextViewText(R.id.w_sub, listOfNotNull(s.etaMin?.let { "chegada em ~${formatarMin(it)}" }, s.cidadeAtual).joinToString(" · ").ifBlank { "O alarme toca sozinho na hora certa" })
                rv.setViewVisibility(R.id.w_favs, View.GONE)
            } else {
                val favs = Favoritos.lista(ctx).take(2)
                rv.setTextViewText(R.id.w_titulo, "⏰ Acorda Aí")
                rv.setTextViewText(R.id.w_grande, "Pra onde hoje?")
                rv.setTextViewText(R.id.w_sub, if (favs.isEmpty()) "Salve favoritos no app pra ir com um toque" else "Um toque e a viagem começa")
                rv.setViewVisibility(R.id.w_favs, if (favs.isEmpty()) View.GONE else View.VISIBLE)
                listOf(R.id.w_fav1, R.id.w_fav2).forEachIndexed { i, id ->
                    val f = favs.getOrNull(i)
                    if (f == null) rv.setViewVisibility(id, View.INVISIBLE)
                    else {
                        rv.setViewVisibility(id, View.VISIBLE)
                        rv.setTextViewText(id, "${f.icone} ${f.nome}")
                        rv.setOnClickPendingIntent(id, PendingIntent.getActivity(ctx, 100 + i, Favoritos.intentIr(ctx, f.destino),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                    }
                }
            }
            mgr.updateAppWidget(ids, rv)
        } catch (_: Exception) {}
    }
}
