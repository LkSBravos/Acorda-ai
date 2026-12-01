package app.acordaai

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// =====================================================================
// 1) Avisar alguém que estou chegando
// =====================================================================

object AvisoContato {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)
    fun nome(ctx: Context) = sp(ctx).getString("avisoNome", "") ?: ""
    fun fone(ctx: Context) = sp(ctx).getString("avisoFone", "") ?: ""
    fun minutos(ctx: Context) = sp(ctx).getInt("avisoMin", 20)
    fun auto(ctx: Context) = sp(ctx).getBoolean("avisoAuto", true)
    fun salvar(ctx: Context, nome: String, fone: String) =
        sp(ctx).edit().putString("avisoNome", nome.trim()).putString("avisoFone", normalizar(fone)).apply()
    fun setMinutos(ctx: Context, m: Int) = sp(ctx).edit().putInt("avisoMin", m).apply()
    fun setAuto(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("avisoAuto", v).apply()

    /** Deixa só números e coloca o 55 do Brasil quando faltar. */
    fun normalizar(f: String): String {
        var d = f.filter { it.isDigit() }.trimStart('0')
        if (d.length in 10..11) d = "55$d"
        return d
    }

    fun mensagem(destino: String, eta: Double?, nome: String): String {
        val oi = if (nome.isNotBlank()) "Oi, ${nome.trim().split(" ").first()}! " else "Oi! "
        val tempo = eta?.let { " Faltam uns ${formatarMin(it)}." } ?: ""
        return "${oi}Tô chegando em ${destino.substringBefore(" - ")}.$tempo\n\n(aviso automático do Acorda Aí ⏰)"
    }

    /** Link do WhatsApp com a mensagem pronta (sem número, a pessoa escolhe o contato). */
    fun linkWhats(fone: String, texto: String): Uri {
        val t = URLEncoder.encode(texto, "UTF-8").replace("+", "%20")
        return Uri.parse(if (fone.isNotBlank()) "https://wa.me/$fone?text=$t" else "https://wa.me/?text=$t")
    }

    fun abrirWhats(ctx: Context, destino: String, eta: Double?) {
        val uri = linkWhats(fone(ctx), mensagem(destino, eta, nome(ctx)))
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
            ErroBus.msg.value = "Não achei o WhatsApp nesse celular"
        }
    }
}

/** Botão na tela da viagem: grátis pra todo mundo. */
@Composable
fun BotaoAvisarChegada(destino: String, eta: Double?) {
    val ctx = LocalContext.current
    val nome = remember { AvisoContato.nome(ctx) }
    OutlinedButton(
        onClick = { AvisoContato.abrirWhats(ctx, destino, eta) },
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Verde.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) { Text(if (nome.isNotBlank()) "💬  Avisar $nome que estou chegando" else "💬  Avisar alguém no WhatsApp", color = Verde, fontSize = 15.sp) }
}

