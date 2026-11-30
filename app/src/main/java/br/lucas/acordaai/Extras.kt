package br.lucas.acordaai

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

/** Ícones alternativos do app (troca o ícone na tela inicial). */
object IconeApp {
    val opcoes = listOf("IconePadrao" to "Noite", "IconeDia" to "Dia", "IconeAurora" to "Aurora", "IconePorDoSol" to "Pôr do sol")

    private fun comp(ctx: Context, nome: String) = ComponentName(ctx.packageName, "br.lucas.acordaai.$nome")

    fun atual(ctx: Context): String {
        val pm = ctx.packageManager
        for ((n, _) in opcoes) {
            val e = pm.getComponentEnabledSetting(comp(ctx, n))
            if (e == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return n
        }
        return "IconePadrao"
    }

    fun trocar(ctx: Context, nome: String) {
        val pm = ctx.packageManager
        // liga o novo antes de desligar os outros, pra o app nunca ficar sem ícone
        pm.setComponentEnabledSetting(comp(ctx, nome), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        opcoes.filter { it.first != nome }.forEach { (n, _) ->
            pm.setComponentEnabledSetting(comp(ctx, n), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}

/** Visuais dos jogos (Plus). */
object Skins {
    val capivara = MutableStateFlow(0) // 0 normal, 1 chapéu de palha
    val carta = MutableStateFlow(0)    // 0 azul, 1 dourado
    val coruja = MutableStateFlow(0)   // 0 marrom, 1 coruja-buraqueira

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("jogos", Context.MODE_PRIVATE)

    fun carregar(ctx: Context) {
        capivara.value = sp(ctx).getInt("skin_capivara", 0)
        carta.value = sp(ctx).getInt("skin_carta", 0)
        coruja.value = sp(ctx).getInt("skin_coruja", 0)
    }

    fun definir(ctx: Context, chave: String, v: Int) {
        sp(ctx).edit().putInt("skin_$chave", v).apply()
        carregar(ctx)
    }

    /** Valor que vale de verdade (sem Plus, sempre o visual padrão). */
    fun usar(f: MutableStateFlow<Int>) = if (Plus.ativo.value) f.value else 0
}

@Composable
fun DialogoVisual(j: Jogo, fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val cap by Skins.capivara.collectAsState()
    val car by Skins.carta.collectAsState()
    val cor by Skins.coruja.collectAsState()
    val (chave, opcoes, atual) = when (j) {
        Jogo.CAPIVARA -> Triple("capivara", listOf("Capivara clássica", "Capivara de chapéu de palha"), cap)
        Jogo.CORUJA -> Triple("coruja", listOf("Corujinha marrom", "Coruja-buraqueira"), cor)
        else -> Triple("carta", listOf("Verso azul", "Verso dourado"), car)
    }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Visual do jogo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!plus) ChamadaPlus("Os visuais especiais são do Plus")
                Chips(opcoes.mapIndexed { i, n -> n to ((if (plus) atual else 0) == i) }) { i ->
                    if (i > 0 && !plus) { fechar(); Plus.pedir() } else Skins.definir(ctx, chave, i)
                }
            }
        },
        confirmButton = { TextButton(onClick = fechar) { Text("Pronto", color = Sol) } },
        containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
    )
}
