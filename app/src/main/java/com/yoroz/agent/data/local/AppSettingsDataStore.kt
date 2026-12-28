package com.yoroz.agent.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yorozSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yoroz_app_settings"
)

class AppSettingsDataStore(context: Context) {
    private val dataStore = context.applicationContext.yorozSettingsDataStore

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
            useBrandSeedPalette = prefs[KEY_BRAND_SEED] ?: true,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
            requireBiometricForHighRisk = prefs[KEY_BIOMETRIC_HIGH_RISK] ?: true,
            singleOwnerGatewayOnly = prefs[KEY_SINGLE_OWNER] ?: true
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val current = AppSettings(
                useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
                useBrandSeedPalette = prefs[KEY_BRAND_SEED] ?: true,
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false,
                requireBiometricForHighRisk = prefs[KEY_BIOMETRIC_HIGH_RISK] ?: true,
                singleOwnerGatewayOnly = prefs[KEY_SINGLE_OWNER] ?: true
            )
            val next = transform(current)
            prefs[KEY_DYNAMIC_COLOR] = next.useDynamicColor
            prefs[KEY_BRAND_SEED] = next.useBrandSeedPalette
            prefs[KEY_THEME_MODE] = next.themeMode.name
            prefs[KEY_REDUCED_MOTION] = next.reducedMotion
            prefs[KEY_BIOMETRIC_HIGH_RISK] = next.requireBiometricForHighRisk
            prefs[KEY_SINGLE_OWNER] = next.singleOwnerGatewayOnly
        }
    }

    companion object {
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_BRAND_SEED = booleanPreferencesKey("use_brand_seed_palette")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        private val KEY_BIOMETRIC_HIGH_RISK = booleanPreferencesKey("require_biometric_high_risk")
        private val KEY_SINGLE_OWNER = booleanPreferencesKey("single_owner_gateway_only")
    }
}
