package es.jsbsan.fotogpsdrive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import es.jsbsan.fotogpsdrive.data.PhotoRepository
import es.jsbsan.fotogpsdrive.data.SettingsRepository

private sealed interface Screen {
    data object Camera : Screen
    data object Gallery : Screen
    data class Detail(val photoId: String) : Screen
    data object Settings : Screen
}

@Composable
fun FotoGpsApp(
    photoRepository: PhotoRepository,
    settingsRepository: SettingsRepository
) {
    var screenName by rememberSaveable { mutableStateOf("camera") }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }

    val screen: Screen = when (screenName) {
        "gallery" -> Screen.Gallery
        "detail" -> detailId?.let { Screen.Detail(it) } ?: Screen.Gallery
        "settings" -> Screen.Settings
        else -> Screen.Camera
    }

    BackHandler(enabled = screen !is Screen.Camera) {
        screenName = when (screen) {
            is Screen.Detail -> "gallery"
            else -> "camera"
        }
    }

    when (screen) {
        Screen.Camera -> CameraScreen(
            photoRepository = photoRepository,
            settingsRepository = settingsRepository,
            onOpenGallery = { screenName = "gallery" },
            onOpenSettings = { screenName = "settings" }
        )
        Screen.Gallery -> GalleryScreen(
            photoRepository = photoRepository,
            onBack = { screenName = "camera" },
            onOpenDetail = { id ->
                detailId = id
                screenName = "detail"
            }
        )
        is Screen.Detail -> DetailScreen(
            photoRepository = photoRepository,
            photoId = screen.photoId,
            onBack = { screenName = "gallery" }
        )
        Screen.Settings -> SettingsScreen(
            settingsRepository = settingsRepository,
            onBack = { screenName = "camera" }
        )
    }
}
