package com.example.outzone

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

data class WifiPeer(val name: String, val host: String, val port: Int)

class WifiTransport(context: Context) : GameTransport {
    companion object { private const val SERVICE_TYPE = "_outzone._tcp." }

    var onPeer: ((WifiPeer) -> Unit)? = null
    var onInvite: ((PendingInvitation) -> Unit)? = null
    var onAccepted: ((String) -> Unit)? = null
    var onState: ((String) -> Unit)? = null
    var onPosition: ((String, Float, Float) -> Unit)? = null

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val executor = Executors.newCachedThreadPool()
    private val connections = CopyOnWriteArrayList<Connection>()
    private var serverSocket: ServerSocket? = null
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    private var currentJoinConnection: Connection? = null

    fun startHost(roomId: String, maxPlayers: Int, zoneMeters: Int) {
        if (serverSocket != null) return
        executor.execute {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val service = NsdServiceInfo().apply {
                    serviceName = "OUTZONE-$roomId"
                    serviceType = SERVICE_TYPE
                    port = server.localPort
                }
                registration = object : NsdManager.RegistrationListener {
                    override fun onServiceRegistered(info: NsdServiceInfo) = Unit
                    override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
                    override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                }
                nsd.registerService(service, NsdManager.PROTOCOL_DNS_SD, registration)
                while (!server.isClosed) {
                    val connection = Connection(server.accept())
                    connections.add(connection)
                    connection.write("INVITE|$roomId|$maxPlayers|$zoneMeters")
                    executor.execute { connection.readLoop() }
                }
            } catch (_: Exception) { }
        }
    }

    fun startDiscovery() {
        if (discovery != null) return
        discovery = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { discovery = null }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { discovery = null }
            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceType == SERVICE_TYPE) resolve(info)
            }
            override fun onServiceLost(info: NsdServiceInfo) = Unit
        }
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discovery)
    }

    private fun resolve(info: NsdServiceInfo) {
        nsd.resolveService(info, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                val host = serviceInfo.host?.hostAddress ?: return
                onPeer?.invoke(WifiPeer(serviceInfo.serviceName, host, serviceInfo.port))
            }
        })
    }

    fun connect(peer: WifiPeer) {
        executor.execute {
            try {
                val connection = Connection(Socket(peer.host, peer.port))
                currentJoinConnection = connection
                connections.add(connection)
                executor.execute { connection.readLoop() }
            } catch (_: Exception) { }
        }
    }

    override fun acceptInvite(playerName: String) { currentJoinConnection?.write("ACCEPT|${GameProtocol.encodeName(playerName)}") }
    override fun broadcast(message: String) { connections.forEach { it.write(message) } }
    override fun sendPosition(name: String, x: Float, y: Float) { connections.firstOrNull()?.write("POS|${GameProtocol.encodeName(name)}|$x|$y") }

    override fun stop() {
        try { serverSocket?.close() } catch (_: Exception) { }
        serverSocket = null
        try { registration?.let { nsd.unregisterService(it) } } catch (_: Exception) { }
        registration = null
        try { discovery?.let { nsd.stopServiceDiscovery(it) } } catch (_: Exception) { }
        discovery = null
        connections.forEach { it.close() }
        connections.clear()
        currentJoinConnection = null
    }

    private inner class Connection(private val socket: Socket) {
        private val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
        @Synchronized fun write(message: String) {
            try { writer.write(message); writer.write("\n"); writer.flush() } catch (_: Exception) { close() }
        }
        fun readLoop() {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (true) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("INVITE|") -> line.split('|').takeIf { it.size >= 4 }?.let { onInvite?.invoke(PendingInvitation(it[1], it[2].toIntOrNull() ?: 6, it[3].toIntOrNull() ?: 250)) }
                        line.startsWith("ACCEPT|") -> onAccepted?.invoke(GameProtocol.decodeName(line.substringAfter('|')))
                        line.startsWith("STATE|") -> onState?.invoke(line)
                        line.startsWith("POS|") -> line.split('|').takeIf { it.size >= 4 }?.let { onPosition?.invoke(GameProtocol.decodeName(it[1]), it[2].toFloatOrNull() ?: .5f, it[3].toFloatOrNull() ?: .5f) }
                    }
                }
            } catch (_: Exception) { } finally { connections.remove(this) }
        }
        fun close() { try { socket.close() } catch (_: Exception) { } }
    }
}
