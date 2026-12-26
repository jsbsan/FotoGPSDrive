package es.jsbsan.fotogpsdrive.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import es.jsbsan.fotogpsdrive.R
import es.jsbsan.fotogpsdrive.data.PhotoEntity
import es.jsbsan.fotogpsdrive.data.PhotoRepository
import es.jsbsan.fotogpsdrive.data.SettingsRepository
import es.jsbsan.fotogpsdrive.domain.LocationSnapshot
import es.jsbsan.fotogpsdrive.location.CompassTracker
import es.jsbsan.fotogpsdrive.location.LocationState
import es.jsbsan.fotogpsdrive.location.LocationTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    photoRepository: PhotoRepository,
    settingsRepository: SettingsRepository,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    // Cambia al conceder permisos para reiniciar el flujo de ubicación.
    var permissionVersion by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        permissionVersion++
    }

    fun requestPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) requestPermissions()
    }

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stringResource(R.string.camara_sin_permiso_titulo),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.camara_sin_permiso_texto))
            Spacer(Modifier.height(20.dp))
            Button(onClick = { requestPermissions() }) {
                Text(stringResource(R.string.conceder_permiso))
            }
        }
        return
    }

    val locationTracker = remember { LocationTracker(context) }
    val compassTracker = remember { CompassTracker(context) }
    val locationState by remember(permissionVersion) { locationTracker.observe() }
        .collectAsState(initial = LocationState.Buscando)
    val heading by remember { compassTracker.observe() }.collectAsState(initial = null)
    val notaTrasDisparo by settingsRepository.notaTrasDisparo.collectAsState(initial = true)

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var lastSaved by remember { mutableStateOf<PhotoEntity?>(null) }
    var noteText by remember { mutableStateOf("") }

    LaunchedEffect(message) {
        if (message != null) {
            delay(4000L)
            message = null
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lensFacing, lifecycleOwner) {
        var cancelled = false
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (cancelled) return@addListener
            val provider = providerFuture.get()
            hasFrontCamera = runCatching {
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            }.getOrDefault(false)
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()
            val selector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()
            runCatching {
                provider.unbindAll()
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                imageCapture = capture
                torchOn = false
            }.onFailure { e ->
                message = context.getString(R.string.error_camara, e.message ?: "")
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            cancelled = true
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            camera = null
            imageCapture = null
        }
    }

    fun takePhoto() {
        val capture = imageCapture ?: return
        if (capturing) return
        capturing = true
        // Posición y rumbo vigentes en el instante del disparo.
        val locationAtShutter: LocationSnapshot? =
            (locationState as? LocationState.ConPosicion)?.snapshot
        val headingAtShutter = heading
        val fechaHora = ZonedDateTime.now()
        val tempFile = File(context.cacheDir, "captura_${System.nanoTime()}.jpg")
        val output = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        capture.takePicture(
            output,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    capturing = false
                    scope.launch {
                        runCatching {
                            photoRepository.saveCapturedPhoto(
                                tempFile = tempFile,
                                fechaHora = fechaHora,
                                location = locationAtShutter,
                                heading = headingAtShutter
                            )
                        }.onSuccess { saved ->
                            lastSaved = saved
                            noteText = ""
                            message = when {
                                !saved.tienePosicion -> context.getString(
                                    R.string.foto_guardada_sin_posicion, saved.nombre
                                )
                                saved.posicionAntigua -> context.getString(
                                    R.string.foto_guardada_posicion_antigua, saved.nombre
                                )
                                else -> context.getString(R.string.foto_guardada, saved.nombre)
                            }
                        }.onFailure { e ->
                            tempFile.delete()
                            message = context.getString(
                                R.string.error_guardar_foto, e.message ?: ""
                            )
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    capturing = false
                    tempFile.delete()
                    message = context.getString(
                        R.string.error_camara, exception.message ?: ""
                    )
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(camera) {
                    detectTapGestures { offset ->
                        val meteringPoint = previewView.meteringPointFactory
                            .createPoint(offset.x, offset.y)
                        camera?.cameraControl?.startFocusAndMetering(
                            FocusMeteringAction.Builder(meteringPoint).build()
                        )
                    }
                }
                .pointerInput(camera) {
                    detectTransformGestures { _, _, zoom, _ ->
                        val cam = camera ?: return@detectTransformGestures
                        val zoomState = cam.cameraInfo.zoomState.value
                            ?: return@detectTransformGestures
                        val target = (zoomState.zoomRatio * zoom)
                            .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                        cam.cameraControl.setZoomRatio(target)
                    }
                }
        )

        // Overlay GPS (semáforo) arriba a la izquierda.
        GpsOverlay(
            state = locationState,
            nowMillis = nowMillis,
            onRequestPermission = { requestPermissions() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
        )

        // Linterna y ajustes arriba a la derecha.
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(8.dp)
        ) {
            val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
            if (hasFlash) {
                IconButton(onClick = {
                    torchOn = !torchOn
                    camera?.cameraControl?.enableTorch(torchOn)
                }) {
                    Icon(
                        imageVector = if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = stringResource(R.string.linterna),
                        tint = Color.White
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.ajustes),
                    tint = Color.White
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            message?.let {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Black.copy(alpha = 0.7f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        it,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            // Nota opcional tras disparar: la foto ya está guardada y la
            // cámara sigue usable; esta tarjeta no bloquea el disparo.
            val saved = lastSaved
            if (saved != null && notaTrasDisparo) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            stringResource(R.string.nota_titulo),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = { Text(stringResource(R.string.nota_placeholder)) },
                            singleLine = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { lastSaved = null }) {
                                Text(stringResource(R.string.sin_nota))
                            }
                            Button(onClick = {
                                val id = saved.id
                                val nota = noteText.trim()
                                lastSaved = null
                                scope.launch {
                                    photoRepository.updateNota(id, nota)
                                    message = context.getString(R.string.nota_guardada)
                                }
                            }) {
                                Text(stringResource(R.string.guardar_nota))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenGallery, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = stringResource(R.string.ver_fotos),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                // Botón de disparo grande.
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .border(5.dp, Color.White, CircleShape)
                        .padding(7.dp)
                        .background(
                            if (capturing) Color.Gray else Color.White,
                            CircleShape
                        )
                        .clickable(enabled = !capturing) { takePhoto() }
                        .semantics {
                            contentDescription = context.getString(R.string.disparar)
                        }
                )
                if (hasFrontCamera) {
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = stringResource(R.string.cambiar_camara),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.size(56.dp))
                }
            }
        }
    }
}

@Composable
private fun GpsOverlay(
    state: LocationState,
    nowMillis: Long,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (color, text) = when (state) {
        LocationState.SinPermiso ->
            Color(0xFFE53935) to stringResource(R.string.gps_sin_permiso)
        LocationState.Apagada ->
            Color(0xFFE53935) to stringResource(R.string.gps_apagado)
        LocationState.Buscando ->
            Color(0xFFE53935) to stringResource(R.string.gps_buscando)
        is LocationState.ConPosicion -> {
            val snap = state.snapshot
            val age = snap.ageSecondsAt(nowMillis)
            val accuracy = snap.accuracyMeters
            val good = accuracy != null &&
                accuracy <= LocationSnapshot.GOOD_ACCURACY_METERS &&
                age < LocationSnapshot.FRESH_SECONDS
            val dot = if (good) Color(0xFF43A047) else Color(0xFFFFB300)
            dot to stringResource(
                R.string.gps_datos,
                String.format(Locale.US, "%.6f", snap.latitude),
                String.format(Locale.US, "%.6f", snap.longitude),
                (accuracy ?: 0f).roundToInt(),
                age
            )
        }
    }
    Card(
        modifier = modifier.clickable(enabled = state is LocationState.SinPermiso) {
            onRequestPermission()
        },
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(color, CircleShape)
            )
            Spacer(Modifier.size(8.dp))
            Text(text, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
