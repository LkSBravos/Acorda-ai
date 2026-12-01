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

/** Widget da tela inicial: trem em movimento durante a viagem, paisagem do horário fora dela. */
class WidgetAcorda : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { Widget.atualizar(ctx); CeuBus.atualizarClima(ctx) }
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, novas: Bundle) = Widget.atualizar(ctx)
}

object Widget {
    private var ultimo = 0L
    private var ultimoTexto = ""
    private var ultimoCeu = ""
    private var ultimoAtiva: Boolean? = null
    private val QUADROS = intArrayOf(
        R.id.w_q0, R.id.w_q1, R.id.w_q2, R.id.w_q3, R.id.w_q4, R.id.w_q5, R.id.w_q6, R.id.w_q7,
        R.id.w_q8, R.id.w_q9, R.id.w_q10, R.id.w_q11, R.id.w_q12, R.id.w_q13, R.id.w_q14, R.id.w_q15
    )

    private fun abrirApp(ctx: Context, tela: String? = null, req: Int = 0): PendingIntent =
        PendingIntent.getActivity(ctx, req, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (tela != null) putExtra("tela", tela) }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private val fila = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Redesenha (em segundo plano). Durante a viagem, no máximo a cada 20 s e só com a tela ligada. */
    fun atualizar(ctx: Context, forcar: Boolean = true) {
        val app = ctx.applicationContext
        fila.execute { desenharAgora(app, forcar) }
    }

    private fun desenharAgora(ctx: Context, forcar: Boolean) {
        try {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, WidgetAcorda::class.java))
            if (ids.isEmpty()) return
            val s = TripBus.state.value
            val per = CeuWidget.periodo(); val chuva = CeuWidget.chovendo(ctx); val tipo = CeuWidget.tipoNoite(ctx)
            val ceu = "$per|$chuva|$tipo"
            val km = when { s.alarmeTocando -> "Chegando!"; s.distanciaKm != null -> formatarKm(s.distanciaKm); else -> "GPS…" }
            val dest = s.destino.substringBefore(" · ").substringBefore(" - ")
            val eta = when { s.alarmeTocando -> "Hora de acordar ⏰"; s.etaMin != null -> "~${formatarMin(s.etaMin)} até $dest"; else -> "indo para $dest" }
            val chave = if (s.ativa) "$km|$eta|${s.cidadeAtual}" else "parado|${Favoritos.lista(ctx).firstOrNull()?.nome}"
            val agora = System.currentTimeMillis()
            if (!forcar && s.ativa == ultimoAtiva && ceu == ultimoCeu) {
                if (chave == ultimoTexto) return
                if (agora - ultimo < 20_000) return
                val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (!pm.isInteractive) return
            }
            ultimo = agora; ultimoTexto = chave; ultimoAtiva = s.ativa; ultimoCeu = ceu
            val dm = ctx.resources.displayMetrics
            val escTexto = minOf(dm.density, 2.5f)
            for (id in ids) {
                val op = mgr.getAppWidgetOptions(id)
                val w = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 }?.toFloat() ?: 320f
                val h = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 }?.toFloat()?.coerceAtMost(260f) ?: 160f
                // cabe no limite de memória do widget: 16 quadros da paisagem (resolução menor) + o texto nítido
                val limite = dm.widthPixels.toLong() * dm.heightPixels * 4 * 3 / 2 * 8 / 10
                val bytesTexto = (w * escTexto * h * escTexto * 4).toLong()
                val n = 16
                val escCena = kotlin.math.sqrt(((limite - bytesTexto).coerceAtLeast(1) / (n * w * h * 4.0))).toFloat().coerceIn(0.6f, minOf(dm.density, 1.6f))
                val rv: RemoteViews
                if (s.ativa) {
                    rv = RemoteViews(ctx.packageName, R.layout.widget_viagem)
                    for (f in 0 until n) rv.setImageViewBitmap(QUADROS[f], WidgetArte.cenaViagem(w, h, escCena, f, n, per, chuva, tipo))
                    rv.setImageViewBitmap(R.id.w_txt, WidgetArte.textoViagem(ctx, w, h, escTexto, s.cidadeAtual ?: "", km, eta))
                    rv.setOnClickPendingIntent(R.id.w_raiz, abrirApp(ctx))
                } else {
                    rv = RemoteViews(ctx.packageName, R.layout.widget_parado)
                    for (f in 0 until n) rv.setImageViewBitmap(QUADROS[f], WidgetArte.cenaParado(w, h, escCena, f, n, per, chuva, tipo))
                    val fav = Favoritos.lista(ctx).firstOrNull()
                    val saud = when (per) { "amanhecer", "dia" -> if (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 12) "Bom dia" else "Boa tarde"; "entardecer" -> "Boa tarde"; else -> "Boa noite" } +
                        (if (chuva) " · chovendo por aí" else "")
                    rv.setImageViewBitmap(R.id.w_txt, WidgetArte.textoParado(ctx, w, h, escTexto, saud, fav?.let { "${it.icone} Ir pra ${it.nome}" } ?: "🚆 Nova viagem", "📚 Ver estante"))
                    rv.setOnClickPendingIntent(R.id.w_raiz, abrirApp(ctx))
                    rv.setOnClickPendingIntent(R.id.w_b1, if (fav != null) PendingIntent.getActivity(ctx, 100, Favoritos.intentIr(ctx, fav.destino), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) else abrirApp(ctx, req = 101))
                    rv.setOnClickPendingIntent(R.id.w_b2, abrirApp(ctx, "tela:estante", 102))
                }
                mgr.updateAppWidget(id, rv)
            }
        } catch (_: Exception) {}
    }
}
