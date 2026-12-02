package app.acordaai

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Acorda Aí Plus. A ativação é por código assinado (validado no próprio celular, sem servidor).
 * Os códigos são gerados só por quem tem a chave privada (o gerador fica com o dono do app).
 */
object Plus {
    private const val CHAVE_PUBLICA =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAES7L3Xwdy43klwO6OwFj/1y1ZzHNaJXAt/FbApHYlwIBwVWykdW01xzab/v3+tLO0CJz9BUJaZWh6+06GCScZcg=="
    const val LIMITE_ESTANTE = 3
    const val FASES_MEMORIA_GRATIS = 3
    const val FASES_LUZES_GRATIS = 10

    val ativo = MutableStateFlow(false)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("plus", Context.MODE_PRIVATE)

    fun carregar(ctx: Context) {
        val codigo = sp(ctx).getString("codigo", null)
        ativo.value = (codigo != null && validar(codigo) != null) || conviteValido(ctx)
    }

    /** Plus de presente do "Indique e ganhe": vale até a data assinada pelo servidor. */
    private fun conviteValido(ctx: Context): Boolean {
        val c = sp(ctx).getString("convite", null) ?: return false
        val ate = validarConvite(c) ?: return false
        return ate > System.currentTimeMillis()
    }

    fun ativarConvite(ctx: Context, codigo: String) {
        val ate = validarConvite(codigo) ?: return
        val atual = sp(ctx).getString("convite", null)?.let { validarConvite(it) } ?: 0L
        if (ate >= atual) sp(ctx).edit().putString("convite", codigo).apply()
        carregar(ctx)
    }

    private fun validarConvite(codigo: String): Long? = payloadAssinado(codigo.removePrefix("CONVITE-"))
        ?.takeIf { it.optString("tipo") == "convite" }?.optLong("ate")

    fun nome(ctx: Context): String? = sp(ctx).getString("codigo", null)?.let { validar(it) }

    /** Número da compra (id do pagamento no Mercado Pago), usado junto com o e-mail pra restaurar. */
    fun numeroCompra(ctx: Context): String? = sp(ctx).getString("codigo", null)
        ?.let { payloadAssinado(it.removePrefix("ACORDA-")) }?.optString("i")?.takeIf { it.isNotBlank() }

    fun ativar(ctx: Context, codigoBruto: String): Boolean {
        val codigo = codigoBruto.trim().replace(Regex("\\s+"), "")
        validar(codigo) ?: return false
        sp(ctx).edit().putString("codigo", codigo).apply()
        ativo.value = true
        return true
    }

    /** Devolve o nome do comprador se o código é válido. */
    private fun validar(codigo: String): String? =
        payloadAssinado(codigo.removePrefix("ACORDA-"))?.takeIf { !it.has("tipo") && !it.has("ate") }?.optString("n", "Plus")

    private fun payloadAssinado(semPrefixo: String): JSONObject? = try {
        val (p, s) = semPrefixo.split(".").let { it[0] to it[1] }
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val payload = Base64.decode(p, flags)
        val assinatura = Base64.decode(s, flags)
        val chave = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(CHAVE_PUBLICA, Base64.DEFAULT)))
        val v = Signature.getInstance("SHA256withECDSA")
        v.initVerify(chave)
        v.update(payload)
        if (v.verify(paraDer(assinatura))) JSONObject(String(payload)) else null
    } catch (_: Exception) { null }

    /** WebCrypto assina em formato r||s (64 bytes); o Java espera DER. */
    private fun paraDer(raw: ByteArray): ByteArray {
        if (raw.size != 64) return raw
        fun inteiro(b: ByteArray): ByteArray {
            val bi = BigInteger(1, b).toByteArray()
            return byteArrayOf(0x02, bi.size.toByte()) + bi
        }
        val r = inteiro(raw.copyOfRange(0, 32)); val s = inteiro(raw.copyOfRange(32, 64))
        val corpo = ByteArrayOutputStream().apply { write(r); write(s) }.toByteArray()
        return byteArrayOf(0x30, corpo.size.toByte()) + corpo
    }

    /** Abre a tela do Plus por cima de onde a pessoa estiver. */
    fun pedir() { NavBus.tela.value = "tela:plus" }
}

