package com.example.cargo.ui.cloud

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.example.cargo.ui.Model.Player
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import androidx.lifecycle.lifecycleScope
import com.example.cargo.ui.Model.Car
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

class CloudRepository : AppCompatActivity() {
    private val players = Firebase.firestore.collection("players")
    private val cars = Firebase.firestore.collection("cars")

    //region $Player
    fun savePlayer(uid: String?, player: Player) {
        if (uid != null) {
            lifecycleScope.launch {
                try {
                    players.document(uid).set(player).await()
                } catch (e: Exception) {
                    Log.e("PlayerRepoCloud", "Error saving player $uid in cloud", e)
                    null //To return null if not find
                }
            }
        }
    }

    suspend fun getPlayer(uid: String?): Player? {
        if (uid == null) return null

        return try {
            players.document(uid).get().await().toObject(Player::class.java)
        } catch (e: Exception) {
            Log.e("PlayerRepoCloud", "Error fetching player $uid from cloud", e)
            null //To return null if not find
        }
    }

    suspend fun updatePlayer(player: Player,uid: String?) {
        if (uid == null) return

        players.document(uid)
            .update(mapOf("progress" to player.progress, "level" to player.level))
            .await()
    }
    //endregion

    //region $Car
    suspend fun saveCar(uid: String?, car: Car) {

        try {
            if (uid!=null)
            {
                withContext(NonCancellable) {
                    cars.add(car.copy(foundBy = uid)).await()
                }
            }

        } catch (e: CancellationException) {
            Log.e("CarRepoCloud", "Error saving car for $uid", e)
        } catch (e: Exception) {
            Log.e("CarRepoCloud", "Error saving car for $uid", e)
        }
    }

    // Get all cars found by this user.
    suspend fun getCars(uid: String?): List<Car> {
        if (uid == null) return emptyList()
        try {
            return cars.whereEqualTo("foundBy", uid).get().await().toObjects(Car::class.java)
        } catch (e: Exception) {
            Log.e("CarRepoCloud", "Error fetching cars for $uid", e)
            return emptyList()
        }
    }
    //endregion


}