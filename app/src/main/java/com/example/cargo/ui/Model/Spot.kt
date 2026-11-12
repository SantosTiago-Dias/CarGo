package com.example.cargo.ui.Model

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.Timestamp
data class Spot(
    val id: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val photoBase64: String = "",
    val author_name: String = "",
    val car_name: String = "",
    val rarity: Tier = Tier.COMMON,
    val findNumber: Long = 0,
    val timestamp: Timestamp? = null,
    val distanceMeters: Float = 0f
) {
    /** Converts the stored text back into a Bitmap to show on screen. */
    fun toBitmap(): Bitmap? {
        if (photoBase64.isEmpty()) return null
        return try {
            val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}