@Composable
fun plusAtivo(): Boolean = Plus.ativo.collectAsState().value

/** Seladinho "✦ Plus" pra marcar recursos. */
@Composable
fun SeloPlus(modifier: Modifier = Modifier) {
    Text(
        "✦ Plus", color = Noite, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Brush.horizontalGradient(listOf(Sol, SolForte)))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

@Composable
fun TelaPlus(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val ativo = plusAtivo()
    var codigo by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    BackHandler { fechar() }

    val beneficios = listOf(
        "🗺️" to ("Passaporte de viagens" to "Cada cidade vira um carimbo e o mapa do Brasil vai se acendendo"),
        "🐱" to ("Gatinho e todas as decorações" to "Gato com 7 pelagens e 10 roupinhas, flores de todas as cores, samambaias, luzinhas, fundos e madeiras"),
        "💬" to ("Aviso automático no WhatsApp" to "Na hora certa, o app lembra de avisar quem vai te buscar que você está chegando"),
        "📚" to ("Estante sem limite" to "Quantos livros quiser em andamento, sem o limite de 3"),
        "📊" to ("Estatísticas avançadas" to "Calendário de leitura, horário favorito, ritmo de páginas por hora"),
        "🏆" to ("Desafio do ano e conquistas" to "Meta de livros no ano e selos pra colecionar"),
        "🌧️" to ("Sons pra ler" to "Chuva, trem nos trilhos, lareira e café enquanto o tempo conta"),
        "🌅" to ("Despertar suave e toques exclusivos" to "Som que sobe aos poucos; passarinhos, sino de estação, marimba"),
        "🌌" to ("Céus exclusivos e ícones" to "Aurora, chuva de meteoros, praia, cerrado; ícones alternativos do app"),
        "🎮" to ("Jogos extras e visuais" to "Fases extras, Paciência tirando 3, capivara de chapéu, carta dourada")
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3A2368), SolForte.copy(alpha = 0.85f), Sol)))
                .padding(22.dp)
        ) {
            Column {
                Text("✦", color = Color.White, fontSize = 30.sp)
                Text("Acorda Aí Plus", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (ativo) "Ativo${Plus.nome(ctx)?.let { " para $it" } ?: ""}. Obrigado por apoiar o app! 💛"
                    else "O alarme continua grátis pra sempre. O Plus deixa a viagem e a leitura ainda mais gostosas.",
                    color = Color.White.copy(alpha = 0.92f), fontSize = 14.5.sp, lineHeight = 20.sp
                )
            }
        }
        beneficios.forEach { (emoji, par) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cartao.copy(alpha = 0.9f)).padding(14.dp)
            ) {
                Text(emoji, fontSize = 26.sp, modifier = Modifier.width(42.dp))
                Column(Modifier.weight(1f)) {
                    Text(par.first, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(par.second, color = TextoSuave, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
            }
        }
        if (ativo) Plus.numeroCompra(ctx)?.let { n ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cartao).border(1.dp, CartaoBorda, RoundedCornerShape(18.dp))
                    .clickable {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Número da compra", n))
                        ErroBus.msg.value = "Número da compra copiado!"
                    }.padding(14.dp)
            ) {
                Text("Número da compra: $n", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Guarde junto com o e-mail da compra: os dois recuperam o Plus em outro celular. Toque pra copiar.",
                    color = TextoSuave, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        if (!ativo) {
            CompraPlus()
            var mostrarCodigo by remember { mutableStateOf(false) }
            Text(
                if (mostrarCodigo) "Ativar com código" else "Tenho um código de ativação",
                color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { mostrarCodigo = !mostrarCodigo }.padding(6.dp)
            )
            if (mostrarCodigo) Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cartao).border(1.dp, CartaoBorda, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    codigo, { codigo = it; erro = null }, placeholder = { Text("ACORDA-…") }, maxLines = 4,
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, cursorColor = Sol,
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White
                    )
                )
                erro?.let { Text(it, color = Vermelho, fontSize = 13.sp) }
                Button(
                    onClick = {
                        if (Plus.ativar(ctx, codigo)) { Sino.tocar(); ErroBus.msg.value = "Plus ativado! ✦" }
                        else erro = "Código inválido. Confira se copiou ele inteiro."
                    },
                    enabled = codigo.isNotBlank(), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Noite)
                ) { Text("Ativar", fontWeight = FontWeight.Bold) }
            }
        }
        LinksLegais()
        Spacer(Modifier.height(20.dp))
    }
}

