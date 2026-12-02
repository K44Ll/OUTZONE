package com.example.outzone

enum class GamePhase(val label: String) {
    HIDING("TEMPO PARA SE ESCONDER"),
    STATIC_ZONE("JAMMER ESTACIONÁRIO"),
    WARNING_1("AVISO — OLHO 1"),
    CLOSING_1("FECHAMENTO — OLHO 1"),
    WARNING_2("AVISO — OLHO 2"),
    CLOSING_2("FECHAMENTO — OLHO 2"),
    WARNING_3("AVISO — OLHO 3"),
    CLOSING_3("FECHAMENTO — OLHO 3"),
    FINISHED("PARTIDA FINALIZADA")
}

enum class GameOutcome { RUNNING, SEEKER_WON, HIDERS_WON, ABORTED }

data class MockPlayer(
    val id: Int,
    val name: String,
    val x: Float,
    val y: Float,
    val isHost: Boolean = false,
    val isSeeker: Boolean = false,
    val isMarked: Boolean = false,
    val isCaught: Boolean = false
)

data class GameState(
    val players: List<MockPlayer> = listOf(
        MockPlayer(1, "Você", .50f, .53f, isHost = true),
        MockPlayer(2, "Jogador 02", .68f, .34f),
        MockPlayer(3, "Jogador 03", .28f, .62f),
        MockPlayer(4, "Jogador 04", .55f, .76f, isSeeker = true)
    ),
    val phase: GamePhase = GamePhase.HIDING,
    val secondsLeft: Int = 60,
    val safeRadius: Float = .38f,
    val nextRadius: Float = .27f,
    val zoneStep: Int = 0,
    val debugOpen: Boolean = false,
    val running: Boolean = true,
    val maxPlayers: Int = 6,
    val hideSeconds: Int = 60,
    val zoneMeters: Int = 250,
    val outcome: GameOutcome = GameOutcome.RUNNING,
    val winnerMessage: String = "",
    val eventLog: List<String> = listOf("Partida criada pelo host")
)
