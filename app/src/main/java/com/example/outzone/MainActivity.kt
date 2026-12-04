package com.example.outzone

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

val Ink = Color(0xFF0B0D10)
val SurfaceDark = Color(0xFF171B22)
val Slate = Color(0xFF343C48)
val Orange = Color(0xFFFF6B35)
val Red = Color(0xFFEF4444)
val Snow = Color(0xFFF1F5F9)
val Steel = Color(0xFF929BA8)

private enum class Screen { HOME, HOST, JOIN, GAME }
private enum class ConnectionMode { BLUETOOTH, WIFI }

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf(Screen.HOME)
    private var requestedFlow by mutableStateOf<Screen?>(null)
    private val gameSession by lazy { GameSession(this) }
    private val transport = BluetoothTransport()
    private val wifiTransport by lazy { WifiTransport(this) }
    private val wifiPeers = mutableStateListOf<WifiPeer>()
    private var pendingInvitation by mutableStateOf<PendingInvitation?>(null)
    private var requestedMode by mutableStateOf(ConnectionMode.BLUETOOTH)
    private val shakeDetector = ShakeDetector { if (BuildConfig.DEBUG) gameSession.toggleDebug() }
    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) continueFlow()
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { if (bluetoothEnabled()) continueFlow() }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { screen = Screen.JOIN }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transport.onInvite = { invitation -> runOnUiThread { pendingInvitation = invitation } }
        transport.onAccepted = { name -> runOnUiThread { gameSession.addRemotePlayer(name) } }
        transport.onState = { message -> runOnUiThread { GameProtocol.decodeState(message)?.let { gameSession.applyRemoteState(it) } } }
        transport.onPosition = { name, x, y -> runOnUiThread { gameSession.updatePlayerByName(name, x, y) } }
        wifiTransport.onPeer = { peer -> runOnUiThread { if (wifiPeers.none { it.name == peer.name }) wifiPeers.add(peer) } }
        wifiTransport.onInvite = { invitation -> runOnUiThread { pendingInvitation = invitation } }
        wifiTransport.onAccepted = { name -> runOnUiThread { gameSession.addRemotePlayer(name) } }
        wifiTransport.onState = { message -> runOnUiThread { GameProtocol.decodeState(message)?.let { gameSession.applyRemoteState(it) } } }
        wifiTransport.onPosition = { name, x, y -> runOnUiThread { gameSession.updatePlayerByName(name, x, y) } }
        setContent { OutzoneTheme { AppContent() } }
    }

    override fun onResume() {
        super.onResume()
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensorManager.registerListener(shakeDetector, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        sensorManager.unregisterListener(shakeDetector)
        super.onPause()
    }

    private fun startFlow(target: Screen, mode: ConnectionMode = ConnectionMode.BLUETOOTH) {
        requestedFlow = target
        requestedMode = mode
        wifiPeers.clear()
        if (mode == ConnectionMode.WIFI) {
            continueFlow()
            return
        }
        if (!hasRequiredPermissions()) permissionLauncher.launch(requiredPermissions())
        else if (!bluetoothEnabled()) enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        else continueFlow()
    }

    private fun continueFlow() {
        screen = requestedFlow ?: Screen.HOME
        if (requestedMode == ConnectionMode.WIFI && screen == Screen.JOIN) wifiTransport.startDiscovery()
        if (requestedMode == ConnectionMode.BLUETOOTH && screen == Screen.JOIN) transport.startJoinListener(bluetoothAdapter())
        if (screen == Screen.JOIN && bluetoothEnabled()) {
            discoverableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
            })
        }
    }

    private fun bluetoothAdapter(): BluetoothAdapter? = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private fun requiredPermissions(): Array<String> {
        val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_SCAN
            permissions += Manifest.permission.BLUETOOTH_CONNECT
            permissions += Manifest.permission.BLUETOOTH_ADVERTISE
        }
        return permissions.toTypedArray()
    }

    private fun hasRequiredPermissions() = requiredPermissions().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun bluetoothEnabled(): Boolean {
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        return manager.adapter?.isEnabled == true
    }

    @Composable
    private fun AppContent() {
        val gameState by gameSession.state
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            when (screen) {
                Screen.HOME -> HomeScreen(
                    onHostBluetooth = { startFlow(Screen.HOST, ConnectionMode.BLUETOOTH) },
                    onJoinBluetooth = { startFlow(Screen.JOIN, ConnectionMode.BLUETOOTH) },
                    onHostWifi = { startFlow(Screen.HOST, ConnectionMode.WIFI) },
                    onJoinWifi = { startFlow(Screen.JOIN, ConnectionMode.WIFI) }
                )
                Screen.HOST -> HostScreen(mode = requestedMode, wifiTransport = wifiTransport, connectedPlayerNames = gameState.players.filterNot { it.isHost }.map { it.name }, onBack = { activeTransport().stop(); screen = Screen.HOME }, onInvite = { device, maxPlayers, zoneMeters -> transport.invite(device, "OUTZONE", maxPlayers, zoneMeters) }, onStartGame = { maxPlayers, zoneMeters, hideSeconds, seekerName -> gameSession.configure(maxPlayers, hideSeconds, zoneMeters, seekerName); screen = Screen.GAME })
                Screen.JOIN -> JoinScreen(requestedMode, wifiPeers, pendingInvitation, onWifiConnect = { wifiTransport.connect(it) }, onAccept = { activeTransport().acceptInvite("Jogador"); pendingInvitation = null; screen = Screen.GAME }, onBack = { activeTransport().stop(); screen = Screen.HOME })
                Screen.GAME -> GameScreen(gameSession, activeTransport(), screen == Screen.GAME && requestedFlow == Screen.HOST, onBack = { activeTransport().stop(); screen = Screen.HOME })
            }
            if (BuildConfig.DEBUG) {
                Text(
                    "DEBUG",
                    color = Orange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Ink.copy(alpha = .92f), RoundedCornerShape(8.dp))
                        .border(1.dp, Orange, RoundedCornerShape(8.dp))
                        .clickable { gameSession.toggleDebug() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
                if (gameState.debugOpen) DebugPanel(gameSession, Modifier.fillMaxSize().padding(12.dp))
            }
        }
    }

    private fun activeTransport(): GameTransport = if (requestedMode == ConnectionMode.WIFI) wifiTransport else transport
}