/** Configuração na aba Alarme. */
@Composable
fun BlocoAvisarAlguem() {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    var nome by remember { mutableStateOf(AvisoContato.nome(ctx)) }
    var fone by remember { mutableStateOf(AvisoContato.fone(ctx)) }
    var min by remember { mutableIntStateOf(AvisoContato.minutos(ctx)) }
    var auto by remember { mutableStateOf(AvisoContato.auto(ctx)) }

    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        try {
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    nome = c.getString(0) ?: ""; fone = AvisoContato.normalizar(c.getString(1) ?: "")
                    AvisoContato.salvar(ctx, nome, fone)
                }
            }
        } catch (_: Exception) { ErroBus.msg.value = "Não consegui ler esse contato" }
    }

    Bloco("Avisar alguém que estou chegando", Icons.Filled.Person) {
        Text("Quem vai te buscar recebe uma mensagem no WhatsApp quando você estiver perto.", color = TextoSuave, fontSize = 13.sp, lineHeight = 18.sp)
        OutlinedTextField(nome, { nome = it; AvisoContato.salvar(ctx, it, fone) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fone, { fone = it.filter { c -> c.isDigit() }; AvisoContato.salvar(ctx, nome, fone) }, label = { Text("WhatsApp com DDD") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
        TextButton(onClick = {
            try { escolher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } catch (_: Exception) {}
        }) { Text("Escolher dos contatos", color = Sol, fontWeight = FontWeight.Bold) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mandar sozinho na hora certa", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            SeloPlus(); Spacer(Modifier.width(8.dp))
            Switch(plus && auto, { if (!plus) Plus.pedir() else { auto = it; AvisoContato.setAuto(ctx, it) } },
                colors = SwitchDefaults.colors(checkedThumbColor = Noite, checkedTrackColor = Sol))
        }
        if (plus && auto) {
            Text("Avisar quando faltar", color = TextoSuave, fontSize = 13.sp)
            Chips(listOf(10, 20, 30, 45).map { "$it min" to (min == it) }) { i ->
                min = listOf(10, 20, 30, 45)[i]; AvisoContato.setMinutos(ctx, min)
            }
            Text("Na hora, aparece uma notificação: um toque e a mensagem abre pronta no WhatsApp.", color = TextoSuave, fontSize = 12.sp, lineHeight = 16.sp)
        } else {
            Text("Sem o Plus, use o botão \"Avisar\" durante a viagem.", color = TextoSuave, fontSize = 12.sp)
        }
    }
}

// =====================================================================
// 2) Backup
// =====================================================================

object Backup {
    private fun pastas(ctx: Context): List<Pair<String, File>> = listOf(
        "prefs" to File(ctx.applicationInfo.dataDir, "shared_prefs"),
        "files" to ctx.filesDir
    )

    fun salvar(ctx: Context, destino: Uri): Boolean = try {
        ctx.contentResolver.openOutputStream(destino)?.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("acordaai-backup.txt")); zip.write("Acorda Aí backup v1".toByteArray()); zip.closeEntry()
                for ((nome, pasta) in pastas(ctx)) {
                    pasta.walkTopDown().filter { it.isFile }.forEach { f ->
                        zip.putNextEntry(ZipEntry("$nome/" + f.relativeTo(pasta).path))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        } != null
    } catch (_: Exception) { false }

    // ---------- backup automático (Downloads/Acorda Aí), uma vez por semana ----------
    private fun spB(ctx: Context) = ctx.applicationContext.getSharedPreferences("backup", Context.MODE_PRIVATE)
    val autoDisponivel get() = android.os.Build.VERSION.SDK_INT >= 29
    fun autoLigado(ctx: Context) = spB(ctx).getBoolean("auto", true)
    fun setAuto(ctx: Context, v: Boolean) = spB(ctx).edit().putBoolean("auto", v).apply()
    fun ultimoAuto(ctx: Context) = spB(ctx).getLong("quando", 0L)

    /** Chamado ao abrir o app: salva sozinho se passou uma semana. */
    fun autoSeHora(ctx: Context) {
        if (!autoDisponivel || !autoLigado(ctx)) return
        val agora = System.currentTimeMillis(); val ult = ultimoAuto(ctx)
        if (ult == 0L) { spB(ctx).edit().putLong("quando", agora - 6 * 86_400_000L).apply(); return } // primeiro, depois de 1 dia de uso
        if (agora - ult < 7 * 86_400_000L) return
        salvarAuto(ctx)
    }

    fun salvarAuto(ctx: Context): Boolean {
        if (!autoDisponivel) return false
        return try {
            val cr = ctx.contentResolver
            spB(ctx).getString("uri", null)?.let { try { cr.delete(Uri.parse(it), null, null) } catch (_: Exception) {} }
            val v = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "acorda-ai-backup.zip")
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/Acorda Aí")
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
            spB(ctx).edit().putString("uri", uri.toString()).putLong("quando", System.currentTimeMillis()).commit()
            val ok = salvar(ctx, uri)
            v.clear(); v.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0); cr.update(uri, v, null, null)
            ok
        } catch (_: Exception) { false }
    }

    /** Restaura e reinicia o app. Devolve false se o arquivo não for um backup do Acorda Aí. */
    fun restaurar(ctx: Context, origem: Uri): Boolean {
        val temp = File(ctx.cacheDir, "restaurar").apply { deleteRecursively(); mkdirs() }
        var valido = false
        try {
            ctx.contentResolver.openInputStream(origem)?.use { inp ->
                ZipInputStream(inp).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        val nome = e.name
                        if (nome == "acordaai-backup.txt") valido = true
                        else if (!e.isDirectory && !nome.contains("..") && (nome.startsWith("prefs/") || nome.startsWith("files/"))) {
                            val f = File(temp, nome); f.parentFile?.mkdirs()
                            f.outputStream().use { zip.copyTo(it) }
                        }
                        e = zip.nextEntry
                    }
                }
            }
        } catch (_: Exception) { return false }
        if (!valido) return false
        for ((nome, pasta) in pastas(ctx)) {
            val de = File(temp, nome)
            if (de.exists()) { pasta.mkdirs(); de.copyRecursively(pasta, overwrite = true) }
        }
        temp.deleteRecursively()
        // reinicia pra carregar os dados restaurados
        val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (i != null) ctx.startActivity(i)
        Runtime.getRuntime().exit(0)
        return true
    }
}

