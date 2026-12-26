package es.jsbsan.fotogpsdrive.domain

import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Escribe el EXIF de la foto sin tocar la orientación que puso CameraX
 * ni la fecha original si ya existía una coherente: fijamos DateTimeOriginal
 * y OffsetTimeOriginal al instante del disparo.
 *
 * GPS: latitud/longitud con referencias, altitud con referencia,
 * GPSDateStamp/GPSTimeStamp en UTC de la hora de la posición y rumbo
 * magnético (GPSImgDirectionRef = "M") solo si la brújula es fiable.
 */
object ExifWriter {
    private val exifDateTime: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US)
    private val gpsDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy:MM:dd", Locale.US)

    fun write(file: File, metadata: PhotoMetadata) {
        val exif = ExifInterface(file)
        val fechaHora = metadata.fechaHora
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, fechaHora.format(exifDateTime))
        exif.setAttribute(ExifInterface.TAG_DATETIME, fechaHora.format(exifDateTime))
        exif.setAttribute(
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            fechaHora.offset.toString() // p. ej. +01:00
        )
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME, fechaHora.offset.toString())

        val loc = metadata.location
        if (loc != null) {
            exif.setLatLong(loc.latitude, loc.longitude)
            loc.altitudeMeters?.let { exif.setAltitude(it) }
            val gpsInstant = Instant.ofEpochMilli(loc.timeMillis).atZone(ZoneOffset.UTC)
            exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, gpsInstant.format(gpsDate))
            exif.setAttribute(
                ExifInterface.TAG_GPS_TIMESTAMP,
                "${gpsInstant.hour}/1,${gpsInstant.minute}/1,${gpsInstant.second}/1"
            )
            val heading = metadata.heading?.takeIf { it.reliable }
            if (heading != null) {
                val hundredths = Math.round(heading.degrees * 100.0)
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, "$hundredths/100")
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "M")
            }
        }
        exif.saveAttributes()
    }
}
