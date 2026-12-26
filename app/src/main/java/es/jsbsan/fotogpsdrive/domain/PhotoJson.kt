package es.jsbsan.fotogpsdrive.domain

import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Genera el JSON acompañante de cada foto (schema_version 1).
 * Los datos que no existen van como `null` explícito, nunca se omiten.
 * Escritura manual para no depender de org.json y poder probarlo en JVM.
 */
object PhotoJson {
    const val SCHEMA_VERSION = 1

    fun build(metadata: PhotoMetadata): String {
        val loc = metadata.location
        val heading = metadata.heading?.takeIf { it.reliable }
        val fields = listOf(
            "\"schema_version\": $SCHEMA_VERSION",
            "\"id\": ${quoted(metadata.id)}",
            "\"nombre\": ${quoted(metadata.nombre)}",
            "\"fecha_hora\": ${quoted(metadata.fechaHora.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))}",
            "\"latitud\": ${number(loc?.latitude)}",
            "\"longitud\": ${number(loc?.longitude)}",
            "\"altitud_m\": ${number(loc?.altitudeMeters)}",
            "\"precision_m\": ${number(loc?.accuracyMeters?.toDouble())}",
            "\"rumbo_grados\": ${number(heading?.degrees)}",
            "\"rumbo_referencia\": ${if (heading == null) "null" else quoted("magnetico")}",
            "\"posicion_antigua\": ${metadata.posicionAntigua}",
            "\"nota\": ${quoted(metadata.nota)}",
            "\"dispositivo\": ${quoted(metadata.dispositivo)}"
        )
        return fields.joinToString(separator = ",\n  ", prefix = "{\n  ", postfix = "\n}\n")
    }

    private fun number(value: Double?): String =
        if (value == null || value.isNaN() || value.isInfinite()) "null"
        else String.format(Locale.US, "%.7f", value).trimEnd('0').trimEnd('.')

    private fun quoted(value: String): String = buildString {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code < 0x20) append(String.format(Locale.US, "\\u%04x", c.code))
                else append(c)
            }
        }
        append('"')
    }
}
