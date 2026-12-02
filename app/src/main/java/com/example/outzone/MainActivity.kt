package com.example.outzone

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Void = Color(0xFF080B0D)
private val Panel = Color(0xFF11171A)
private val Signal = Color(0xFFB7F34A)
private val Muted = Color(0xFF9AA7A9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OutzoneTheme { HomeScreen() } }
    }
}

@Composable
private fun OutzoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.darkColorScheme(
            background = Void,
            surface = Panel,
            primary = Signal,
            onPrimary = Void,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun HomeScreen() {
    val context = LocalContext.current

    Surface(modifier = Modifier.fillMaxSize(), color = Void) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp)) {
            // Pequenos marcadores dão ao fundo uma linguagem de mapa/grade sem depender de imagens.
            Text("+     ·      +\n   ·       ·\n·      +       ·", color = Signal.copy(alpha = .08f), fontSize = 28.sp,
                lineHeight = 54.sp, modifier = Modifier.align(Alignment.TopEnd).alpha(.8f))

            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(Signal, RoundedCornerShape(50)))
                        Spacer(Modifier.size(9.dp))
                        Text("LOCAL MULTIPLAYER", color = Signal, fontSize = 11.sp, letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(68.dp))
                    Text("OUTZONE", color = Color.White, fontSize = 48.sp, letterSpacing = 5.sp,
                        fontWeight = FontWeight.Black)
                    Text("STAY IN. STAY HIDDEN.", color = Muted, fontSize = 13.sp,
                        letterSpacing = 3.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(22.dp))
                    Text("O mundo real é o seu campo de jogo.", color = Color.White.copy(alpha = .82f),
                        fontSize = 16.sp)
                }

                Column {
                    StatusCard()
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { Toast.makeText(context, "Criação de partida em breve", Toast.LENGTH_SHORT).show() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Void)
                    ) { Text("CRIAR PARTIDA", fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { Toast.makeText(context, "Busca por partidas em breve", Toast.LENGTH_SHORT).show() },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .25f))
                    ) { Text("ENTRAR EM PARTIDA", fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }
                    Spacer(Modifier.height(20.dp))
                    Text("As regras da partida são definidas pelo anfitrião.", color = Muted, fontSize = 12.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun StatusCard() {
    Row(modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp))
        .border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(10.dp)).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).background(Signal, RoundedCornerShape(50)))
        Spacer(Modifier.size(12.dp))
        Column {
            Text("PRONTO PARA SAIR DA ZONA", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                letterSpacing = .8.sp)
            Spacer(Modifier.height(3.dp))
            Text("Ative localização e Bluetooth ao iniciar uma partida", color = Muted, fontSize = 11.sp)
        }
    }
}