@Composable
private fun OutzoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.darkColorScheme(
            background = Ink, surface = SurfaceDark, primary = Orange, onPrimary = Snow,
            secondary = Slate, error = Red, onBackground = Snow, onSurface = Snow
        ), content = content
    )
}

@Composable
private fun HomeScreen(onHostBluetooth: () -> Unit, onJoinBluetooth: () -> Unit, onHostWifi: () -> Unit, onJoinWifi: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Ink) {
        Box(Modifier.fillMaxSize()) {
            HomeRadarBackdrop()
            Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(Orange, RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(10.dp))
                    Text("LOCAL MULTIPLAYER", color = Orange, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(48.dp))
                Text("OUTZONE", color = Snow, fontSize = 48.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Black)
                Text("STAY IN. STAY HIDDEN.", color = Steel, fontSize = 12.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(28.dp))
                Text("Transforme o mundo real no seu campo de jogo.", color = Snow.copy(alpha = .88f), fontSize = 17.sp)
                Spacer(Modifier.height(10.dp))
                Text("Crie uma zona, encontre sua equipe e fique fora do radar.", color = Steel, fontSize = 13.sp)
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth().background(Ink.copy(alpha = .72f), RoundedCornerShape(12.dp)).border(1.dp, Slate.copy(alpha = .65f), RoundedCornerShape(12.dp)).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    HomeMetric("MODE", "LOCAL")
                    HomeMetric("LINK", "BLUETOOTH")
                    HomeMetric("FIELD", "GPS")
                }
            }
            Column {
                InfoCard("GPS + BLUETOOTH", "Partidas locais, coordenadas por um anfitrião")
                Spacer(Modifier.height(16.dp))
                Button(onClick = onHostBluetooth, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Snow)) {
                    Text("CRIAR VIA BLUETOOTH", fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onJoinBluetooth, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Slate), colors = ButtonDefaults.outlinedButtonColors(contentColor = Snow)) {
                    Text("ENTRAR VIA BLUETOOTH", fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onHostWifi, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Orange), colors = ButtonDefaults.outlinedButtonColors(contentColor = Orange)) {
                        Text("HOST WI-FI", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onJoinWifi, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Orange), colors = ButtonDefaults.outlinedButtonColors(contentColor = Orange)) {
                        Text("ENTRAR WI-FI", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("Permissões de localização e Bluetooth serão solicitadas ao iniciar.", color = Steel, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            }
        }
    }
}

