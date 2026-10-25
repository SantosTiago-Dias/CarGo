package com.example.cargo.ui.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_COLOR
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_CONFIDANTE
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_ENGINE
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_ID
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_IMAGE
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_MAKE
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_MODEL
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_MODIFICATIONS_VISIBLE
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_MODIFICATION_STATUS
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_POWER
import com.example.cargo.ui.database.DBHelper.Companion.COLUMN_RANGE_YEAR
import com.example.cargo.ui.database.DBHelper.Companion.TABLE_CARS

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

    //TODO:Implement Funciton to LEVEL UP and XP changes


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