package es.sermas.nominamir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import es.sermas.nominamir.core.AppState
import es.sermas.nominamir.core.LoadedState
import es.sermas.nominamir.core.decodeState
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.core.encodeState
import es.sermas.nominamir.core.normalizeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.IOException

val Context.nominaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mi_nomina_mir_madrid",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

interface StateRepository {
    suspend fun load(): LoadedState
    suspend fun save(state: AppState): Boolean
    suspend fun reset(): Boolean
}

class DataStoreStateRepository(
    private val dataStore: DataStore<Preferences>
) : StateRepository {

    override suspend fun load(): LoadedState {
        return try {
            val prefs = dataStore.data.first()
            val raw = prefs[STATE_JSON_KEY]
                ?: return LoadedState(state = defaultState(), error = false)
            decodeState(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            LoadedState(state = defaultState(), error = true)
        } catch (_: Exception) {
            LoadedState(state = defaultState(), error = true)
        }
    }

    override suspend fun save(state: AppState): Boolean {
        return try {
            val normalized = normalizeState(state)
            val json = encodeState(normalized)
            dataStore.edit { prefs ->
                prefs[STATE_JSON_KEY] = json
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun reset(): Boolean {
        return try {
            dataStore.edit { prefs ->
                prefs.remove(STATE_JSON_KEY)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        internal val STATE_JSON_KEY = stringPreferencesKey("app_state_v1")
    }
}
