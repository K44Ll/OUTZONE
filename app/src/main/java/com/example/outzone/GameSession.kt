package com.example.outzone

import android.content.Context
import android.location.Location
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlin.math.cos
import kotlin.math.sqrt

class GameSession(context: Context? = null) {
    private val store = context?.let { GameStateStore(it) }
    val state: MutableState<GameState> = mutableStateOf(store?.load() ?: GameState())
    private var originLatitude: Double? = null
    private var originLongitude: Double? = null

    private fun update(next: GameState, persist: Boolean = true) {
        state.value = next
        if (persist) store?.save(next.copy(debugOpen = false))
    }

    fun configure(maxPlayers: Int, hideSeconds: Int, zoneMeters: Int, seekerName: String = "") {
        originLatitude = null
        originLongitude = null
        update(state.value.copy(maxPlayers = maxPlayers, hideSeconds = hideSeconds, zoneMeters = zoneMeters, seekerName = seekerName, secondsLeft = hideSeconds, outcome = GameOutcome.RUNNING, winnerMessage = "", phase = GamePhase.HIDING, zoneStep = 0, safeRadius = .38f, nextRadius = .27f))
    }

    fun tick() {
        val current = state.value
        if (!current.running || current.phase == GamePhase.FINISHED || current.outcome != GameOutcome.RUNNING) return
        if (current.secondsLeft > 0) update(current.copy(secondsLeft = current.secondsLeft - 1)) else advancePhase()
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
            GamePhase.CLOSING_3 -> finishHiders(current.copy(phase = GamePhase.FINISHED, secondsLeft = 0, zoneStep = 3, safeRadius = .11f, nextRadius = .05f))
            GamePhase.FINISHED -> current
        }
        update(next.copy(eventLog = (listOf("Fase avançada: ${next.phase.label}") + next.eventLog).take(8)).refreshMarks())
    }

    fun addMockPlayer() {
        val current = state.value
        if (current.players.size >= current.maxPlayers) return
        val nextId = (current.players.maxOfOrNull { it.id } ?: 0) + 1
        val newPlayer = MockPlayer(nextId, "Mock ${nextId.toString().padStart(2, '0')}", .18f + (nextId % 5) * .15f, .22f + (nextId % 4) * .16f)
        update(current.copy(players = current.players + newPlayer.copy(isSeeker = newPlayer.name == current.seekerName), eventLog = (listOf("${newPlayer.name} entrou na partida") + current.eventLog).take(8)))
    }

    fun removeLastMock() {
        val current = state.value
        val removable = current.players.lastOrNull { !it.isHost }
        if (removable != null) update(current.copy(players = current.players.filterNot { it.id == removable.id }, eventLog = (listOf("${removable.name} saiu da partida") + current.eventLog).take(8)))
    }

    fun movePlayer(id: Int, x: Float, y: Float, persist: Boolean = true) {
        update(state.value.copy(players = state.value.players.map { if (it.id == id) it.copy(x = x.coerceIn(.05f, .95f), y = y.coerceIn(.05f, .95f)) else it }).refreshMarks(), persist)
    }

    fun updateLocalLocation(location: Location, localPlayerName: String = "Você") {
        if (originLatitude == null || originLongitude == null) {
            originLatitude = location.latitude
            originLongitude = location.longitude
        }
        val latitudeScale = 111_320.0
        val longitudeScale = latitudeScale * cos(Math.toRadians(location.latitude))
        val halfMap = state.value.zoneMeters.toDouble().coerceAtLeast(50.0)
        val x = .5 + ((location.longitude - originLongitude!!) * longitudeScale) / (halfMap * 2.0)
        val y = .5 - ((location.latitude - originLatitude!!) * latitudeScale) / (halfMap * 2.0)
        state.value.players.firstOrNull { it.name == localPlayerName }?.let { movePlayer(it.id, x.toFloat(), y.toFloat(), persist = false) }
    }

    fun addRemotePlayer(name: String) {
        if (state.value.players.any { it.name == name } || state.value.players.size >= state.value.maxPlayers) return
        val id = (state.value.players.maxOfOrNull { it.id } ?: 0) + 1
        update(state.value.copy(players = state.value.players + MockPlayer(id, name, .5f, .5f, isSeeker = name == state.value.seekerName)))
    }

    fun updatePlayerByName(name: String, x: Float, y: Float) {
        state.value.players.firstOrNull { it.name == name }?.let { movePlayer(it.id, x, y, persist = false) }
    }

    fun applyRemoteState(remote: GameState) { update(remote.copy(debugOpen = state.value.debugOpen)) }

    fun setHost(id: Int) { update(state.value.copy(players = state.value.players.map { it.copy(isHost = it.id == id) }, eventLog = listOf("Host alterado manualmente") + state.value.eventLog)) }

    fun setSeeker(id: Int) {
        val players = state.value.players.map { it.copy(isSeeker = it.id == id, isCaught = if (it.id == id) false else it.isCaught) }
        val selectedName = players.firstOrNull { it.id == id }?.name.orEmpty()
        update(state.value.copy(players = players, seekerName = selectedName, eventLog = listOf("Pegador definido: $selectedName") + state.value.eventLog))
    }

    fun toggleDebug() { update(state.value.copy(debugOpen = !state.value.debugOpen)) }
    fun setDebug(open: Boolean) { update(state.value.copy(debugOpen = open)) }
    fun adjustTimer(amount: Int) { update(state.value.copy(secondsLeft = (state.value.secondsLeft + amount).coerceAtLeast(0))) }
    fun forcePhase(phase: GamePhase) { update(state.value.copy(phase = phase, secondsLeft = 30, outcome = GameOutcome.RUNNING).refreshMarks()) }
    fun forceMark(id: Int) { update(state.value.copy(players = state.value.players.map { if (it.id == id) it.copy(isMarked = !it.isMarked) else it })) }

    fun tagPlayer(actorId: Int, targetId: Int) {
        val current = state.value
        val actor = current.players.firstOrNull { it.id == actorId } ?: return
        val player = current.players.firstOrNull { it.id == targetId } ?: return
        if (!actor.isSeeker || player.isSeeker || player.isCaught || current.outcome != GameOutcome.RUNNING) return
        val players = current.players.map { if (it.id == targetId) it.copy(isCaught = true, isMarked = false) else it }
        val next = current.copy(players = players, eventLog = (listOf("${player.name} foi capturado") + current.eventLog).take(8))
        update(if (players.none { !it.isSeeker && !it.isCaught }) finishSeeker(next) else next)
    }

    fun forceCapture(targetId: Int) {
        val actor = state.value.players.firstOrNull { it.isSeeker } ?: return
        tagPlayer(actor.id, targetId)
    }

    private fun finishSeeker(current: GameState): GameState = current.copy(phase = GamePhase.FINISHED, secondsLeft = 0, outcome = GameOutcome.SEEKER_WON, winnerMessage = "O pegador capturou todos os jogadores.")
    private fun finishHiders(current: GameState): GameState = current.copy(outcome = if (current.players.any { !it.isSeeker && !it.isCaught }) GameOutcome.HIDERS_WON else GameOutcome.SEEKER_WON, winnerMessage = if (current.players.any { !it.isSeeker && !it.isCaught }) "Os escondidos sobreviveram ao Jammer." else "O pegador capturou todos os jogadores.")

    private fun GameState.refreshMarks(): GameState = copy(players = players.map { player ->
        val distance = sqrt((player.x - .5f) * (player.x - .5f) + (player.y - .5f) * (player.y - .5f))
        player.copy(isMarked = !player.isCaught && distance > safeRadius)
    })
}
