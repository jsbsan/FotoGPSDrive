package es.jsbsan.fotogpsdrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import es.jsbsan.fotogpsdrive.data.PhotoRepository
import es.jsbsan.fotogpsdrive.data.SettingsRepository
import es.jsbsan.fotogpsdrive.ui.FotoGpsApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val photoRepository = PhotoRepository(applicationContext)
        val settingsRepository = SettingsRepository(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FotoGpsApp(photoRepository, settingsRepository)
                }
            }
        }
    }
}
