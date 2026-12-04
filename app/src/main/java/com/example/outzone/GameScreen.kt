package com.example.outzone

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

private val MapDark = Color(0xFF10151B)

@Composable
fun GameScreen(session: GameSession, transport: GameTransport, isHost: Boolean, localPlayerName: String = if (isHost) "Você" else "Jogador", onBack: () -> Unit) {
    val state by session.state
    var radarAngle by remember { mutableStateOf(0f) }
    val context = LocalContext.current
    val animatedSafeRadius by animateFloatAsState(targetValue = state.safeRadius, animationSpec = tween(durationMillis = 12000), label = "jammer-safe-zone")
    LaunchedEffect(state.running) {
        while (state.running) {
            delay(1000)
            session.tick()
        }
    }
    LaunchedEffect(state, isHost) {
        if (isHost) {
            transport.broadcast(GameProtocol.encodeState(state))
        } else {
            state.players.firstOrNull { it.name == localPlayerName }?.let { transport.sendPosition(localPlayerName, it.x, it.y) }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(45)
            radarAngle = (radarAngle + 2.2f) % 360f
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager
        val listener = LocationListener { location -> session.updateLocalLocation(location, localPlayerName) }
        val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasLocation) {
            try {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, listener)
                manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 1f, listener)
            } catch (_: SecurityException) { }
        }
        onDispose { manager.removeUpdates(listener) }
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(Modifier.fillMaxSize()) {
            GameHeader(state, onBack) { if (BuildConfig.DEBUG) session.toggleDebug() }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                GameMap(state, session, radarAngle, animatedSafeRadius, localPlayerName)
            }
            if (state.outcome != GameOutcome.RUNNING) OutcomeBanner(state.outcome, state.winnerMessage)
            GameBottomBar(state, session)
        }
    }
}