@Composable
private fun HomeMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Steel, fontSize = 9.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Orange, fontSize = 10.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun HomeRadarBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width * .78f, size.height * .18f)
        val radius = size.minDimension * .48f
        for (ring in 1..5) drawCircle(Orange.copy(alpha = .04f + ring * .008f), radius * ring / 5f, center, style = Stroke(width = 1.2f))
        drawLine(Orange.copy(alpha = .12f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1f)
        drawLine(Orange.copy(alpha = .12f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1f)
        drawArc(Orange.copy(alpha = .08f), -40f, 34f, true, topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2f, radius * 2f))
        drawLine(Orange.copy(alpha = .52f), center, Offset(center.x + radius * .7f, center.y - radius * .5f), 2f, StrokeCap.Round)
        drawCircle(Orange, 4f, center)
        drawCircle(Red.copy(alpha = .75f), 3f, Offset(center.x + radius * .38f, center.y + radius * .12f))
    }
}

@Composable
private fun HostScreen(mode: ConnectionMode, wifiTransport: WifiTransport, connectedPlayerNames: List<String>, onBack: () -> Unit, onInvite: (BluetoothDevice, Int, Int) -> Unit, onStartGame: (Int, Int, Int, String) -> Unit) {
    var maxPlayers by remember { mutableStateOf(6) }
    var zoneSize by remember { mutableStateOf(250) }
    var started by remember { mutableStateOf(false) }
    val context = LocalContext.current
    ScreenScaffold("CRIAR PARTIDA", "Configure a zona e convide quem estiver por perto.", onBack) {
        if (!started) {
            SettingCard("JOGADORES", "Quantas pessoas podem entrar") { Stepper(maxPlayers, 2..16, suffix = " players") { maxPlayers = it } }
            Spacer(Modifier.height(12.dp))
            SettingCard("TAMANHO DA ZONA", "Raio aproximado da área de jogo") { Stepper(zoneSize, 50..1000, 50, " m") { zoneSize = it } }
            Spacer(Modifier.height(20.dp))
            Button(onClick = { started = true }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                Text("ABRIR SALA E PROCURAR", fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("O host controla as configurações da partida.", color = Steel, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else HostLobby(mode, wifiTransport, connectedPlayerNames, maxPlayers, zoneSize, context, onInvite, onStartGame)
    }
}

@Composable
private fun HostLobby(mode: ConnectionMode, wifiTransport: WifiTransport, connectedPlayerNames: List<String>, maxPlayers: Int, zoneSize: Int, context: Context, onInvite: (BluetoothDevice, Int, Int) -> Unit, onStartGame: (Int, Int, Int, String) -> Unit) {
    val devices = remember { mutableStateListOf<BluetoothDevice>() }
    val invitedAddresses = remember { mutableStateListOf<String>() }
    val adapter = remember { (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter }
    var scanning by remember { mutableStateOf(false) }
    var hideSeconds by remember { mutableStateOf(60) }
    var seekerName by remember { mutableStateOf("") }
    if (mode == ConnectionMode.WIFI) {
        androidx.compose.runtime.DisposableEffect(maxPlayers, zoneSize) {
            wifiTransport.startHost("LOCAL", maxPlayers, zoneSize)
            onDispose { }
        }
    }
    androidx.compose.runtime.LaunchedEffect(connectedPlayerNames) {
        if (mode == ConnectionMode.WIFI && seekerName.isBlank() && connectedPlayerNames.isNotEmpty()) seekerName = connectedPlayerNames.first()
    }
    DisposableEffect(adapter) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (BluetoothDevice.ACTION_FOUND == intent.action) {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    else @Suppress("DEPRECATION") { intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) }
                    if (device != null && devices.none { it.address == device.address }) devices.add(device)
                } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED == intent.action) scanning = false
            }
        }
        val filter = IntentFilter().apply { addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        else @Suppress("DEPRECATION") { context.registerReceiver(receiver, filter) }
        try {
            if (adapter != null) adapter.bondedDevices.forEach { device -> if (devices.none { it.address == device.address }) devices.add(device) }
        } catch (_: SecurityException) { }
        onDispose { context.unregisterReceiver(receiver); adapter?.cancelDiscovery() }
    }
    Column {
        InfoCard("SALA ABERTA", "$maxPlayers jogadores  •  zona de ${zoneSize} m")
        Spacer(Modifier.height(16.dp)); Text("DISPOSITIVOS POR PERTO", color = Steel, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(10.dp))
        if (devices.isEmpty()) EmptyState(if (scanning) "Procurando jogadores..." else "Toque em procurar para encontrar quem está aguardando convite.")
        else LazyColumn(Modifier.height(190.dp)) { items(devices, key = { it.address }) { device -> DeviceRow(device, invitedAddresses.contains(device.address)) { if (!invitedAddresses.contains(device.address)) { invitedAddresses.add(device.address); onInvite(device, maxPlayers, zoneSize) } } } }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { devices.clear(); scanning = true; adapter?.cancelDiscovery(); adapter?.startDiscovery() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
            Text(if (scanning) "PROCURANDO..." else "PROCURAR JOGADORES", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(12.dp))
        SettingCard("TEMPO PARA SE ESCONDER", "O cronômetro começa ao iniciar") {
            Stepper(hideSeconds, 30..300, 30, " s") { hideSeconds = it }
        }
        Spacer(Modifier.height(12.dp))
        SettingCard("PEGADOR", "Escolha antes de começar") {
            OutlinedButton(onClick = {
                val names = devices.map(::deviceLabel)
                if (names.isNotEmpty()) seekerName = names[(names.indexOf(seekerName) + 1) % names.size]
            }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Slate), enabled = devices.isNotEmpty()) {
                Text(seekerName.ifBlank { "Aguardando jogador" }, color = if (seekerName.isBlank()) Steel else Red)
            }
        }
        Spacer(Modifier.height(14.dp))
        val hasPlayer = if (mode == ConnectionMode.WIFI) connectedPlayerNames.isNotEmpty() else invitedAddresses.isNotEmpty()
        val canStart = hasPlayer && seekerName.isNotBlank()
        Button(onClick = { onStartGame(maxPlayers, zoneSize, hideSeconds, seekerName) }, enabled = canStart, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange, disabledContainerColor = Slate, disabledContentColor = Steel)) {
            Text("INICIAR PARTIDA", fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        if (BuildConfig.DEBUG) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { onStartGame(maxPlayers, zoneSize, hideSeconds, "Mock 02") }, modifier = Modifier.fillMaxWidth().height(44.dp), border = BorderStroke(1.dp, Orange)) {
                Text("SIMULAR COM MOCK PLAYERS", color = Orange, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(if (canStart) "${invitedAddresses.size} jogador(es) convidado(s)." else "Convide pelo menos um jogador antes de iniciar.", color = if (canStart) Orange else Steel, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp)); Text("Deixe o convidado na tela ‘Entrar em partida’ para ficar visível.", color = Steel, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun JoinScreen(mode: ConnectionMode, wifiPeers: List<WifiPeer>, invitation: PendingInvitation?, onWifiConnect: (WifiPeer) -> Unit, onAccept: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold("ENTRAR EM PARTIDA", "Fique visível para o host e aguarde um convite.", onBack) {
        if (mode == ConnectionMode.WIFI) {
            InfoCard("WI-FI LOCAL", if (wifiPeers.isEmpty()) "Procurando salas nesta rede..." else "Salas encontradas nesta rede")
            Spacer(Modifier.height(12.dp))
            wifiPeers.forEach { peer ->
                OutlinedButton(onClick = { onWifiConnect(peer) }, modifier = Modifier.fillMaxWidth().height(48.dp), border = BorderStroke(1.dp, Orange), colors = ButtonDefaults.outlinedButtonColors(contentColor = Orange)) {
                    Text("CONECTAR A ${peer.name}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (invitation != null) {
            InfoCard("CONVITE RECEBIDO", "Sala ${invitation.roomId} • zona de ${invitation.zoneMeters} m")
            Spacer(Modifier.height(14.dp))
            Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                Text("ACEITAR CONVITE", fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            }
        } else {
            InfoCard("AGUARDANDO CONVITE", "Seu dispositivo está visível por até 5 minutos")
        }
        Spacer(Modifier.height(16.dp)); EmptyState("Você aparecerá na busca do host quando ele procurar jogadores.")
        Spacer(Modifier.height(18.dp)); Text("Mantenha o Bluetooth ligado e permaneça nesta tela.", color = Steel, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScreenScaffold(title: String, subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Ink) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("OUTZONE", color = Snow, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("FIELD CONTROL // LOCAL", color = Steel, fontSize = 9.sp, letterSpacing = .8.sp)
            }
            Spacer(Modifier.height(18.dp))
            Text("‹  VOLTAR", color = Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
            Spacer(Modifier.height(32.dp)); Text(title, color = Snow, fontSize = 28.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp)); Text(subtitle, color = Steel, fontSize = 14.sp); Spacer(Modifier.height(28.dp)); content()
        }
    }
}

@Composable
private fun SettingCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(12.dp)).border(1.dp, Slate, RoundedCornerShape(12.dp)).padding(16.dp)) {
        Text(title, color = Snow, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp); Spacer(Modifier.height(4.dp)); Text(subtitle, color = Steel, fontSize = 12.sp); Spacer(Modifier.height(14.dp)); content()
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, step: Int = 1, suffix: String, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedButton(onClick = { onChange((value - step).coerceAtLeast(range.first)) }, Modifier.size(46.dp), contentPadding = PaddingValues(0.dp), border = BorderStroke(1.dp, Slate)) { Text("−", fontSize = 22.sp, color = Snow) }
        Text("$value$suffix", color = Orange, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = { onChange((value + step).coerceAtMost(range.last)) }, Modifier.size(46.dp), contentPadding = PaddingValues(0.dp), border = BorderStroke(1.dp, Slate)) { Text("+", fontSize = 22.sp, color = Snow) }
    }
}

@Composable
private fun InfoCard(title: String, detail: String) {
    Row(Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(12.dp)).border(1.dp, Slate, RoundedCornerShape(12.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(Orange, RoundedCornerShape(3.dp))); Spacer(Modifier.width(12.dp)); Column { Text(title, color = Snow, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .9.sp); Spacer(Modifier.height(4.dp)); Text(detail, color = Steel, fontSize = 12.sp) }
    }
}

@Composable
private fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(12.dp)).padding(24.dp), contentAlignment = Alignment.Center) { Text(text, color = Steel, fontSize = 13.sp, textAlign = TextAlign.Center) }
}

@Composable
private fun DeviceRow(device: BluetoothDevice, invited: Boolean, onInvite: () -> Unit) {
    val name = deviceLabel(device)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Orange, RoundedCornerShape(50))); Spacer(Modifier.width(10.dp)); Text(name, color = Snow, modifier = Modifier.weight(1f), fontSize = 14.sp)
        OutlinedButton(onClick = onInvite, enabled = !invited, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), border = BorderStroke(1.dp, if (invited) Slate else Orange)) { Text(if (invited) "CONVIDADO" else "CONVIDAR", color = if (invited) Steel else Orange, fontSize = 10.sp) }
    }
}

private fun deviceLabel(device: BluetoothDevice): String = try {
    device.name?.takeIf { it.isNotBlank() } ?: "Dispositivo ${device.address.takeLast(5)}"
} catch (_: SecurityException) {
    "Dispositivo OUTZONE"
}
