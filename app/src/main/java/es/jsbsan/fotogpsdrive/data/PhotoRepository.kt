package es.jsbsan.fotogpsdrive.data

import android.content.Context
import android.os.Build
import es.jsbsan.fotogpsdrive.domain.ExifWriter
import es.jsbsan.fotogpsdrive.domain.FileNames
import es.jsbsan.fotogpsdrive.domain.HeadingSnapshot
import es.jsbsan.fotogpsdrive.domain.LocationSnapshot
import es.jsbsan.fotogpsdrive.domain.PhotoJson
import es.jsbsan.fotogpsdrive.domain.PhotoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Guardado inmediato al disparar: JPEG + EXIF + JSON + registro Room como
 * una operación lógica. Si algo falla a mitad se limpia lo parcial para que
 * no queden archivos huérfanos sin registro ni registros sin archivo.
 */
class PhotoRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = AppDatabase.get(appContext).photoDao()
    private val saveMutex = Mutex()

    /** Carpeta propia de la app donde viven foto y JSON. */
    val photosDir: File
        get() = File(appContext.filesDir, "fotos").apply { mkdirs() }

    fun observePhotos(): Flow<List<PhotoEntity>> = dao.observeAll()
    fun observePhoto(id: String): Flow<PhotoEntity?> = dao.observeById(id)

    fun photoFile(photo: PhotoEntity): File = File(photosDir, photo.nombre)
    fun jsonFile(photo: PhotoEntity): File = File(photosDir, photo.nombreJson)

    /**
     * Finaliza una foto recién capturada por CameraX en [tempFile].
     * [location] y [heading] son los vigentes en el instante del disparo.
     */
    suspend fun saveCapturedPhoto(
        tempFile: File,
        fechaHora: ZonedDateTime,
        location: LocationSnapshot?,
        heading: HeadingSnapshot?
    ): PhotoEntity = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            val dir = photosDir
            val base = FileNames.nextAvailableBaseName(dir, fechaHora)
            val nombre = "$base.jpg"
            val nombreJson = "$base.json"
            val target = File(dir, nombre)
            val jsonTarget = File(dir, nombreJson)
            val nowMillis = System.currentTimeMillis()
            val metadata = PhotoMetadata(
                id = UUID.randomUUID().toString(),
                nombre = nombre,
                fechaHora = fechaHora,
                location = location,
                heading = heading,
                posicionAntigua = location?.isStaleAt(nowMillis) ?: false,
                nota = "",
                dispositivo = dispositivo()
            )
            val entity = PhotoEntity(
                id = metadata.id,
                nombre = nombre,
                nombreJson = nombreJson,
                fechaHoraIso = fechaHora.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                creadaEnMillis = fechaHora.toInstant().toEpochMilli(),
                latitud = location?.latitude,
                longitud = location?.longitude,
                altitudM = location?.altitudeMeters,
                precisionM = location?.accuracyMeters?.toDouble(),
                rumboGrados = heading?.takeIf { it.reliable }?.degrees,
                rumboReferencia = if (heading?.reliable == true) "magnetico" else null,
                posicionAntigua = metadata.posicionAntigua,
                nota = "",
                dispositivo = metadata.dispositivo
            )
            try {
                // Mover el JPEG a su sitio definitivo (copia si el rename falla).
                if (!tempFile.renameTo(target)) {
                    tempFile.copyTo(target, overwrite = false)
                    tempFile.delete()
                }
                ExifWriter.write(target, metadata)
                jsonTarget.writeText(PhotoJson.build(metadata), Charsets.UTF_8)
                dao.insert(entity)
            } catch (e: Exception) {
                // Limpieza: nada a medias.
                target.delete()
                jsonTarget.delete()
                runCatching { dao.delete(entity.id) }
                throw e
            }
            entity
        }
    }

    /** Actualiza la nota en Room y reescribe el JSON local. */
    suspend fun updateNota(id: String, nota: String) = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            val photo = dao.getById(id) ?: return@withLock
            dao.updateNota(id, nota)
            val updated = photo.copy(nota = nota)
            jsonFile(updated).writeText(PhotoJson.build(updated.toMetadata()), Charsets.UTF_8)
        }
    }

    private fun dispositivo(): String {
        val fabricante = Build.MANUFACTURER?.trim().orEmpty()
        val modelo = Build.MODEL?.trim().orEmpty()
        return listOf(fabricante, modelo)
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .joinToString(" ")
            .ifEmpty { "Android" }
    }

    private fun PhotoEntity.toMetadata(): PhotoMetadata = PhotoMetadata(
        id = id,
        nombre = nombre,
        fechaHora = ZonedDateTime.parse(fechaHoraIso, DateTimeFormatter.ISO_OFFSET_DATE_TIME),
        location = if (latitud != null && longitud != null) LocationSnapshot(
            latitude = latitud,
            longitude = longitud,
            altitudeMeters = altitudM,
            accuracyMeters = precisionM?.toFloat(),
            timeMillis = creadaEnMillis
        ) else null,
        heading = rumboGrados?.let { HeadingSnapshot(it, reliable = true) },
        posicionAntigua = posicionAntigua,
        nota = nota,
        dispositivo = dispositivo
    )
}
