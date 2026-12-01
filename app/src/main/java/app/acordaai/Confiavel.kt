package app.acordaai

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

// ======================= Atualizações =======================

object Atualizacao {
    const val APK = "https://github.com/LkSBravos/Acorda-ai/releases/latest/download/AcordaAi.apk"
    private const val API = "https://api.github.com/repos/LkSBravos/Acorda-ai/releases/latest"

    /** Número da versão nova disponível (ou null se já está na última). */
    val nova = MutableStateFlow<Int?>(null)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("atualizacao", Context.MODE_PRIVATE)

    fun versaoAtual(ctx: Context): Int = try {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else @Suppress("DEPRECATION") pi.versionCode
    } catch (_: Exception) { 0 }

    /** Confere no máximo a cada 6 horas (ou quando [forcar]). */
    suspend fun verificar(ctx: Context, forcar: Boolean = false) {
        val s = sp(ctx)
        val agora = System.currentTimeMillis()
        val atual = versaoAtual(ctx)
        val ultimaVista = s.getInt("ultima", 0)
        if (!forcar && agora - s.getLong("quando", 0) < 6 * 3600_000L) {
            nova.value = ultimaVista.takeIf { it > atual }; return
        }
        val n = withContext(Dispatchers.IO) {
            try {
                val c = java.net.URL(API).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                val txt = c.inputStream.bufferedReader().readText()
                Regex("\"tag_name\"\\s*:\\s*\"v1\\.0\\.(\\d+)\"").find(txt)?.groupValues?.get(1)?.toIntOrNull()
            } catch (_: Exception) { null }
        } ?: return
        s.edit().putLong("quando", agora).putInt("ultima", n).apply()
        nova.value = n.takeIf { it > atual }
    }

    fun jaAvisou(ctx: Context, v: Int) = sp(ctx).getInt("avisou", 0) >= v
    fun marcarAvisado(ctx: Context, v: Int) = sp(ctx).edit().putInt("avisou", v).apply()

    fun baixar(ctx: Context) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}

