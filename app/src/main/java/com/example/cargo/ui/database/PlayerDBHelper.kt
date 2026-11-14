package com.example.cargo.ui.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.cargo.ui.Model.Player

class PlayerDBHelper(context: Context) : DBHelper(context) {

    fun getPlayerByID(playerID: Int) : Player? {
        readableDatabase.query(
            TABLE_PLAYERS, null, "$COLUMN_ID = $playerID", null, null, null, "$COLUMN_ID DESC"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toPlayer() else null
        }
    }

    fun getPlayerByEmail(playerEmail: String) : Player? {
        readableDatabase.query(
            TABLE_PLAYERS, null, "$COLUMN_EMAIL = ?", arrayOf(playerEmail), null, null, "$COLUMN_ID DESC"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toPlayer() else null
        }
    }

    fun insertPlayer(player: Player): Long {
        return writableDatabase.insert(TABLE_PLAYERS, null, player.toContentValues())
    }

    /** Inserts the player, or refreshes the existing row with the same email. */
    fun upsertPlayer(player: Player) {
        val existing = getPlayerByEmail(player.email)
        if (existing == null) {
            insertPlayer(player)
        } else {
            val values = ContentValues().apply {
                put(COLUMN_USERNAME, player.username)
                put(COLUMN_PROGRESS, player.progress)
                put(COLUMN_LEVEL, player.level)
            }
            writableDatabase.update(TABLE_PLAYERS, values, "$COLUMN_ID = ?", arrayOf(existing.id.toString()))
        }
    }

    fun updatePlayer(player: Player) {
        val values = ContentValues().apply {
            put("progress", player.progress)
            put("level", player.level)
        }
        writableDatabase.update("players", values, "id = ?", arrayOf(player.id.toString()))
    }


    // Maps a Car to the column/value pairs used by insert and update
    private fun Player.toContentValues(): ContentValues = ContentValues().apply {
        put(COLUMN_EMAIL, email)
        put(COLUMN_USERNAME, username)
        put(COLUMN_PASSWORD,password)
        put(COLUMN_PROGRESS, progress)
        put(COLUMN_LEVEL, level)
    }

    // Maps the current cursor row to a Player
    private fun Cursor.toPlayer(): Player = Player(
        id = getInt(getColumnIndexOrThrow(COLUMN_ID)),
        email = getString(getColumnIndexOrThrow(COLUMN_EMAIL)),
        password = getString(getColumnIndexOrThrow(COLUMN_PASSWORD)),
        username = getString(getColumnIndexOrThrow(COLUMN_USERNAME)),
        progress = getInt(getColumnIndexOrThrow(COLUMN_PROGRESS)),
        level = getInt(getColumnIndexOrThrow(COLUMN_LEVEL))

    )




}