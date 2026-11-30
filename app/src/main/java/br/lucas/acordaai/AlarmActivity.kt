package br.lucas.acordaai

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tela cheia que aparece por cima da tela bloqueada quando o alarme toca. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            AcordaTheme {
                TelaAlarme(
                    acordei = {
                        TrackingService.encerrar(this)
                        finish()
                    },
                    fechar = { finish() }
                )
            }
        }
    }
}

@Composable
fun TelaAlarme(acordei: () -> Unit, fechar: () -> Unit) {
    val t by TripBus.state.collectAsState()
    LaunchedEffect(t.ativa) { if (!t.ativa) fechar() }

    val anim = rememberInfiniteTransition(label = "pulso")
    val pulso by anim.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "p"
    )

    Box(
        Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        // fundo de "nascer do sol"
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Noite, Color(0xFF3A2368), SolForte.copy(alpha = 0.85f))))
            val c = center.copy(y = size.height * 0.36f)
            val base = size.minDimension * 0.18f
            for (i in 0..2) {
                val f = (pulso + i / 3f) % 1f
                drawCircle(Sol.copy(alpha = (1 - f) * 0.45f), radius = base + f * base * 1.8f, center = c)
            }
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE3A3), Sol), center = c, radius = base), radius = base, center = c)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Spacer(Modifier.height(260.dp))
            Text("ACORDA!", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black)
            Text(
                t.motivo ?: "Você está chegando no destino",
                color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center
            )
            t.cidadeAtual?.let {
                Text("Agora em: $it", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            }
            Text("Hora de arrumar as coisas 🎒", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = acordei,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Noite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
            ) { Text("ACORDEI", fontSize = 24.sp, fontWeight = FontWeight.Black) }
            Box(Modifier.size(8.dp))
        }
    }
}