/** Diálogo que aparece uma vez por versão nova. */
@Composable
fun AvisoAtualizacao() {
    val ctx = LocalContext.current
    val nova by Atualizacao.nova.collectAsState()
    LaunchedEffect(Unit) { Atualizacao.verificar(ctx) }
    val v = nova ?: return
    var fechado by remember(v) { mutableStateOf(Atualizacao.jaAvisou(ctx, v)) }
    if (fechado) return
    AlertDialog(
        onDismissRequest = { Atualizacao.marcarAvisado(ctx, v); fechado = true },
        icon = { Text("✨", fontSize = 30.sp) },
        title = { Text("Versão nova do Acorda Aí") },
        text = { Text("A versão 1.0.$v já está disponível. É só baixar e instalar por cima: seus livros, estante e passaporte continuam aqui.") },
        confirmButton = {
            TextButton(onClick = { Atualizacao.marcarAvisado(ctx, v); fechado = true; Atualizacao.baixar(ctx) }) {
                Text("Baixar agora", color = Sol, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { Atualizacao.marcarAvisado(ctx, v); fechado = true }) { Text("Depois", color = TextoSuave) } }
    )
}

/** Faixa discreta (aba Viagem e Ajustes) enquanto houver versão nova. */
@Composable
fun FaixaAtualizacao() {
    val ctx = LocalContext.current
    val nova by Atualizacao.nova.collectAsState()
    val v = nova ?: return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF5EE6A8).copy(alpha = 0.14f))
            .clickable { Atualizacao.baixar(ctx) }.padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text("⬇", color = Color(0xFF5EE6A8), fontSize = 18.sp); Spacer(Modifier.width(10.dp))
        Text("Versão 1.0.$v disponível", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("Atualizar", color = Color(0xFF5EE6A8), fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

// ======================= Bateria por marca =======================

object Marca {
    val nome: String get() = Build.MANUFACTURER.lowercase()

    /** Passos extras que cada fabricante exige pra não fechar o app em segundo plano. */
    fun passos(): Pair<String, List<String>>? = when {
        nome.contains("xiaomi") || nome.contains("redmi") || nome.contains("poco") -> "Xiaomi / Redmi / Poco" to listOf(
            "Em \"Início automático\", ative o Acorda Aí",
            "Em Bateria do app, escolha \"Sem restrições\"",
            "Nos apps recentes, segure o Acorda Aí e toque no cadeado 🔒"
        )
        nome.contains("samsung") -> "Samsung" to listOf(
            "Em Bateria do app, escolha \"Sem restrições\"",
            "Em Configurações › Bateria › Limites de uso em segundo plano, tire o Acorda Aí de \"apps em suspensão\""
        )
        nome.contains("motorola") -> "Motorola" to listOf(
            "Em Bateria do app, escolha \"Sem restrições\"",
            "Nos apps recentes, mantenha o Acorda Aí aberto durante a viagem"
        )
        nome.contains("huawei") || nome.contains("honor") -> "Huawei / Honor" to listOf(
            "Em Inicialização de apps, desative \"Gerenciar automaticamente\" e ative tudo",
            "Em Bateria do app, permita atividade em segundo plano"
        )
        nome.contains("oppo") || nome.contains("realme") || nome.contains("oneplus") || nome.contains("vivo") -> "${Build.MANUFACTURER}" to listOf(
            "Ative \"Início automático\" / \"Permitir em segundo plano\"",
            "Em Bateria do app, escolha \"Sem restrições\""
        )
        else -> null
    }

    /** Abre a tela especial da marca (ex.: início automático da Xiaomi); se não existir, abre os detalhes do app. */
    fun abrirAjuste(ctx: Context) {
        val tentativas = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
        )
        for (c in tentativas) {
            try { ctx.startActivity(Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
        }
        try {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("marca", Context.MODE_PRIVATE)
    fun conferido(ctx: Context) = sp(ctx).getBoolean("ok", false)
    fun marcarConferido(ctx: Context) = sp(ctx).edit().putBoolean("ok", true).apply()
}

/** Bloco nos Ajustes com o passo a passo da marca do celular. */
@Composable
fun BlocoMarca() {
    val ctx = LocalContext.current
    val (marca, passos) = Marca.passos() ?: return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cartao.copy(alpha = 0.9f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Seu celular é $marca", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Essa marca costuma fechar apps em segundo plano. Pra garantir que o alarme toque:", color = TextoSuave, fontSize = 13.sp, lineHeight = 18.sp)
        passos.forEachIndexed { i, p ->
            Row { Text("${i + 1}.", color = Sol, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(20.dp)); Text(p, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp) }
        }
        TextButton(onClick = { Marca.marcarConferido(ctx); Marca.abrirAjuste(ctx) }) { Text("Abrir ajustes do celular", color = Sol, fontWeight = FontWeight.Bold) }
    }
}

/**
 * Aparece ao tocar em "Iniciar viagem" se o app ainda pode ser fechado pela economia de bateria.
 * [liberar] abre o pedido do Android; [seguir] inicia a viagem mesmo assim.
 */
@Composable
fun DialogoBateria(semOtimizacao: Boolean, liberar: () -> Unit, seguir: () -> Unit, fechar: () -> Unit) {
    val ctx = LocalContext.current
    val marca = Marca.passos()
    AlertDialog(
        onDismissRequest = fechar,
        icon = { Text("🔋", fontSize = 30.sp) },
        title = { Text("Antes de dormir na viagem…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!semOtimizacao) Text("O Android pode pausar o Acorda Aí pra economizar bateria, e aí o alarme não toca. Libere o app rapidinho:")
                if (marca != null) {
                    Text(if (semOtimizacao) "Celulares ${marca.first} têm um ajuste extra pra não fecharem o app:" else "No seu ${marca.first} também vale:", fontWeight = FontWeight.Bold)
                    marca.second.forEach { Text("• $it", fontSize = 13.sp) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!semOtimizacao) liberar() else { Marca.marcarConferido(ctx); Marca.abrirAjuste(ctx) }
                fechar()
            }) { Text(if (!semOtimizacao) "Liberar agora" else "Abrir ajustes", color = Sol, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { Marca.marcarConferido(ctx); seguir() }) { Text("Iniciar mesmo assim", color = TextoSuave) } }
    )
}
