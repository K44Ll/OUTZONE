package com.example.outzone

import android.util.Base64

object GameProtocol {
    fun encodeName(value: String): String = Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    fun decodeName(value: String): String = try { String(Base64.decode(value, Base64.NO_WRAP), Charsets.UTF_8) } catch (_: Exception) { value }

    fun encodeState(state: GameState): String {
        val players = state.players.joinToString(";") { p ->
            listOf(p.id, encodeName(p.name), p.x, p.y, p.isHost, p.isSeeker, p.isMarked, p.isCaught).joinToString(",")
        }
        return listOf("STATE", state.phase.name, state.secondsLeft, state.safeRadius, state.nextRadius, state.zoneStep, state.maxPlayers, state.hideSeconds, state.zoneMeters, encodeName(state.seekerName), state.outcome.name, encodeName(state.winnerMessage), players).joinToString("|")
    }

    fun decodeState(message: String): GameState? {
        val p = message.split('|')
        if (p.size < 13 || p[0] != "STATE") return null
        val players = p[12].split(';').filter { it.isNotBlank() }.mapNotNull { raw ->
            val v = raw.split(',')
            if (v.size < 8) null else MockPlayer(v[0].toIntOrNull() ?: return@mapNotNull null, decodeName(v[1]), v[2].toFloatOrNull() ?: .5f, v[3].toFloatOrNull() ?: .5f, v[4].toBoolean(), v[5].toBoolean(), v[6].toBoolean(), v[7].toBoolean())
        }
        return GameState(players, runCatching { GamePhase.valueOf(p[1]) }.getOrDefault(GamePhase.HIDING), p[2].toIntOrNull() ?: 0, p[3].toFloatOrNull() ?: .38f, p[4].toFloatOrNull() ?: .27f, p[5].toIntOrNull() ?: 0, false, true, p[6].toIntOrNull() ?: 6, p[7].toIntOrNull() ?: 60, p[8].toIntOrNull() ?: 250, decodeName(p[9]), runCatching { GameOutcome.valueOf(p[10]) }.getOrDefault(GameOutcome.RUNNING), decodeName(p[11]))
    }
}
