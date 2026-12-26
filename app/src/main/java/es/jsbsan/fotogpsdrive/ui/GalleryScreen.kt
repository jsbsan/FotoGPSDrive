package es.jsbsan.fotogpsdrive.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import es.jsbsan.fotogpsdrive.R
import es.jsbsan.fotogpsdrive.data.PhotoEntity
import es.jsbsan.fotogpsdrive.data.PhotoRepository
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lista mínima de fotos hechas y detalle básico. Es un adelanto de la fase 4
 * solo para poder comprobar EXIF y JSON en la prueba de la fase 1,
 * ya que las fotos viven en el almacenamiento propio de la app.
 */
@Composable
fun GalleryScreen(
    photoRepository: PhotoRepository,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit
) {
    val photos by photoRepository.observePhotos().collectAsState(initial = emptyList())
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.volver)
                )
            }
            Text(
                stringResource(R.string.galeria_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        }
        if (photos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.galeria_vacia),
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(photos, key = { it.id }) { photo ->
                    PhotoRow(photoRepository, photo) { onOpenDetail(photo.id) }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun PhotoRow(
    photoRepository: PhotoRepository,
    photo: PhotoEntity,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bitmap = rememberPhotoBitmap(photoRepository.photoFile(photo), maxSize = 240)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.DarkGray)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = photo.nombre,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    formatFecha(photo.fechaHoraIso),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    coordenadasTexto(photo),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (photo.nota.isNotBlank()) {
                    Text(
                        photo.nota,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun DetailScreen(
    photoRepository: PhotoRepository,
    photoId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photo by photoRepository.observePhoto(photoId).collectAsState(initial = null)
    var editingNote by remember(photoId) { mutableStateOf(false) }
    var noteText by remember(photoId) { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.volver)
                )
            }
            Text(
                photo?.nombre ?: "",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val current = photo ?: return@Column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            val bitmap = rememberPhotoBitmap(photoRepository.photoFile(current), maxSize = 1600)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = current.nombre,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(
                stringResource(R.string.detalle_fecha, formatFecha(current.fechaHoraIso)),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(coordenadasTexto(current), style = MaterialTheme.typography.bodyLarge)
            if (current.posicionAntigua) {
                Text(
                    stringResource(R.string.posicion_antigua),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(12.dp))

            if (editingNote) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text(stringResource(R.string.nota_placeholder)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { editingNote = false }) {
                        Text(stringResource(R.string.cancelar))
                    }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        editingNote = false
                        scope.launch { photoRepository.updateNota(current.id, noteText.trim()) }
                    }) {
                        Text(stringResource(R.string.guardar))
                    }
                }
            } else {
                if (current.nota.isNotBlank()) {
                    Text(current.nota, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(onClick = {
                    noteText = current.nota
                    editingNote = true
                }) {
                    Text(stringResource(R.string.editar_nota))
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    shareFile(
                        context,
                        photoRepository.photoFile(current),
                        "image/jpeg",
                        current.nombre
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.compartir_foto))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    shareFile(
                        context,
                        photoRepository.jsonFile(current),
                        "application/json",
                        current.nombreJson
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.compartir_json))
            }
            if (current.tienePosicion) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val uri = Uri.parse(
                            "geo:${current.latitud},${current.longitud}" +
                                "?q=${current.latitud},${current.longitud}(${current.nombre})"
                        )
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.abrir_en_mapa))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun shareFile(
    context: android.content.Context,
    file: File,
    mimeType: String,
    title: String
) {
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

@Composable
private fun coordenadasTexto(photo: PhotoEntity): String =
    if (photo.tienePosicion) {
        stringResource(
            R.string.detalle_coordenadas,
            String.format(Locale.US, "%.6f", photo.latitud),
            String.format(Locale.US, "%.6f", photo.longitud),
            photo.precisionM?.let { String.format(Locale.US, "%.0f", it) } ?: "?"
        )
    } else {
        stringResource(R.string.detalle_sin_coordenadas)
    }

private fun formatFecha(iso: String): String = runCatching {
    ZonedDateTime.parse(iso, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale("es")))
}.getOrDefault(iso)
