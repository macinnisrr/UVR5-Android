package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.OutputFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "uvr_studio_prefs")

data class StudioPreferences(
    val autoOpenMixer: Boolean = false,
    val defaultNormalize: Boolean = true,
    val defaultFftSize: Int = 2048,
    val defaultOutputFormat: OutputFormat = OutputFormat.WAV_16,
    val favoriteModelIds: Set<String> = setOf(
        "mdx_net_inst_hq3",
        "bs_roformer_vocal_pro",
        "htdemucs_6s",
        "htdemucs_v4_4stem",
        "mel_band_roformer_vocal_kim",
        "vr_dereverb"
    )
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AUTO_OPEN_MIXER = booleanPreferencesKey("auto_open_mixer")
        val DEFAULT_NORMALIZE = booleanPreferencesKey("default_normalize")
        val DEFAULT_FFT_SIZE = intPreferencesKey("default_fft_size")
        val DEFAULT_OUTPUT_FORMAT = stringPreferencesKey("default_output_format")
        val FAVORITE_MODELS = stringSetPreferencesKey("favorite_model_ids")
    }

    val preferences: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        StudioPreferences(
            autoOpenMixer = prefs[Keys.AUTO_OPEN_MIXER] ?: false,
            defaultNormalize = prefs[Keys.DEFAULT_NORMALIZE] ?: true,
            defaultFftSize = prefs[Keys.DEFAULT_FFT_SIZE] ?: 2048,
            defaultOutputFormat = OutputFormat.fromId(
                prefs[Keys.DEFAULT_OUTPUT_FORMAT] ?: OutputFormat.WAV_16.id
            ),
            favoriteModelIds = prefs[Keys.FAVORITE_MODELS] ?: StudioPreferences().favoriteModelIds
        )
    }

    suspend fun setAutoOpenMixer(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_OPEN_MIXER] = enabled }
    }

    suspend fun setDefaultNormalize(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.DEFAULT_NORMALIZE] = enabled }
    }

    suspend fun setDefaultFftSize(fftSize: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FFT_SIZE] = fftSize }
    }

    suspend fun setDefaultOutputFormat(format: OutputFormat) {
        context.studioDataStore.edit { it[Keys.DEFAULT_OUTPUT_FORMAT] = format.id }
    }

    suspend fun toggleFavoriteModel(modelId: String) {
        context.studioDataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_MODELS] ?: StudioPreferences().favoriteModelIds).toMutableSet()
            if (!current.add(modelId)) {
                current.remove(modelId)
            }
            prefs[Keys.FAVORITE_MODELS] = current
        }
    }
}