@Composable
fun BlocoBackup() {
    val ctx = LocalContext.current
    var confirmar by remember { mutableStateOf<Uri?>(null) }
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) ErroBus.msg.value = if (Backup.salvar(ctx, uri)) "Backup salvo! Guarde esse arquivo (Drive, WhatsApp, e-mail…)" else "Não consegui salvar o backup"
    }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) confirmar = uri }
    Bloco("Backup", Icons.Filled.Settings) {
        Text("Vai trocar de celular? Salve um arquivo com sua estante, estatísticas, passaporte, grupos e ajustes, e abra ele no celular novo.",
            color = TextoSuave, fontSize = 13.sp, lineHeight = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { salvar.launch("acorda-ai-backup.zip") }, colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)) { Text("Salvar backup", fontWeight = FontWeight.Bold) }
            OutlinedButton(onClick = { abrir.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)) { Text("Restaurar", color = Color.White) }
        }
        if (Backup.autoDisponivel) {
            var auto by remember { mutableStateOf(Backup.autoLigado(ctx)) }
            val ult = remember { Backup.ultimoAuto(ctx) }
            LinhaSwitch("Backup automático toda semana", "Fica em Downloads › Acorda Aí" + (if (ult > 0 && ult < System.currentTimeMillis() - 3_600_000L) " · último em " + java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR")).format(java.util.Date(ult)) else ""), auto) {
                auto = it; Backup.setAuto(ctx, it); if (it) Thread { Backup.salvarAuto(ctx) }.start()
            }
        }
        Text("Os arquivos dos livros (PDF/EPUB) não vão no backup: no celular novo é só adicioná-los de novo.", color = TextoSuave, fontSize = 12.sp, lineHeight = 16.sp)
    }
    confirmar?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmar = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Os dados atuais deste celular serão trocados pelos do backup. O app vai reiniciar.") },
            confirmButton = { TextButton(onClick = {
                confirmar = null
                if (!Backup.restaurar(ctx, uri)) ErroBus.msg.value = "Esse arquivo não é um backup do Acorda Aí"
            }) { Text("Restaurar", color = Sol, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmar = null }) { Text("Cancelar", color = TextoSuave) } }
        )
    }
}

// =====================================================================
// 3) Indique e ganhe
// =====================================================================

