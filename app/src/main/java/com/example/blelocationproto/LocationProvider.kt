package com.example.blelocationproto

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class LocationData(
    val id: String,
    val lat: Int,   // lat * 1e5
    val lon: Int,   // lon * 1e5
    val accuracy: Float,
    val timestamp: Long
)

class LocationProvider(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    fun locationUpdates(intervalMs: Long = 2000L): Flow<LocationData> = callbackFlow {
        val locReq = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs).build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val id = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID).take(6)
                trySend(LocationData(
                    id = id,
                    lat = (loc.latitude * 1e5).toInt(),
                    lon = (loc.longitude * 1e5).toInt(),
                    accuracy = loc.accuracy,
                    timestamp = System.currentTimeMillis()
                ))
                Logger.log("LocationProvider", "Location: ${loc.latitude}, ${loc.longitude}, acc=${loc.accuracy}")
            }
        }
        fusedClient.requestLocationUpdates(locReq, callback, context.mainLooper)
        awaitClose { fusedClient.removeLocationUpdates(callback) }
    }
}
