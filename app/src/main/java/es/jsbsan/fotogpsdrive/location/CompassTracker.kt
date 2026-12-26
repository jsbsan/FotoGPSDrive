package es.jsbsan.fotogpsdrive.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import es.jsbsan.fotogpsdrive.domain.HeadingSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

/**
 * Rumbo magnético de la brújula (sensor de vector de rotación).
 * Solo se marca fiable con precisión media o alta del sensor; si no,
 * el rumbo se deja vacío en EXIF y JSON, como pide la v2.
 */
class CompassTracker(context: Context) {
    private val sensorManager =
        context.applicationContext.getSystemService(SensorManager::class.java)

    fun observe(): Flow<HeadingSnapshot?> = callbackFlow {
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensorManager == null || sensor == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        var accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                var degrees = Math.toDegrees(orientation[0].toDouble())
                if (degrees < 0) degrees += 360.0
                // Redondeo a décimas para no guardar ruido del sensor.
                degrees = (degrees * 10).roundToInt() / 10.0
                trySend(
                    HeadingSnapshot(
                        degrees = degrees,
                        reliable = accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, newAccuracy: Int) {
                accuracy = newAccuracy
            }
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sensorManager.unregisterListener(listener) }
    }
}
