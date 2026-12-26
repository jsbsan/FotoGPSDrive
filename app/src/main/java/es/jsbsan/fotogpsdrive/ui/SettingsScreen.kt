package es.jsbsan.fotogpsdrive.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.jsbsan.fotogpsdrive.BuildConfig
import es.jsbsan.fotogpsdrive.R
import es.jsbsan.fotogpsdrive.data.SettingsRepository
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val notaTrasDisparo by settingsRepository.notaTrasDisparo.collectAsState(initial = true)

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.volver)
                )
            }
            Text(
                stringResource(R.string.ajustes_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        }
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.ajuste_nota_tras_disparo),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.ajuste_nota_tras_disparo_desc),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Switch(
                    checked = notaTrasDisparo,
                    onCheckedChange = { value ->
                        scope.launch { settingsRepository.setNotaTrasDisparo(value) }
                    }
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.ajustes_aviso_almacenamiento),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
