package es.jsbsan.fotogpsdrive.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Registro de una foto. Los campos de subida (estado, ids de Drive) ya
 * existen desde la fase 1 para que las fases 2 y 3 no necesiten migración.
 */
@Entity(tableName = "fotos")
data class PhotoEntity(
    @PrimaryKey val id: String,               // UUID, el mismo del JSON
    val nombre: String,                       // IMG_AAAAMMDD_HHMMSS_###.jpg
    val nombreJson: String,                   // mismo nombre base .json
    val fechaHoraIso: String,                 // ISO 8601 con zona
    val creadaEnMillis: Long,
    val latitud: Double?,
    val longitud: Double?,
    val altitudM: Double?,
    val precisionM: Double?,
    val rumboGrados: Double?,
    val rumboReferencia: String?,             // "magnetico" en fase 1
    val posicionAntigua: Boolean,
    val nota: String,
    val dispositivo: String,
    // Preparado para fases 2-3 (Drive / cola):
    val estadoSubida: String = ESTADO_PENDIENTE,
    val driveFotoId: String? = null,
    val driveJsonId: String? = null,
    val cuentaDrive: String? = null,
    val carpetaDriveId: String? = null
) {
    val tienePosicion: Boolean get() = latitud != null && longitud != null

    companion object {
        const val ESTADO_PENDIENTE = "PENDIENTE"
        const val ESTADO_SUBIENDO = "SUBIENDO"
        const val ESTADO_SUBIDA = "SUBIDA"
        const val ESTADO_ERROR_REINTENTABLE = "ERROR_REINTENTABLE"
        const val ESTADO_ERROR_USUARIO = "ERROR_USUARIO"
    }
}
