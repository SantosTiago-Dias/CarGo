package com.example.cargo.ui.adapter

import android.content.Context
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.data.AuthRepository

class XpUpdater {

    /** Adds the car's XP to the current player, handles level-ups and saves. Returns the new level. */
    suspend fun updateXpOfPlayer(car: Car, context: Context) {
        val auth = AuthRepository(context.applicationContext)
        val player = auth.getCurrentUser() ?: return

        var progress = player.progress + car.rarity.xp
        var level = player.level

        // Level up (a big XP gain can skip several levels)
        while (progress >= XP_PER_LEVEL) {
            progress -= XP_PER_LEVEL
            level++
        }

        player.progress = progress
        player.level = level

        auth.updatePlayer(player)
    }

    companion object {
        const val BASE_XP = 100
        const val XP_PER_LEVEL = 1000
    }
}