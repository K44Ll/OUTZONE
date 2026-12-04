package com.example.outzone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    @Test
    fun onlyTheSeekerCanCapture() {
        val session = GameSession()
        session.configure(maxPlayers = 4, hideSeconds = 60, zoneMeters = 250, seekerName = "Mock 02")
        session.addMockPlayer()
        session.addMockPlayer()

        val state = session.state.value
        val seeker = state.players.first { it.isSeeker }
        val target = state.players.first { !it.isSeeker && it.id != 1 }

        session.tagPlayer(target.id, seeker.id)
        assertFalse(session.state.value.players.first { it.id == seeker.id }.isCaught)

        session.tagPlayer(seeker.id, target.id)
        assertTrue(session.state.value.players.first { it.id == target.id }.isCaught)
    }

    @Test
    fun seekerWinsAfterAllHidersAreCaught() {
        val session = GameSession()
        session.configure(maxPlayers = 3, hideSeconds = 60, zoneMeters = 250, seekerName = "Mock 02")
        session.addMockPlayer()
        session.addMockPlayer()
        val state = session.state.value
        val seeker = state.players.first { it.isSeeker }
        state.players.filter { !it.isSeeker }.forEach { session.tagPlayer(seeker.id, it.id) }

        assertEquals(GameOutcome.SEEKER_WON, session.state.value.outcome)
        assertEquals(GamePhase.FINISHED, session.state.value.phase)
    }

    @Test
    fun movingOutsideSafeZoneMarksPlayer() {
        val session = GameSession()
        session.movePlayer(1, .95f, .95f)

        assertTrue(session.state.value.players.first().isMarked)
    }
}
