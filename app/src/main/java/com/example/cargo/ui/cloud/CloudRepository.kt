package com.example.cargo.ui.cloud

import android.util.Log
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.adapter.photoToBase64
import com.google.firebase.Firebase
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CloudRepository {
    private val players = Firebase.firestore.collection("players")
    private val cars = Firebase.firestore.collection("cars")

    //region $Player
    suspend fun savePlayer(uid: String?, player: Player) {
        if (uid == null) return
        try {
            withContext(NonCancellable) { players.document(uid).set(player).await() }
        } catch (e: Exception) {
            Log.e("PlayerRepoCloud", "Error saving player $uid in cloud", e)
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

    suspend fun updatePlayer(player: Player, uid: String?) {
        if (uid == null) return

        // merge instead of update(): update() fails when the document doesn't exist yet
        players.document(uid)
            .set(mapOf("progress" to player.progress, "level" to player.level), SetOptions.merge())
            .await()
    }
    //endregion

    //region $Car
    suspend fun saveCar(uid: String?, car: Car) {
        if (uid == null) return
        try {
            withContext(NonCancellable) {
                // 640 px / q60 keeps the document around 50 KB (Firestore limit is 1 MB)
                val photo = try { photoToBase64(car.image, maxSide = 640, quality = 60) } catch (e: Exception) { "" }
                cars.add(car.copy(foundBy = uid, photoBase64 = photo)).await()
            }
        } catch (e: Exception) {
            Log.e("CarRepoCloud", "Error saving car for $uid", e)
        }
    }

    // Get all cars found by this user.
    suspend fun getCars(uid: String?): List<Car> {
        if (uid == null) return emptyList()
        return try {
            cars.whereEqualTo("foundBy", uid).get().await().toObjects(Car::class.java)
        } catch (e: Exception) {
            Log.e("CarRepoCloud", "Error fetching cars for $uid", e)
            emptyList()
        }
    }
    //endregion
}