/** Termos, reembolso e contato (exigidos pra quem vende pela internet). */
@Composable
fun LinksLegais() {
    val ctx = LocalContext.current
    fun abrir(u: String) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: Exception) {} }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Arrependeu? Devolvemos o valor em até 7 dias.", color = TextoSuave, fontSize = 12.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.Center) {
            Text("Termos", color = Sol, fontSize = 12.5.sp, modifier = Modifier.clickable { abrir("${Grupos.SITE}/termos.html") }.padding(6.dp))
            Text("Reembolso", color = Sol, fontSize = 12.5.sp, modifier = Modifier.clickable { abrir("${Grupos.SITE}/termos.html#reembolso") }.padding(6.dp))
            Text("Privacidade", color = Sol, fontSize = 12.5.sp, modifier = Modifier.clickable { abrir("${Grupos.SITE}/privacidade.html") }.padding(6.dp))
            Text("Contato", color = Sol, fontSize = 12.5.sp, modifier = Modifier.clickable { abrir("mailto:lucas.braun53@gmail.com?subject=Acorda%20A%C3%AD") }.padding(6.dp))
        }
    }
}

/** Cartão pequeno "isso é Plus" pra colocar dentro de telas. */
@Composable
fun ChamadaPlus(texto: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Sol.copy(alpha = 0.22f), SolForte.copy(alpha = 0.14f))))
            .clickable { Plus.pedir() }.padding(14.dp)
    ) {
        Text("✦", color = Sol, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Text(texto, color = Color.White, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
        Text("Ver", color = Sol, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BoxPlusBloqueado(modifier: Modifier = Modifier) {
    Box(modifier.size(1.dp))
}

// ======================= COMPRA AUTOMÁTICA (Pix pelo Mercado Pago) =======================

object PlusApi {
    private const val CONFIG = "https://raw.githubusercontent.com/LkSBravos/Acorda-ai/main/docs/config.json"
    @Volatile private var base: String? = null

    private fun http(url: String, corpo: String? = null): JSONObject {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 20000
        if (corpo != null) {
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(corpo.toByteArray()) }
        }
        val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
        val texto = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
        c.disconnect()
        return JSONObject(texto)
    }

    /** Endereço do servidor (fica num arquivo do GitHub, dá pra trocar sem atualizar o app). */
    fun base(): String? {
        base?.let { return it }
        return try {
            http(CONFIG).optString("plus_api").trim().trimEnd('/').ifEmpty { null }?.also { base = it }
        } catch (_: Exception) { null }
    }

    fun criar(email: String, nome: String): JSONObject {
        val b = base() ?: error("sem servidor")
        return http("$b/criar", JSONObject().put("email", email).put("nome", nome).toString())
    }

    fun status(id: String): JSONObject = http("${base() ?: error("sem servidor")}/status?id=$id")

    fun restaurar(email: String, numero: String): JSONObject =
        http("${base() ?: error("sem servidor")}/restaurar?email=" + java.net.URLEncoder.encode(email, "UTF-8") +
            "&id=" + numero.filter { it.isDigit() })
}

/** Guarda um Pix pendente pra conferir depois, mesmo se a pessoa fechar o app. */
object PixPendente {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("plus", Context.MODE_PRIVATE)
    fun salvar(ctx: Context, id: String, copia: String, qr: String) =
        sp(ctx).edit().putString("pix_id", id).putString("pix_copia", copia).putString("pix_qr", qr).putLong("pix_em", System.currentTimeMillis()).apply()
    fun id(ctx: Context): String? = sp(ctx).getString("pix_id", null)?.takeIf { System.currentTimeMillis() - sp(ctx).getLong("pix_em", 0) < 24 * 3600_000L }
    fun copia(ctx: Context) = sp(ctx).getString("pix_copia", "") ?: ""
    fun qr(ctx: Context) = sp(ctx).getString("pix_qr", "") ?: ""
    fun limpar(ctx: Context) = sp(ctx).edit().remove("pix_id").remove("pix_copia").remove("pix_qr").apply()

    /** Confere em segundo plano (ao abrir o app). */
    fun conferir(ctx: Context) {
        if (Plus.ativo.value) return
        val id = id(ctx) ?: return
        val app = ctx.applicationContext
        Thread {
            try {
                val r = PlusApi.status(id)
                if (r.optString("status") == "approved" && Plus.ativar(app, r.optString("codigo"))) {
                    limpar(app); Sino.tocar(); ErroBus.msg.value = "Pagamento confirmado! Plus ativado ✦"
                }
            } catch (_: Exception) {}
        }.start()
    }
}

@Composable
fun CompraPlus() {
    val ctx = LocalContext.current
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    var email by remember { mutableStateOf(ctx.getSharedPreferences("plus", Context.MODE_PRIVATE).getString("email", "") ?: "") }
    var nome by remember { mutableStateOf(Grupos.meuNome(ctx)) }
    var pixId by remember { mutableStateOf(PixPendente.id(ctx)) }
    var carregando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var restaurando by remember { mutableStateOf(false) }
    var numero by remember { mutableStateOf("") }
    val campo = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, cursorColor = Sol,
        focusedTextColor = Color.White, unfocusedTextColor = Color.White
    )

    // confere o pagamento a cada 4 segundos enquanto o Pix está na tela
    androidx.compose.runtime.LaunchedEffect(pixId) {
        val id = pixId ?: return@LaunchedEffect
        repeat(450) {
            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { try { PlusApi.status(id) } catch (_: Exception) { null } }
            when (r?.optString("status")) {
                "approved" -> {
                    if (Plus.ativar(ctx, r.optString("codigo"))) {
                        PixPendente.limpar(ctx); Sino.tocar(); ErroBus.msg.value = "Pagamento confirmado! Plus ativado ✦"
                    }
                    return@LaunchedEffect
                }
                "cancelled", "rejected", "expired" -> { PixPendente.limpar(ctx); pixId = null; aviso = "O Pix expirou. Gere um novo."; return@LaunchedEffect }
            }
            kotlinx.coroutines.delay(4000)
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Cartao).border(1.dp, CartaoBorda, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (pixId == null) {
            Text("R$ 14,49 · pagamento único", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("Pague pelo Pix aqui mesmo. O Plus é liberado na hora, sozinho.", color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center)
            Text("O Pix aparece no nome de Lucas V. Braun, o desenvolvedor do Acorda Aí 🙂", color = TextoSuave, fontSize = 12.sp, textAlign = TextAlign.Center)
            OutlinedTextField(nome, { nome = it.take(40) }, label = { Text("Seu nome") }, singleLine = true,
                shape = RoundedCornerShape(14.dp), colors = campo, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it.trim() }, label = { Text("Seu e-mail") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
                shape = RoundedCornerShape(14.dp), colors = campo, modifier = Modifier.fillMaxWidth())
            Text("O e-mail serve pra recuperar o Plus se você trocar de celular.", color = TextoSuave, fontSize = 11.5.sp, textAlign = TextAlign.Center)
            aviso?.let { Text(it, color = CorPausa, fontSize = 13.sp, textAlign = TextAlign.Center) }
            Button(
                onClick = {
                    carregando = true; aviso = null
                    ctx.getSharedPreferences("plus", Context.MODE_PRIVATE).edit().putString("email", email).apply()
                    escopo.launch {
                        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { try { PlusApi.criar(email, nome) } catch (e: Exception) { null } }
                        carregando = false
                        if (r == null) {
                            if (PlusApi.base() == null) {
                                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${Grupos.SITE}/plus.html"))) } catch (_: Exception) {}
                            } else aviso = "Sem conexão. Tente de novo."
                        } else if (r.has("erro")) aviso = r.optString("erro")
                        else {
                            val id = r.optLong("id").toString()
                            PixPendente.salvar(ctx, id, r.optString("copiaecola"), r.optString("qr"))
                            pixId = id
                        }
                    }
                },
                enabled = !carregando && email.contains("@") && email.contains("."),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                modifier = Modifier.fillMaxWidth().height(58.dp)
            ) { Text(if (carregando) "Gerando Pix…" else "Pagar com Pix", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
            Text("Ao pagar, você concorda com os Termos de uso do Acorda Aí.", color = TextoSuave, fontSize = 11.5.sp, textAlign = TextAlign.Center)
            Text(
                if (restaurando) "Restaurar compra" else "Já comprei: restaurar compra", color = Sol, fontSize = 13.sp,
                modifier = Modifier.clickable { restaurando = !restaurando }.padding(6.dp)
            )
            if (restaurando) {
                Text("Digite acima o e-mail usado na compra e aqui o número da compra (aparece na tela do Plus de quem já comprou). Perdeu o número? Escreva pra lucas.braun53@gmail.com.",
                    color = TextoSuave, fontSize = 11.5.sp, textAlign = TextAlign.Center)
                OutlinedTextField(numero, { numero = it.filter { c -> c.isDigit() }.take(20) }, label = { Text("Número da compra") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp), colors = campo, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        if (!email.contains("@")) aviso = "Digite o e-mail usado na compra"
                        else escopo.launch {
                            carregando = true; aviso = null
                            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { try { PlusApi.restaurar(email, numero) } catch (_: Exception) { null } }
                            carregando = false
                            if (r?.optString("status") == "approved" && Plus.ativar(ctx, r.optString("codigo"))) {
                                Sino.tocar(); ErroBus.msg.value = "Compra restaurada! Plus ativado ✦"
                            } else aviso = when {
                                r == null -> "Sem conexão. Tente de novo."
                                r.optString("status") == "limite" -> "Muitas tentativas. Espere uma hora e tente de novo."
                                else -> "Não achei compra aprovada com esse e-mail e esse número."
                            }
                        }
                    },
                    enabled = !carregando && numero.length >= 6, shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Noite),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Restaurar", fontWeight = FontWeight.Bold) }
            }
        } else {
            val qr = remember(pixId) {
                try {
                    val b = Base64.decode(PixPendente.qr(ctx), Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                } catch (_: Exception) { null }
            }
            Text("Pague R$ 14,49 pelo Pix", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Text("Copie o código e cole no app do seu banco (Pix copia e cola), ou leia o QR em outro celular.",
                color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center)
            Text("O Pix aparece no nome de Lucas V. Braun, o desenvolvedor do Acorda Aí 🙂", color = TextoSuave, fontSize = 12.5.sp, textAlign = TextAlign.Center)
            if (qr != null) {
                Box(Modifier.size(210.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
                    androidx.compose.foundation.Image(qr, "QR do Pix", modifier = Modifier.fillMaxSize())
                }
            }
            Button(
                onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Pix", PixPendente.copia(ctx)))
                    ErroBus.msg.value = "Código Pix copiado!"
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text("Copiar código Pix", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(color = Sol, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Esperando o pagamento… o Plus libera sozinho.", color = Color.White, fontSize = 13.5.sp)
            }
            Text("Cancelar", color = TextoSuave, fontSize = 13.sp,
                modifier = Modifier.clickable { PixPendente.limpar(ctx); pixId = null }.padding(6.dp))
        }
    }
}
