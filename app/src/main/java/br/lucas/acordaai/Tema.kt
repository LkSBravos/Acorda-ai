package br.lucas.acordaai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Noite = Color(0xFF0B1026)
val Noite2 = Color(0xFF1B2A6B)
val Cartao = Color(0xFF18224A)
val CartaoBorda = Color(0xFF2C3870)
val Sol = Color(0xFFFFB547)
val SolForte = Color(0xFFFF7A45)
val TextoSuave = Color(0xFFAEB8DA)
val Verde = Color(0xFF5EE6A8)
val Vermelho = Color(0xFFFF6B6B)

@Composable
fun AcordaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Sol,
            onPrimary = Noite,
            secondary = SolForte,
            background = Noite,
            surface = Cartao,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF232F60),
            onSurfaceVariant = TextoSuave,
            outline = CartaoBorda
        ),
        content = content
    )
}

@Composable
fun FundoNoite(content: @Composable BoxScope.() -> Unit) {
    val ceu = LocalCeu.current
    val topo by androidx.compose.animation.animateColorAsState(ceu.topo, androidx.compose.animation.core.tween(1500), label = "topo")
    val base by androidx.compose.animation.animateColorAsState(ceu.base, androidx.compose.animation.core.tween(1500), label = "base")
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to topo, 0.45f to base, 1f to androidx.compose.ui.graphics.lerp(base, Noite, 0.55f)))
    ) {
        FundoEstrelas(ceu.estrelas, Modifier.fillMaxSize())
        EfeitoCeu(ceu.efeito, Modifier.fillMaxSize())
        if (ceu.chuva) Chuva(Modifier.fillMaxSize(), 70)
        content()
    }
}
