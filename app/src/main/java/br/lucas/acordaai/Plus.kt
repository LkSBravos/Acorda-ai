package br.lucas.acordaai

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
        ativo.value = codigo != null && validar(codigo) != null
    }

    fun nome(ctx: Context): String? = sp(ctx).getString("codigo", null)?.let { validar(it) }

    fun ativar(ctx: Context, codigoBruto: String): Boolean {
        val codigo = codigoBruto.trim().replace(Regex("\\s+"), "")
        validar(codigo) ?: return false
        sp(ctx).edit().putString("codigo", codigo).apply()
        ativo.value = true
        return true
    }

    /** Devolve o nome do comprador se o código é válido. */
    private fun validar(codigo: String): String? = try {
        val semPrefixo = codigo.removePrefix("ACORDA-")
        val (p, s) = semPrefixo.split(".").let { it[0] to it[1] }
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val payload = Base64.decode(p, flags)
        val assinatura = Base64.decode(s, flags)
        val chave = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(CHAVE_PUBLICA, Base64.DEFAULT)))
        val v = Signature.getInstance("SHA256withECDSA")
        v.initVerify(chave)
        v.update(payload)
        if (v.verify(paraDer(assinatura))) JSONObject(String(payload)).optString("n", "Plus") else null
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
        "📚" to ("Estante sem limite" to "Quantos livros quiser, e a estante dos terminados com madeira, plantas e luz"),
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
        if (!ativo) {
            Button(
                onClick = { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${Grupos.SITE}/plus.html"))) } catch (_: Exception) {} },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) { Text("Quero o Plus · R$ 19,90 vitalício", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
            Text("Pagamento único pelo Pix. Você recebe um código pra colar aqui.", color = TextoSuave, fontSize = 12.5.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cartao).border(1.dp, CartaoBorda, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Já tenho um código", color = Color.White, fontWeight = FontWeight.Bold)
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
        Spacer(Modifier.height(20.dp))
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
