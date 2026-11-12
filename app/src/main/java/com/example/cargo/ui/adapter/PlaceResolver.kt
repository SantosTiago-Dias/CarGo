package com.example.cargo.ui.adapter

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

data class PlaceInfo(
    val latitude: Double,
    val longitude: Double,
    val street: String? = null,
    val district: String? = null,
    val city: String? = null,
    val state: String? = null,
    val postalCode: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val fullAddress: String? = null
)

suspend fun reverseGeocode(context: Context, location: Location): PlaceInfo {
    val lat = location.latitude
    val lon = location.longitude
    val base = PlaceInfo(latitude = lat, longitude = lon) // coordinates are kept even if geocoding fails

    if (!Geocoder.isPresent()) return base
    val geocoder = Geocoder(context, Locale.getDefault())

    val address: Address? = try {
        if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        cont.resume(addresses.firstOrNull())
                    }
                    override fun onError(errorMessage: String?) {
                        cont.resume(null)
                    }
                })
            }
        } else {
            withContext(Dispatchers.IO) { // blocking call on older APIs
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }
        }
    } catch (e: IOException) {
        null // no network / service unavailable
    }

    address ?: return base

    return base.copy(
        street = listOfNotNull(address.thoroughfare, address.subThoroughfare)
            .joinToString(" ").ifBlank { null },
        //ACK:Fallback if sublocality is null
        state = address.adminArea,
        country = address.countryName,
        city = address.locality ?: address.subAdminArea ?: address.adminArea,
        latitude = address.latitude,
        longitude = address.longitude
    )
}