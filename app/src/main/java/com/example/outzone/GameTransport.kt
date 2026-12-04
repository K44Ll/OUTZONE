package com.example.outzone

interface GameTransport {
    fun acceptInvite(playerName: String)
    fun broadcast(message: String)
    fun sendPosition(name: String, x: Float, y: Float)
    fun stop()
}
