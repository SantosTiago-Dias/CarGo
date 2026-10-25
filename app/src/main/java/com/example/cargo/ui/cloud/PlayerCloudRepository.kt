package com.example.cargo.ui.cloud

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.ui.Model.Player
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class PlayerCloudRepository : AppCompatActivity() {
    private val players = Firebase.firestore.collection("players")

    fun savePlayer(uid: String?, player: Player) {
        if (uid != null) {
            lifecycleScope.launch {
                try {
                    players.document(uid).set(player).await()
                } catch (e: Exception) {
                    Log.e("PlayerRepo", "Error fetching player $uid", e)
                    null
                }
            }
        }


    }

    suspend fun getPlayer(uid: String?): Player? {
        if (uid == null) return null

        return try {
            players.document(uid).get().await().toObject(Player::class.java)
        } catch (e: Exception) {
            Log.e("PlayerRepo", "Error fetching player $uid", e)
            null
        }
    }
}