object Convite {
    const val POR_PREMIO = 3
    const val DIAS_PREMIO = 7
    val estado = MutableStateFlow<Pair<Int, Long>?>(null) // (amigos, Plus até)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("convite", Context.MODE_PRIVATE)

    @SuppressLint("HardwareIds")
    fun aparelho(ctx: Context): String =
        (Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "").ifBlank {
            sp(ctx).getString("aparelho", null) ?: java.util.UUID.randomUUID().toString().replace("-", "").also { sp(ctx).edit().putString("aparelho", it).apply() }
        }

    /** Código curto e fixo deste celular (continua o mesmo se reinstalar). */
    fun meuCodigo(ctx: Context): String {
        val h = java.security.MessageDigest.getInstance("SHA-256").digest(("acordaai:" + aparelho(ctx)).toByteArray())
        val alfabeto = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (0 until 6).joinToString("") { alfabeto[(h[it].toInt() and 0xFF) % alfabeto.length].toString() }
    }

    fun indicadoPor(ctx: Context) = sp(ctx).getString("indicadoPor", null)

    fun textoConvite(ctx: Context): String {
        val c = meuCodigo(ctx)
        return "Baixa o Acorda Aí! É um despertador por GPS: toca antes de chegar no destino, aí dá pra dormir tranquilo na viagem 😴🚌\n\n" +
            "${Grupos.SITE}\n\nDepois de instalar, abre este link pra ativar meu convite:\n${Grupos.SITE}/c.html#$c\n(ou digita o código $c em Ajustes › Indique e ganhe)"
    }

    private suspend fun api(ctx: Context): String? = withContext(Dispatchers.IO) { PlusApi.base() }

    private suspend fun requisitar(url: String, corpo: String? = null): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000
            if (corpo != null) {
                c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(corpo.toByteArray()) }
            }
            val txt = (if (c.responseCode < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: return@withContext null
            JSONObject(txt)
        } catch (_: Exception) { null }
    }

    /** Usar o código de um amigo (só uma vez por celular). Devolve a mensagem pra mostrar. */
    suspend fun usarCodigo(ctx: Context, bruto: String): String {
        val r = bruto.trim().uppercase().filter { it.isLetterOrDigit() }
        if (r.length != 6) return "Código inválido"
        if (r == meuCodigo(ctx)) return "Esse é o seu próprio código 😅"
        if (indicadoPor(ctx) != null) return "Você já usou um convite"
        val base = api(ctx) ?: return "Sem internet agora. Tenta de novo daqui a pouco."
        val res = requisitar("$base/indicar", JSONObject().put("r", r).put("d", aparelho(ctx)).toString())
            ?: return "Sem internet agora. Tenta de novo daqui a pouco."
        return when {
            res.optBoolean("ok") -> { sp(ctx).edit().putString("indicadoPor", r).apply(); "Convite ativado! Seu amigo agradece 🎉" }
            res.optString("motivo") == "ja" -> { sp(ctx).edit().putString("indicadoPor", r).apply(); "Este celular já ativou um convite antes" }
            res.optString("motivo") == "codigo" -> "Não achei esse código"
            res.optString("motivo") == "limite" -> "Muitos convites ativados nessa internet hoje. Tenta amanhã."
            else -> "Indicações indisponíveis no momento"
        }
    }

    suspend fun atualizarDeVezEmQuando(ctx: Context) {
        val agora = System.currentTimeMillis()
        if (agora - sp(ctx).getLong("consulta", 0) < 6 * 3600_000L) return
        sp(ctx).edit().putLong("consulta", agora).apply()
        atualizar(ctx)
    }

    /** Consulta quantos amigos entraram e pega o Plus temporário, se tiver ganhado. */
    suspend fun atualizar(ctx: Context) {
        val base = api(ctx) ?: return
        val res = requisitar("$base/indicacoes?r=${meuCodigo(ctx)}&d=${aparelho(ctx)}") ?: return
        if (res.has("erro")) return
        estado.value = res.optInt("n") to res.optLong("ate")
        res.optString("codigo").takeIf { it.isNotBlank() }?.let { Plus.ativarConvite(ctx, it) }
    }
}

