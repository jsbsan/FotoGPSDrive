package es.jsbsan.fotogpsdrive

import androidx.exifinterface.media.ExifInterface
import es.jsbsan.fotogpsdrive.domain.ExifWriter
import es.jsbsan.fotogpsdrive.domain.FileNames
import es.jsbsan.fotogpsdrive.domain.HeadingSnapshot
import es.jsbsan.fotogpsdrive.domain.LocationSnapshot
import es.jsbsan.fotogpsdrive.domain.PhotoJson
import es.jsbsan.fotogpsdrive.domain.PhotoMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Base64

class FotoGpsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fecha: ZonedDateTime =
        ZonedDateTime.of(2026, 12, 26, 19, 30, 15, 0, ZoneId.of("Europe/Madrid"))

    private fun metadata(
        location: LocationSnapshot? = LocationSnapshot(
            latitude = 37.3891,
            longitude = -5.9845,
            altitudeMeters = 12.5,
            accuracyMeters = 4.2f,
            timeMillis = fecha.toInstant().toEpochMilli()
        ),
        heading: HeadingSnapshot? = HeadingSnapshot(123.4, reliable = true),
        nota: String = "Prueba \"con comillas\" y\nsalto"
    ) = PhotoMetadata(
        id = "123e4567-e89b-12d3-a456-426614174000",
        nombre = "IMG_20261226_193015_001.jpg",
        fechaHora = fecha,
        location = location,
        heading = heading,
        posicionAntigua = false,
        nota = nota,
        dispositivo = "Google Pixel"
    )

    @Test
    fun nombresUnicosEnElMismoSegundo() {
        val dir = tempFolder.newFolder("fotos")
        val primero = FileNames.nextAvailableBaseName(dir, fecha)
        assertEquals("IMG_20261226_193015_001", primero)
        File(dir, "$primero.jpg").createNewFile()
        File(dir, "$primero.json").createNewFile()
        val segundo = FileNames.nextAvailableBaseName(dir, fecha)
        assertEquals("IMG_20261226_193015_002", segundo)
        File(dir, "$segundo.jpg").createNewFile()
        assertEquals("IMG_20261226_193015_003", FileNames.nextAvailableBaseName(dir, fecha))
    }

    @Test
    fun jsonConTodosLosCamposYNulosExplicitos() {
        val json = PhotoJson.build(metadata())
        assertTrue(json.contains("\"schema_version\": 1"))
        assertTrue(json.contains("\"fecha_hora\": \"2026-12-26T19:30:15+01:00\""))
        assertTrue(json.contains("\"latitud\": 37.3891"))
        assertTrue(json.contains("\"longitud\": -5.9845"))
        assertTrue(json.contains("\"rumbo_referencia\": \"magnetico\""))
        assertTrue(json.contains("\\\"con comillas\\\""))
        assertTrue(json.contains("\\n"))

        val sinPosicion = PhotoJson.build(metadata(location = null, heading = null, nota = ""))
        assertTrue(sinPosicion.contains("\"latitud\": null"))
        assertTrue(sinPosicion.contains("\"longitud\": null"))
        assertTrue(sinPosicion.contains("\"altitud_m\": null"))
        assertTrue(sinPosicion.contains("\"precision_m\": null"))
        assertTrue(sinPosicion.contains("\"rumbo_grados\": null"))
        assertTrue(sinPosicion.contains("\"rumbo_referencia\": null"))
        assertTrue(sinPosicion.contains("\"nota\": \"\""))
    }

    @Test
    fun exifSeEscribeYSeLee() {
        val file = File(tempFolder.root, "foto.jpg")
        file.writeBytes(Base64.getDecoder().decode(TINY_JPEG_BASE64))
        ExifWriter.write(file, metadata())

        val exif = ExifInterface(file)
        val latLong = exif.latLong
        assertNotNull(latLong)
        assertEquals(37.3891, latLong!![0], 0.0001)
        assertEquals(-5.9845, latLong[1], 0.0001)
        assertEquals(12.5, exif.getAltitude(0.0), 0.01)
        assertEquals("2026:12:26 19:30:15", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        assertEquals("+01:00", exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL))
        assertEquals("2026:12:26", exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP))
        assertEquals("M", exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF))
        val direccion = exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION)
        assertNotNull(direccion)
    }

    @Test
    fun exifSinPosicionNoInventaGps() {
        val file = File(tempFolder.root, "sin_gps.jpg")
        file.writeBytes(Base64.getDecoder().decode(TINY_JPEG_BASE64))
        ExifWriter.write(file, metadata(location = null, heading = null))
        val exif = ExifInterface(file)
        assertNull(exif.latLong)
        assertEquals("2026:12:26 19:30:15", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
    }

    companion object {
        // JPEG mínimo de 1x1 para probar la escritura EXIF en JVM.
        private const val TINY_JPEG_BASE64 =
            "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/xAAUAQEAAAAAAAAAAAAAAAAAAAAA/8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAwDAQACEQMRAD8AvwH/2Q=="
    }
}
