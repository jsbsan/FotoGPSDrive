package es.jsbsan.fotogpsdrive.domain

import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Nombres únicos `IMG_AAAAMMDD_HHMMSS_###` aunque se hagan varias fotos
 * en el mismo segundo: el correlativo sube hasta encontrar un hueco libre.
 */
object FileNames {
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

    fun baseName(fechaHora: ZonedDateTime, sequence: Int): String {
        require(sequence in 1..999) { "Correlativo fuera de rango: $sequence" }
        return "IMG_${fechaHora.format(formatter)}_${sequence.toString().padStart(3, '0')}"
    }

    /** Primer nombre base libre en [dir] para ese segundo (ni .jpg ni .json). */
    fun nextAvailableBaseName(dir: File, fechaHora: ZonedDateTime): String {
        for (seq in 1..999) {
            val base = baseName(fechaHora, seq)
            if (!File(dir, "$base.jpg").exists() && !File(dir, "$base.json").exists()) {
                return base
            }
        }
        throw IllegalStateException("Demasiadas fotos en el mismo segundo")
    }
}
