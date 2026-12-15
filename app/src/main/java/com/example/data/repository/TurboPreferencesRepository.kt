package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.GameProfile
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.RecordingSettings
import com.example.data.model.TurboProfileMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.turboDataStore: DataStore<Preferences> by preferencesDataStore(name = "game_turbo_prefs")

class TurboPreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val PINNED_PACKAGES = stringSetPreferencesKey("pinned_packages")
        val GAME_PROFILES_JSON = stringPreferencesKey("game_profiles_json")
        val GLOBAL_SETTINGS_JSON = stringPreferencesKey("global_settings_v2_json")
        val RECORDING_SETTINGS_JSON = stringPreferencesKey("recording_settings_json")
        val SIDEBAR_QUICK_APPS_JSON = stringPreferencesKey("sidebar_quick_apps_json")
    }

    val pinnedPackagesFlow: Flow<Set<String>> = context.turboDataStore.data.map { prefs ->
        prefs[Keys.PINNED_PACKAGES] ?: emptySet()
    }

    val gameProfilesFlow: Flow<Map<String, GameProfile>> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.GAME_PROFILES_JSON] ?: return@map emptyMap()
        runCatching { json.decodeFromString<Map<String, GameProfile>>(raw) }.getOrDefault(emptyMap())
    }

    val globalSettingsFlow: Flow<GlobalTurboSettings> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.GLOBAL_SETTINGS_JSON] ?: return@map GlobalTurboSettings()
        runCatching { json.decodeFromString<GlobalTurboSettings>(raw) }.getOrDefault(GlobalTurboSettings())
    }

    val recordingSettingsFlow: Flow<RecordingSettings> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECORDING_SETTINGS_JSON] ?: return@map RecordingSettings()
        runCatching { json.decodeFromString<RecordingSettings>(raw) }.getOrDefault(RecordingSettings())
    }

    val sidebarQuickAppsFlow: Flow<List<String>> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.SIDEBAR_QUICK_APPS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun setAppPinned(packageName: String, pinned: Boolean) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (pinned) {
                current.add(packageName)
            } else {
                current.remove(packageName)
            }
            prefs[Keys.PINNED_PACKAGES] = current

            if (pinned) {
                val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
                if (!profiles.containsKey(packageName)) {
                    profiles[packageName] = GameProfile(packageName = packageName)
                    prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
                }
            }
        }
    }

    suspend fun ensureDefaultGamesPinned(gamePackageNames: List<String>) {
        if (gamePackageNames.isEmpty()) return
        context.turboDataStore.edit { prefs ->
            val existing = prefs[Keys.PINNED_PACKAGES]
            if (existing == null) {
                prefs[Keys.PINNED_PACKAGES] = gamePackageNames.toSet()
                val profiles = gamePackageNames.associateWith { pkg ->
                    GameProfile(
                        packageName = pkg,
                        profileMode = TurboProfileMode.ESPORTS,
                        enableDndOnLaunch = false,
                        mediaVolumePercent = 80,
                        keepScreenOn = true
                    )
                }
                prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
            }
        }
    }

    suspend fun ensureDefaultSidebarQuickApps(defaultPackages: List<String>) {
        if (defaultPackages.isEmpty()) return
        context.turboDataStore.edit { prefs ->
            if (prefs[Keys.SIDEBAR_QUICK_APPS_JSON] == null) {
                val initial = defaultPackages.distinct().take(MAX_SIDEBAR_QUICK_APPS)
                prefs[Keys.SIDEBAR_QUICK_APPS_JSON] = json.encodeToString(initial)
            }
        }
    }

    suspend fun toggleSidebarQuickApp(packageName: String): Boolean {
        var added = false
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.SIDEBAR_QUICK_APPS_JSON]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }?.toMutableList() ?: mutableListOf()

            if (packageName in current) {
                current.remove(packageName)
                added = false
            } else if (current.size < MAX_SIDEBAR_QUICK_APPS) {
                current.add(packageName)
                added = true
            }
            prefs[Keys.SIDEBAR_QUICK_APPS_JSON] = json.encodeToString(current)
        }
        return added
    }

    suspend fun setSidebarQuickApps(packages: List<String>) {
        context.turboDataStore.edit { prefs ->
            prefs[Keys.SIDEBAR_QUICK_APPS_JSON] = json.encodeToString(
                packages.distinct().take(MAX_SIDEBAR_QUICK_APPS)
            )
        }
    }

    suspend fun moveSidebarQuickApp(packageName: String, delta: Int) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.SIDEBAR_QUICK_APPS_JSON]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }?.toMutableList() ?: return@edit
            val idx = current.indexOf(packageName)
            if (idx < 0) return@edit
            val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
            if (idx != targetIdx) {
                val moved = current.removeAt(idx)
                current.add(targetIdx, moved)
                prefs[Keys.SIDEBAR_QUICK_APPS_JSON] = json.encodeToString(current)
            }
        }
    }

    suspend fun reorderSidebarQuickApps(fromIndex: Int, toIndex: Int) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.SIDEBAR_QUICK_APPS_JSON]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }?.toMutableList() ?: return@edit
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return@edit
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            prefs[Keys.SIDEBAR_QUICK_APPS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun saveGameProfile(profile: GameProfile) {
        context.turboDataStore.edit { prefs ->
            val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
            profiles[profile.packageName] = profile
            prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
        }
    }

    suspend fun recordGameLaunch(packageName: String) {
        context.turboDataStore.edit { prefs ->
            val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
            val current = profiles[packageName] ?: GameProfile(packageName = packageName)
            profiles[packageName] = current.copy(
                lastLaunchedMillis = System.currentTimeMillis(),
                launchCount = current.launchCount + 1
            )
            prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
        }
    }

    suspend fun updateGlobalSettings(transform: (GlobalTurboSettings) -> GlobalTurboSettings) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.GLOBAL_SETTINGS_JSON]?.let {
                runCatching { json.decodeFromString<GlobalTurboSettings>(it) }.getOrNull()
            } ?: GlobalTurboSettings()
            prefs[Keys.GLOBAL_SETTINGS_JSON] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateRecordingSettings(transform: (RecordingSettings) -> RecordingSettings) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.RECORDING_SETTINGS_JSON]?.let {
                runCatching { json.decodeFromString<RecordingSettings>(it) }.getOrNull()
            } ?: RecordingSettings()
            prefs[Keys.RECORDING_SETTINGS_JSON] = json.encodeToString(transform(current))
        }
    }

    private fun decodeProfiles(raw: String?): Map<String, GameProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, GameProfile>>(raw) }.getOrDefault(emptyMap())
    }

    companion object {
        const val MAX_SIDEBAR_QUICK_APPS = 20
    }
}
