package es.jsbsan.fotogpsdrive.domain

import java.time.ZonedDateTime

/** Posición vigente en el instante del disparo, con su hora propia. */
data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val accuracyMeters: Float?,
    /** Hora de la posición (epoch millis), no la del disparo. */
    val timeMillis: Long
) {
    fun ageSecondsAt(nowMillis: Long): Long =
        ((nowMillis - timeMillis) / 1000L).coerceAtLeast(0L)

    fun isStaleAt(nowMillis: Long): Boolean = ageSecondsAt(nowMillis) > STALE_SECONDS

    companion object {
        const val STALE_SECONDS = 30L
        const val GOOD_ACCURACY_METERS = 10f
        const val FRESH_SECONDS = 10L
    }
}

/** Rumbo de la brújula. En la fase 1 siempre magnético (sin declinación). */
data class HeadingSnapshot(
    val degrees: Double,
    val reliable: Boolean
)

/** Metadatos completos de una foto; es lo que se escribe en el JSON. */
data class PhotoMetadata(
    val id: String,
    val nombre: String,
    val fechaHora: ZonedDateTime,
    val location: LocationSnapshot?,
    val heading: HeadingSnapshot?,
    val posicionAntigua: Boolean,
    val nota: String,
    val dispositivo: String
)
