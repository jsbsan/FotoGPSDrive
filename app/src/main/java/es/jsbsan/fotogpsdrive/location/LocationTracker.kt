package es.jsbsan.fotogpsdrive.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import es.jsbsan.fotogpsdrive.domain.LocationSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Estado de ubicación para el overlay de la cámara. */
sealed interface LocationState {
    data object SinPermiso : LocationState
    data object Apagada : LocationState
    data object Buscando : LocationState
    data class ConPosicion(val snapshot: LocationSnapshot) : LocationState
}

/**
 * Ubicación solo en primer plano con FusedLocationProviderClient.
 * Nunca pide permiso de ubicación en segundo plano.
 */
class LocationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val client: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean {
        val manager = appContext.getSystemService(LocationManager::class.java) ?: return false
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    /** Emite el estado actual y cada posición nueva mientras se colecta. */
    fun observe(): Flow<LocationState> = callbackFlow {
        if (!hasPermission()) {
            trySend(LocationState.SinPermiso)
            awaitClose { }
            return@callbackFlow
        }
        if (!isLocationEnabled()) {
            trySend(LocationState.Apagada)
        } else {
            trySend(LocationState.Buscando)
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(LocationState.ConPosicion(it.toSnapshot())) }
            }
        }

        try {
            client.lastLocation.addOnSuccessListener { location: Location? ->
                if (location != null) {
                    trySend(LocationState.ConPosicion(location.toSnapshot()))
                }
            }
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMinUpdateIntervalMillis(500L)
                .setWaitForAccurateLocation(false)
                .build()
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            trySend(LocationState.SinPermiso)
        }

        awaitClose { client.removeLocationUpdates(callback) }
    }

    private fun Location.toSnapshot(): LocationSnapshot = LocationSnapshot(
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = if (hasAltitude()) altitude else null,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        timeMillis = time
    )
}