/** Abre o link acordaai://convite?r=CODIGO */
fun tratarLinkConvite(ctx: Context, r: String) {
    kotlinx.coroutines.MainScope().launch { ErroBus.msg.value = Convite.usarCodigo(ctx, r) }
}

@Composable
fun CartaoConvite() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF5EE6A8).copy(alpha = 0.18f), Sol.copy(alpha = 0.12f))))
            .clickable { NavBus.tela.value = "tela:convite" }.padding(16.dp)
    ) {
        Text("🎁", fontSize = 24.sp); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Indique e ganhe", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("A cada ${Convite.POR_PREMIO} amigos, ${Convite.DIAS_PREMIO} dias de Plus grátis", color = TextoSuave, fontSize = 13.sp)
        }
        Text("›", color = Sol, fontSize = 22.sp)
    }
}

@Composable
fun TelaConvite(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val codigo = remember { Convite.meuCodigo(ctx) }
    val est by Convite.estado.collectAsState()
    val plus = plusAtivo()
    var amigo by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var jaUsou by remember { mutableStateOf(Convite.indicadoPor(ctx) != null) }
    LaunchedEffect(Unit) { Convite.atualizar(ctx) }
    BackHandler { fechar() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
            Text("Indique e ganhe", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp))
        }
        Text("🎁", fontSize = 64.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Chame ${Convite.POR_PREMIO} amigos e ganhe ${Convite.DIAS_PREMIO} dias de Plus. Chamou mais 3? Mais uma semana, e assim vai.",
            color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)

        // progresso
        val n = est?.first ?: 0
        val noCiclo = n % Convite.POR_PREMIO
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Cartao).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(Convite.POR_PREMIO) { i ->
                    Box(Modifier.size(46.dp).clip(CircleShape).background(if (i < noCiclo) Sol else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Sol.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                        Text(if (i < noCiclo) "✓" else "${i + 1}", color = if (i < noCiclo) Noite else TextoSuave, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(if (est == null) "Conferindo seus convites…" else "$n ${if (n == 1) "amigo entrou" else "amigos entraram"} pelo seu convite", color = TextoSuave, fontSize = 13.sp)
            val ate = est?.second ?: 0L
            if (ate > System.currentTimeMillis()) {
                val dias = ((ate - System.currentTimeMillis()) / 86_400_000L + 1)
                Text("✦ Plus de presente ativo por mais $dias ${if (dias == 1L) "dia" else "dias"}", color = Sol, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        Text("Seu código", color = TextoSuave, fontSize = 13.sp)
        Text(codigo, color = Sol, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Button(
            onClick = {
                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Convite.textoConvite(ctx))
                try { ctx.startActivity(Intent.createChooser(i, "Convidar amigos")) } catch (_: Exception) {}
            },
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite), shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) { Text("Convidar amigos", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
        Text("Conta quando o amigo instala o app e ativa o seu convite. Cada celular só conta uma vez.", color = TextoSuave, fontSize = 12.sp, lineHeight = 16.sp)

        if (!jaUsou) {
            Text("Um amigo te convidou?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(amigo, { amigo = it.uppercase().take(6) }, label = { Text("Código do amigo") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = { escopo.launch { msg = Convite.usarCodigo(ctx, amigo); jaUsou = Convite.indicadoPor(ctx) != null } },
                    colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite), shape = RoundedCornerShape(14.dp)) { Text("Usar") }
            }
        }
        msg?.let { Text(it, color = Sol, fontSize = 14.sp) }
        if (!plus) TextButton(onClick = { Plus.pedir() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Prefiro ter o Plus pra sempre", color = TextoSuave)
        }
        Spacer(Modifier.height(20.dp))
    }
}
