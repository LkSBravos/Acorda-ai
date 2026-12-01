package app.acordaai

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.widget.RemoteViews

/** Widget da tela inicial: trem em movimento durante a viagem, pôr do sol fora dela. */
class WidgetAcorda : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = Widget.atualizar(ctx)
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, novas: Bundle) = Widget.atualizar(ctx)
}

object Widget {
    private var ultimo = 0L
    private var ultimoTexto = ""
    private var ultimoAtiva: Boolean? = null
    private val QUADROS = intArrayOf(R.id.w_q0, R.id.w_q1, R.id.w_q2, R.id.w_q3, R.id.w_q4, R.id.w_q5, R.id.w_q6, R.id.w_q7)

    private fun abrirApp(ctx: Context, tela: String? = null, req: Int = 0): PendingIntent =
        PendingIntent.getActivity(ctx, req, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (tela != null) putExtra("tela", tela) }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Redesenha. Durante a viagem, no máximo a cada 20 s e só com a tela ligada. */
    fun atualizar(ctx: Context, forcar: Boolean = true) {
        try {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, WidgetAcorda::class.java))
            if (ids.isEmpty()) return
            val s = TripBus.state.value
            val km = when { s.alarmeTocando -> "Chegando!"; s.distanciaKm != null -> formatarKm(s.distanciaKm); else -> "GPS…" }
            val eta = when { s.alarmeTocando -> "Hora de acordar ⏰"; s.etaMin != null -> "chegada em ~${formatarMin(s.etaMin)}"; else -> "calculando o tempo…" }
            val chave = if (s.ativa) "${s.destino}|$km|$eta|${s.cidadeAtual}" else "parado|${Favoritos.lista(ctx).firstOrNull()?.nome}"
            val agora = System.currentTimeMillis()
            if (!forcar && s.ativa == ultimoAtiva) {
                if (chave == ultimoTexto) return
                if (agora - ultimo < 20_000) return
                val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (!pm.isInteractive) return
            }
            ultimo = agora; ultimoTexto = chave; ultimoAtiva = s.ativa
            val esc = minOf(ctx.resources.displayMetrics.density, 1.75f)
            for (id in ids) {
                val op = mgr.getAppWidgetOptions(id)
                val w = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 }?.toFloat() ?: 320f
                val h = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 }?.toFloat()?.coerceAtMost(260f) ?: 160f
                val rv: RemoteViews
                if (s.ativa) {
                    rv = RemoteViews(ctx.packageName, R.layout.widget_viagem)
                    for (f in 0 until 8) rv.setImageViewBitmap(QUADROS[f], WidgetArte.viagem(ctx, w, h, esc, f, s.destino, km, eta, s.cidadeAtual ?: ""))
                    rv.setOnClickPendingIntent(R.id.w_raiz, abrirApp(ctx))
                } else {
                    rv = RemoteViews(ctx.packageName, R.layout.widget_parado)
                    val fav = Favoritos.lista(ctx).firstOrNull()
                    rv.setImageViewBitmap(R.id.w_img, WidgetArte.parado(ctx, w, h, esc, fav?.let { "${it.icone} Ir pra ${it.nome}" } ?: "🚆 Nova viagem", "📚 Ver estante"))
                    rv.setOnClickPendingIntent(R.id.w_raiz, abrirApp(ctx))
                    rv.setOnClickPendingIntent(R.id.w_b1, if (fav != null) PendingIntent.getActivity(ctx, 100, Favoritos.intentIr(ctx, fav.destino), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) else abrirApp(ctx, req = 101))
                    rv.setOnClickPendingIntent(R.id.w_b2, abrirApp(ctx, "tela:estante", 102))
                }
                mgr.updateAppWidget(id, rv)
            }
        } catch (_: Exception) {}
    }
}
