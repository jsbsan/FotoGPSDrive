package es.jsbsan.fotogpsdrive.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ajustes")

class SettingsRepository(private val context: Context) {
    private val notaTrasDisparoKey = booleanPreferencesKey("nota_tras_disparo")

    /** Pedir nota opcional tras disparar (sin bloquear la cámara). */
    val notaTrasDisparo: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[notaTrasDisparoKey] ?: true }

    suspend fun setNotaTrasDisparo(value: Boolean) {
        context.dataStore.edit { prefs -> prefs[notaTrasDisparoKey] = value }
    }
}
