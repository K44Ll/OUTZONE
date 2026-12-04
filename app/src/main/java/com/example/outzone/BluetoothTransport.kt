package com.example.outzone

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

data class PendingInvitation(val roomId: String, val maxPlayers: Int, val zoneMeters: Int)

class BluetoothTransport : GameTransport {
    companion object { val SERVICE_UUID: UUID = UUID.fromString("7e1b0f68-4cc2-4d7c-9a77-6a28b8a4d901") }

    var onInvite: ((PendingInvitation) -> Unit)? = null
    var onAccepted: ((String) -> Unit)? = null
    var onState: ((String) -> Unit)? = null
    var onPosition: ((String, Float, Float) -> Unit)? = null
    var onConnectionChanged: ((Boolean) -> Unit)? = null

    private val executor = Executors.newCachedThreadPool()
    private val connections = CopyOnWriteArrayList<Connection>()
    private var serverSocket: BluetoothServerSocket? = null
    private var currentJoinConnection: Connection? = null

    fun startJoinListener(adapter: BluetoothAdapter?) {
        if (serverSocket != null || adapter == null) return
        executor.execute {
            try {
                serverSocket = adapter.listenUsingRfcommWithServiceRecord("OUTZONE", SERVICE_UUID)
                while (serverSocket != null) {
                    val socket = serverSocket?.accept() ?: break
                    val connection = Connection(socket)
                    currentJoinConnection = connection
                    connections.add(connection)
                    onConnectionChanged?.invoke(true)
                    executor.execute { connection.readLoop() }
                }
            } catch (_: Exception) { }
        }
    }

    fun invite(device: BluetoothDevice, roomId: String, maxPlayers: Int, zoneMeters: Int) {
        executor.execute {
            try {
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                val connection = Connection(socket)
                connections.add(connection)
                connection.write("INVITE|$roomId|$maxPlayers|$zoneMeters")
                onConnectionChanged?.invoke(true)
                connection.readLoop()
            } catch (_: Exception) { onConnectionChanged?.invoke(false) }
        }
    }

    override fun acceptInvite(playerName: String) {
        currentJoinConnection?.write("ACCEPT|${GameProtocol.encodeName(playerName)}")
    }

    override fun broadcast(message: String) {
        connections.forEach { it.write(message) }
    }

    override fun sendPosition(name: String, x: Float, y: Float) {
        connections.firstOrNull()?.write("POS|${GameProtocol.encodeName(name)}|$x|$y")
    }

    override fun stop() {
        try { serverSocket?.close() } catch (_: Exception) { }
        serverSocket = null
        connections.forEach { it.close() }
        connections.clear()
        currentJoinConnection = null
    }

    private inner class Connection(private val socket: BluetoothSocket) {
        private val writer = OutputStreamWriter(socket.outputStream, Charsets.UTF_8)

        @Synchronized fun write(message: String) {
            try { writer.write(message); writer.write("\n"); writer.flush() } catch (_: Exception) { close() }
        }

        fun readLoop() {
            try {
                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (true) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("INVITE|") -> {
                            val p = line.split('|')
                            if (p.size >= 4) onInvite?.invoke(PendingInvitation(p[1], p[2].toIntOrNull() ?: 6, p[3].toIntOrNull() ?: 250))
                        }
                        line.startsWith("ACCEPT|") -> onAccepted?.invoke(GameProtocol.decodeName(line.substringAfter('|')))
                        line.startsWith("STATE|") -> onState?.invoke(line)
                        line.startsWith("POS|") -> {
                            val p = line.split('|')
                            if (p.size >= 4) onPosition?.invoke(GameProtocol.decodeName(p[1]), p[2].toFloatOrNull() ?: .5f, p[3].toFloatOrNull() ?: .5f)
                        }
                    }
                }
            } catch (_: Exception) { }
            finally { connections.remove(this); onConnectionChanged?.invoke(connections.isNotEmpty()) }
        }

        fun close() { try { socket.close() } catch (_: Exception) { } }
    }
}