@Composable
private fun GameHeader(state: GameState, onBack: () -> Unit, onDebug: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(SurfaceDark).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("‹", color = Orange, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onBack))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text("JAMMER DE GPS", color = Snow, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            Text(if (state.outcome == GameOutcome.RUNNING) state.phase.label else state.winnerMessage, color = if (state.outcome == GameOutcome.RUNNING) Orange else Red, fontSize = 10.sp, letterSpacing = .4.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("SYNC", color = Orange, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("LIVE", color = Steel, fontSize = 8.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.size(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(if (state.outcome == GameOutcome.RUNNING) formatTime(state.secondsLeft) else "FIM", color = Snow, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text("ETAPA ${state.zoneStep}/3", color = Steel, fontSize = 9.sp)
        }
        if (BuildConfig.DEBUG) {
            Spacer(Modifier.size(8.dp))
            Text("DEBUG", color = Orange, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onDebug).padding(6.dp))
        }
    }
}

@Composable
private fun GameMap(state: GameState, session: GameSession, radarAngle: Float, animatedSafeRadius: Float, localPlayerName: String = "Você") {
    Box(Modifier.fillMaxSize().background(MapDark, RoundedCornerShape(16.dp)).border(1.dp, Slate, RoundedCornerShape(16.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = animatedSafeRadius * minOf(size.width, size.height)
            val nextRadius = state.nextRadius * minOf(size.width, size.height)
            val radarRadius = minOf(size.width, size.height) * .48f
            for (i in 1..8) {
                val x = size.width * i / 9f
                drawLine(Slate.copy(alpha = .18f), Offset(x, 0f), Offset(x, size.height), 1f)
                val y = size.height * i / 9f
                drawLine(Slate.copy(alpha = .18f), Offset(0f, y), Offset(size.width, y), 1f)
            }
            drawRect(brush = Brush.radialGradient(listOf(Color(0xFF1E2A2D), MapDark), center, radarRadius * 1.35f))
            drawCircle(Color(0xFF26313A).copy(alpha = .72f), radius, center)
            drawCircle(Orange.copy(alpha = .12f), radius, center)
            drawCircle(Orange, radius, center, style = Stroke(width = 4f))
            for (ring in 1..4) drawCircle(Orange.copy(alpha = .10f), radarRadius * ring / 4f, center, style = Stroke(width = 1f))
            drawLine(Orange.copy(alpha = .20f), Offset(center.x - radarRadius, center.y), Offset(center.x + radarRadius, center.y), 1f)
            drawLine(Orange.copy(alpha = .20f), Offset(center.x, center.y - radarRadius), Offset(center.x, center.y + radarRadius), 1f)
            val sweepRadians = Math.toRadians(radarAngle.toDouble())
            val sweepEnd = Offset(center.x + cos(sweepRadians).toFloat() * radarRadius, center.y + sin(sweepRadians).toFloat() * radarRadius)
            drawArc(Orange.copy(alpha = .16f), radarAngle - 32f, 32f, true, topLeft = Offset(center.x - radarRadius, center.y - radarRadius), size = Size(radarRadius * 2f, radarRadius * 2f))
            drawLine(Orange.copy(alpha = .85f), center, sweepEnd, 2f, StrokeCap.Round)
            if (state.phase == GamePhase.WARNING_1 || state.phase == GamePhase.WARNING_2 || state.phase == GamePhase.WARNING_3) {
                drawCircle(Orange.copy(alpha = .8f), nextRadius, center, style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
            } else {
                drawCircle(Orange.copy(alpha = .45f), nextRadius, center, style = Stroke(width = 2f))
            }
            drawCircle(Snow, 5f, center)
            state.players.forEach { player ->
                val visible = player.name == localPlayerName || player.isSeeker || player.isCaught || player.isMarked
                if (visible) {
                    val position = Offset(player.x * size.width, player.y * size.height)
                    if (player.isMarked) drawCircle(Red.copy(alpha = .24f), 19f, position)
                    drawCircle(if (player.isCaught) Steel else if (player.isSeeker) Red else Orange, 10f, position)
                    drawCircle(Snow, 4f, position)
                    if (player.isHost) drawCircle(Snow, 15f, position, style = Stroke(width = 2f))
                    if (player.isCaught) drawCircle(Red, 15f, position, style = Stroke(width = 2f))
                }
            }
        }
        Row(Modifier.align(Alignment.TopStart).padding(14.dp).background(Ink.copy(alpha = .78f), RoundedCornerShape(7.dp)).padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(Orange, RoundedCornerShape(50))); Spacer(Modifier.size(6.dp)); Text("ÁREA SEGURA", color = Snow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text("PRÓXIMO OLHO", color = Orange, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp))
        state.players.filter { it.isMarked }.forEach { player ->
            Text("! ${player.name}", color = Red, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = (24 + state.players.indexOf(player) * 22).dp))
        }
        PlayerList(state, session, localPlayerName, Modifier.align(Alignment.TopEnd).padding(top = 108.dp, end = 12.dp))
    }
}

@Composable
private fun PlayerList(state: GameState, session: GameSession, localPlayerName: String, modifier: Modifier) {
    val localPlayer = state.players.firstOrNull { it.name == localPlayerName }
    Column(modifier.width(174.dp).heightIn(max = 250.dp).background(Ink.copy(alpha = .92f), RoundedCornerShape(12.dp)).border(1.dp, Slate, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text("PLAYERS  ${state.players.size}/${state.maxPlayers}", color = Snow, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Spacer(Modifier.height(5.dp))
        state.players.forEach { player ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(if (player.isCaught || player.isSeeker) Red else Orange, RoundedCornerShape(50)))
                Spacer(Modifier.size(5.dp))
                Column(Modifier.weight(1f)) {
                    Text(player.name, color = if (player.isCaught) Steel else Snow, fontSize = 10.sp, maxLines = 1)
                    Text(when { player.isCaught -> "PEGOU"; player.isMarked -> "FORA DA ZONA"; player.isHost -> "HOST"; player.isSeeker -> "PEGADOR"; else -> "ATIVO" }, color = if (player.isCaught || player.isMarked) Red else Steel, fontSize = 8.sp)
                }
                if (localPlayer?.isSeeker == true && !player.isSeeker && !player.isCaught) {
                    Text("TAG", color = Orange, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { session.tagPlayer(localPlayer.id, player.id) }.padding(3.dp))
                }
            }
        }
    }
}

@Composable
private fun GameBottomBar(state: GameState, session: GameSession) {
    Column(Modifier.fillMaxWidth().background(SurfaceDark).padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${state.players.size}/${state.maxPlayers} JOGADORES", color = Snow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(if (state.players.any { it.isMarked }) "ALGUÉM ESTÁ FORA DA ZONA" else "Todos dentro da área segura", color = if (state.players.any { it.isMarked }) Red else Steel, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (state.players.any { it.isMarked }) "ALERTA" else "RADAR OK", color = if (state.players.any { it.isMarked }) Red else Orange, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                if (BuildConfig.DEBUG) Text("DEBUG ATIVO", color = Steel, fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun OutcomeBanner(outcome: GameOutcome, message: String) {
    val accent = if (outcome == GameOutcome.SEEKER_WON) Red else Orange
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).background(accent.copy(alpha = .16f), RoundedCornerShape(10.dp)).border(1.dp, accent, RoundedCornerShape(10.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (outcome == GameOutcome.SEEKER_WON) "CAPTURA TOTAL" else "SOBREVIVENTES", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Spacer(Modifier.width(10.dp))
        Text(message, color = Snow, fontSize = 11.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun DebugPanel(session: GameSession, modifier: Modifier) {
    val state by session.state
    var selectedId by remember { mutableStateOf(state.players.firstOrNull()?.id ?: 1) }
    Column(modifier.background(Ink.copy(alpha = .97f), RoundedCornerShape(16.dp)).border(1.dp, Orange, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("MODO DE DESENVOLVEDOR", color = Orange, fontSize = 16.sp, fontWeight = FontWeight.Black); Text("Somente para testes locais", color = Steel, fontSize = 11.sp) }
            Text("×", color = Snow, fontSize = 26.sp, modifier = Modifier.clickable { session.setDebug(false) })
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f, fill = false)) {
            item {
                Text("PARTIDA", color = Steel, fontSize = 10.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("− 10s") { session.adjustTimer(-10) }
                    SmallButton("+ 10s") { session.adjustTimer(10) }
                    SmallButton("AVANÇAR") { session.advancePhase() }
                }
                Spacer(Modifier.height(10.dp)); Text("Fase: ${state.phase.label}  •  ${formatTime(state.secondsLeft)}", color = Snow, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp)); Text("JOGADORES MOCK", color = Steel, fontSize = 10.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SmallButton("+ ADICIONAR") { session.addMockPlayer() }; SmallButton("− REMOVER") { session.removeLastMock() } }
                Spacer(Modifier.height(12.dp))
            }
            items(state.players, key = { it.id }) { player ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${player.name}${if (player.isHost) " • HOST" else if (player.isSeeker) " • PEGADOR" else ""}", color = if (player.isMarked) Red else Snow, fontSize = 12.sp, modifier = Modifier.weight(1f).clickable { selectedId = player.id })
                    Text("HOST", color = Steel, fontSize = 9.sp, modifier = Modifier.clickable { session.setHost(player.id) }.padding(horizontal = 5.dp))
                    Text("PEGADOR", color = Red, fontSize = 9.sp, modifier = Modifier.clickable { session.setSeeker(player.id) }.padding(horizontal = 5.dp))
                    Text("MARCAR", color = Orange, fontSize = 9.sp, modifier = Modifier.clickable { session.forceMark(player.id) }.padding(start = 5.dp))
                }
            }
            item {
                Spacer(Modifier.height(10.dp)); Text("LOG INTERNO", color = Steel, fontSize = 10.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp))
                state.eventLog.forEach { Text("› $it", color = Steel, fontSize = 10.sp) }
            }
        }
        Spacer(Modifier.height(8.dp)); Text("Agite o aparelho novamente para fechar", color = Steel, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SmallButton(label: String, action: () -> Unit) {
    OutlinedButton(onClick = action, modifier = Modifier.height(34.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 9.dp, vertical = 0.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Slate), colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Snow)) { Text(label, fontSize = 10.sp) }
}

private fun formatTime(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)
