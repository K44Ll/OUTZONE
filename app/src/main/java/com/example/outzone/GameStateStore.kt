package com.example.outzone

import android.content.Context

class GameStateStore(context: Context) {
    private val preferences = context.getSharedPreferences("outzone_game_state", Context.MODE_PRIVATE)

    fun save(state: GameState) {
        preferences.edit().putString(KEY_STATE, GameProtocol.encodeState(state)).apply()
    }

    fun load(): GameState? = preferences.getString(KEY_STATE, null)?.let(GameProtocol::decodeState)

    companion object { private const val KEY_STATE = "authoritative_state" }
}
