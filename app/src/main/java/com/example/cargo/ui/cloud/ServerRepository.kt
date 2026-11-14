package com.example.cargo.ui.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import androidx.exifinterface.media.ExifInterface
import android.util.Base64
import android.util.Log
import com.example.cargo.ui.Model.Car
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
     * Resizes the photo (max 800 px), fixes its rotation and returns it as Base64 JPEG.
     * Result is ~100-200 KB, well under Firestore's 1 MB document limit.
     */
    private suspend fun photoToBase64(path: String, maxSide: Int = 800, quality: Int = 70): String =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2

            val bmp = BitmapFactory.decodeFile(
                path, BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: throw IllegalStateException("Cannot read photo at $path")

            val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val degrees = when (
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                postRotate(degrees)
            }
            val result = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)

            val out = ByteArrayOutputStream()
            result.compress(Bitmap.CompressFormat.JPEG, quality, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }

    /**
     * Shares the car photo + its position with everyone connected to the app.
     * The photo is read from car.image (a file path).
     */
    suspend fun shareSpot(lat: Double, lng: Double, player: Player?, car: Car) {
        val photoBase64 = photoToBase64(car.image)

        val data = hashMapOf(
            "lat" to lat,
            "lng" to lng,
            "photoBase64" to photoBase64,
            "author_name" to (player?.username ?: "Unknown"),
            "car_name" to (car.brand + " " + car.model),
            "rarity" to car.rarity.name,
            "timestamp" to Timestamp.now()
        )

        spotsCollection.add(data).await()
        Log.d("SERVER", "Spot sent to the server (${photoBase64.length / 1024} KB photo)")
    }

    /**
     * Real-time stream of recent spots near the given position.
     * Emits a new list every time something changes in the cloud.
     *
     * @param myLat/myLng      current user position
     * @param radiusMeters     only spots closer than this are returned
     * @param maxAgeMinutes    only spots newer than this are returned
     */
    suspend fun getAllSpots(excludeAuthor: String? = null): List<Spot> {
        // Own spots are filtered on the client: a server-side "!=" combined with
        // orderBy(timestamp) needs a composite index and fails with FAILED_PRECONDITION.
        val snapshot = spotsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()

        return snapshot.documents.mapNotNull { doc ->
            if (excludeAuthor != null && doc.getString("author_name") == excludeAuthor) return@mapNotNull null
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

    //TODO: delete spots older than 1 hour automatically
    /** Deletes a spot (protect it with security rules). */
    suspend fun deleteSpot(spotId: String) {
        spotsCollection.document(spotId).delete().await()
    }
}