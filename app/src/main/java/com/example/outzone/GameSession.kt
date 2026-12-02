package com.example.outzone

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import android.location.Location
import kotlin.math.cos
import kotlin.math.sqrt

class GameSession {
    val state: MutableState<GameState> = mutableStateOf(GameState())
    private var originLatitude: Double? = null
    private var originLongitude: Double? = null

    fun configure(maxPlayers: Int, hideSeconds: Int, zoneMeters: Int) {
        state.value = state.value.copy(maxPlayers = maxPlayers, hideSeconds = hideSeconds, zoneMeters = zoneMeters, secondsLeft = hideSeconds)
    }

    fun tick() {
        val current = state.value
        if (!current.running || current.phase == GamePhase.FINISHED) return
        if (current.secondsLeft > 0) {
            state.value = current.copy(secondsLeft = current.secondsLeft - 1)
        } else {
            advancePhase()
        }
    }

    fun advancePhase() {
        val current = state.value
        val next = when (current.phase) {
            GamePhase.HIDING -> current.copy(phase = GamePhase.STATIC_ZONE, secondsLeft = 120)
            GamePhase.STATIC_ZONE -> current.copy(phase = GamePhase.WARNING_1, secondsLeft = 30)
            GamePhase.WARNING_1 -> current.copy(phase = GamePhase.CLOSING_1, secondsLeft = 45)
            GamePhase.CLOSING_1 -> current.copy(phase = GamePhase.WARNING_2, secondsLeft = 30, zoneStep = 1, safeRadius = .27f, nextRadius = .19f)
            GamePhase.WARNING_2 -> current.copy(phase = GamePhase.CLOSING_2, secondsLeft = 45)
            GamePhase.CLOSING_2 -> current.copy(phase = GamePhase.WARNING_3, secondsLeft = 30, zoneStep = 2, safeRadius = .19f, nextRadius = .11f)
            GamePhase.WARNING_3 -> current.copy(phase = GamePhase.CLOSING_3, secondsLeft = 45)
            GamePhase.CLOSING_3 -> current.copy(phase = GamePhase.FINISHED, secondsLeft = 0, zoneStep = 3, safeRadius = .11f, nextRadius = .05f)
            GamePhase.FINISHED -> current
        }
        state.value = next.copy(eventLog = (listOf("Fase avançada: ${next.phase.label}") + next.eventLog).take(8)).refreshMarks()
    }

    fun addMockPlayer() {
        val current = state.value
        if (current.players.size >= current.maxPlayers) return
        val nextId = (current.players.maxOfOrNull { it.id } ?: 0) + 1
        val newPlayer = MockPlayer(nextId, "Mock ${nextId.toString().padStart(2, '0')}", .18f + (nextId % 5) * .15f, .22f + (nextId % 4) * .16f)
        state.value = current.copy(players = current.players + newPlayer, eventLog = (listOf("$newPlayer entrou na partida") + current.eventLog).take(8))
    }

    fun removeLastMock() {
        val current = state.value
        val removable = current.players.lastOrNull { !it.isHost }
        if (removable != null) state.value = current.copy(players = current.players.filterNot { it.id == removable.id }, eventLog = (listOf("${removable.name} saiu da partida") + current.eventLog).take(8))
    }

    fun movePlayer(id: Int, x: Float, y: Float) {
        state.value = state.value.copy(players = state.value.players.map { if (it.id == id) it.copy(x = x.coerceIn(.05f, .95f), y = y.coerceIn(.05f, .95f)) else it }).refreshMarks()
    }

    fun updateLocalLocation(location: Location) {
        if (originLatitude == null || originLongitude == null) {
            originLatitude = location.latitude
            originLongitude = location.longitude
        }
        val latitudeScale = 111_320.0
        val longitudeScale = latitudeScale * cos(Math.toRadians(location.latitude))
        val halfMap = state.value.zoneMeters.toDouble().coerceAtLeast(50.0)
        val x = .5 + ((location.longitude - originLongitude!!) * longitudeScale) / (halfMap * 2.0)
        val y = .5 - ((location.latitude - originLatitude!!) * latitudeScale) / (halfMap * 2.0)
        movePlayer(1, x.toFloat(), y.toFloat())
    }

    fun setHost(id: Int) {
        state.value = state.value.copy(players = state.value.players.map { it.copy(isHost = it.id == id) }, eventLog = listOf("Host alterado manualmente") + state.value.eventLog)
    }

    fun setSeeker(id: Int) {
        state.value = state.value.copy(players = state.value.players.map { it.copy(isSeeker = it.id == id) }, eventLog = listOf("Pegador alterado manualmente") + state.value.eventLog)
    }

    fun toggleDebug() { state.value = state.value.copy(debugOpen = !state.value.debugOpen) }
    fun setDebug(open: Boolean) { state.value = state.value.copy(debugOpen = open) }
    fun adjustTimer(amount: Int) { state.value = state.value.copy(secondsLeft = (state.value.secondsLeft + amount).coerceAtLeast(0)) }
    fun forcePhase(phase: GamePhase) { state.value = state.value.copy(phase = phase, secondsLeft = 30).refreshMarks() }
    fun forceMark(id: Int) { state.value = state.value.copy(players = state.value.players.map { if (it.id == id) it.copy(isMarked = !it.isMarked) else it }) }
    fun tagPlayer(id: Int) {
        val player = state.value.players.firstOrNull { it.id == id } ?: return
        state.value = state.value.copy(
            players = state.value.players.map { if (it.id == id) it.copy(isCaught = true) else it },
            eventLog = (listOf("${player.name} foi marcado como PEGADOR") + state.value.eventLog).take(8)
        )
    }

    private fun GameState.refreshMarks(): GameState = copy(players = players.map { player ->
        val distance = sqrt((player.x - .5f) * (player.x - .5f) + (player.y - .5f) * (player.y - .5f))
        player.copy(isMarked = distance > safeRadius)
    })
}
