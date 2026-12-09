package com.example.cargo.ui.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import androidx.exifinterface.media.ExifInterface
import android.util.Base64
import android.util.Log
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.adapter.photoToBase64
import com.example.cargo.ui.Model.Player
import com.example.cargo.ui.Model.Spot
import com.example.cargo.ui.Model.Tier
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Date

/**
 * A photo spot shared by a user.
 */
class ServerRepository {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val spotsCollection = db.collection("spots")

    /**
     * Shares the car photo + its position with everyone connected to the app.
     * The photo is read from car.image (a file path).
     */
    suspend fun shareSpot(lat: Double, lng: Double, player: Player?, car: Car, authorUid: String?) {
        val photoBase64 = photoToBase64(car.image)

        val data = hashMapOf(
            "lat" to lat,
            "lng" to lng,
            "photoBase64" to photoBase64,
            "author_name" to (player?.username ?: "Unknown"),
            // Usernames aren't unique, so the map tells "my spots" apart by the Firebase uid
            "author_uid" to authorUid.orEmpty(),
            "car_name" to (car.brand + " " + car.model),
            "rarity" to car.rarity.name,
            "timestamp" to Timestamp.now()
        )

        spotsCollection.add(data).await()
        Log.d("SERVER", "Spot sent to the server (${photoBase64.length / 1024} KB photo)")
    }

    /**
     * The 100 most recent spots, without the current player's own.
     *
     * @param myUid   the player's Firebase uid: spots with this author_uid are left out
     * @param myName  the player's username, only used for old spots saved before author_uid existed
     */
    suspend fun getAllSpots(myUid: String? = null, myName: String? = null): List<Spot> {
        val snapshot = spotsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()

        return snapshot.documents.mapNotNull { doc ->
            val authorUid = doc.getString("author_uid").orEmpty()
            val mine = if (authorUid.isNotEmpty()) authorUid == myUid
                       else myName != null && doc.getString("author_name") == myName
            if (mine) return@mapNotNull null
            val lat = doc.getDouble("lat") ?: return@mapNotNull null
            val lng = doc.getDouble("lng") ?: return@mapNotNull null

            Spot(
                id = doc.id,
                lat = lat,
                lng = lng,
                photoBase64 = doc.getString("photoBase64") ?: "",
                author_name = doc.getString("author_name") ?: "",
                car_name = doc.getString("car_name") ?: "",
                rarity = doc.getString("rarity")
                    ?.let { name -> Tier.entries.find { it.name == name } }
                    ?: Tier.COMMON,
                timestamp = doc.getTimestamp("timestamp")
            )
        }
    }

    /** Deletes a spot (protect it with security rules). */
    suspend fun deleteSpot(spotId: String) {
        spotsCollection.document(spotId).delete().await()
    }
}