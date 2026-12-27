package com.mark33.coconut.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.TargetPlatform
import com.mark33.coconut.multidevice.TargetScopeRegistry
import com.mark33.coconut.pairing.TrustedWindowsPeerRecord
import com.mark33.coconut.pairing.TrustedWindowsPeerRecordValidator
import com.mark33.coconut.remotecontrol.AllowlistedAppEntry
import com.mark33.coconut.remotecontrol.WakeTargetProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.coconutDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "coconut_local_prefs"
)

data class CoconutPreferences(
    val themeMode: CoconutThemeMode = CoconutThemeMode.TACTILE_DARK,
    val refreshInterval: TelemetryRefreshInterval = TelemetryRefreshInterval.SECONDS_15,
    val companionReferenceTag: String = "",
    val allowlistedApps: List<AllowlistedAppEntry> = emptyList(),
    val wakeProfile: WakeTargetProfile = WakeTargetProfile(),
    val grantedFolder: GrantedFolderInfo? = null,
    val completedDeviceQaIds: Set<String> = emptySet(),
    val completedReleaseGateIds: Set<String> = emptySet(),
    val deviceRole: DeviceRole = DeviceRole.CONTROLLER,
    val preferredTargetPlatform: TargetPlatform = TargetPlatform.WINDOWS,
    val targetAllowedScopes: Set<String> = TargetScopeRegistry.defaultAllowedScopes,
    val trustedWindowsPeers: List<TrustedWindowsPeerRecord> = emptyList()
)

interface PreferencesRepository {
    val preferencesFlow: Flow<CoconutPreferences>
    suspend fun setThemeMode(mode: CoconutThemeMode)
    suspend fun setRefreshInterval(interval: TelemetryRefreshInterval)
    suspend fun setCompanionReferenceTag(tag: String)
    suspend fun saveAllowlistedApps(apps: List<AllowlistedAppEntry>)
    suspend fun saveWakeProfile(profile: WakeTargetProfile)
    suspend fun saveGrantedFolder(folder: GrantedFolderInfo?)
    suspend fun saveDeviceQaCompletedIds(completedIds: Set<String>) = Unit
    suspend fun saveReleaseGateConfirmedIds(confirmedIds: Set<String>) = Unit
    suspend fun setDeviceRole(role: DeviceRole) = Unit
    suspend fun setPreferredTargetPlatform(platform: TargetPlatform) = Unit
    suspend fun saveTargetAllowedScopes(scopes: Set<String>) = Unit
    suspend fun saveTrustedWindowsPeer(peer: TrustedWindowsPeerRecord) = Unit
    suspend fun forgetTrustedWindowsPeer(deviceId: String) = Unit
    suspend fun clearTrustedWindowsPeers() = Unit
    suspend fun resetToDefaults()
}

class CoconutPreferencesRepository(
    private val context: Context
) : PreferencesRepository {

    private companion object {
        const val MAX_TRUSTED_WINDOWS_PEERS = 32
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REFRESH_INTERVAL = stringPreferencesKey("telemetry_refresh_interval")
        val COMPANION_REFERENCE_TAG = stringPreferencesKey("companion_reference_tag")
        val ALLOWLISTED_APPS_JSON = stringPreferencesKey("allowlisted_apps_json")
        val WAKE_PROFILE_JSON = stringPreferencesKey("wake_profile_json")
        val GRANTED_FOLDER_JSON = stringPreferencesKey("granted_folder_json")
        val DEVICE_QA_COMPLETED_JSON = stringPreferencesKey("device_qa_completed_ids_json")
        val RELEASE_GATES_CONFIRMED_JSON = stringPreferencesKey("release_gates_confirmed_ids_json")
        val DEVICE_ROLE = stringPreferencesKey("device_role")
        val PREFERRED_TARGET_PLATFORM = stringPreferencesKey("preferred_target_platform")
        val TARGET_ALLOWED_SCOPES_JSON = stringPreferencesKey("target_allowed_scopes_json")
        val TRUSTED_WINDOWS_PEERS_JSON = stringPreferencesKey("trusted_windows_peers_json")
    }

    override val preferencesFlow: Flow<CoconutPreferences> = context.coconutDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE]
            val themeMode = CoconutThemeMode.entries.firstOrNull { it.name == themeName }
                ?: CoconutThemeMode.TACTILE_DARK

            val intervalName = prefs[Keys.REFRESH_INTERVAL]
            val interval = TelemetryRefreshInterval.entries.firstOrNull { it.name == intervalName }
                ?: TelemetryRefreshInterval.SECONDS_15

            val referenceTag = prefs[Keys.COMPANION_REFERENCE_TAG].orEmpty()

            val allowlistedApps = prefs[Keys.ALLOWLISTED_APPS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<AllowlistedAppEntry>>(raw)
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()

            val wakeProfile = prefs[Keys.WAKE_PROFILE_JSON]?.let { raw ->
                try {
                    json.decodeFromString<WakeTargetProfile>(raw)
                } catch (_: Exception) {
                    WakeTargetProfile()
                }
            } ?: WakeTargetProfile()

            val grantedFolder = prefs[Keys.GRANTED_FOLDER_JSON]?.let { raw ->
                try {
                    json.decodeFromString<GrantedFolderInfo>(raw)
                } catch (_: Exception) {
                    null
                }
            }

            val completedQaIds = prefs[Keys.DEVICE_QA_COMPLETED_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<String>>(raw).toSet()
                } catch (_: Exception) {
                    emptySet()
                }
            } ?: emptySet()

            val confirmedReleaseGateIds = prefs[Keys.RELEASE_GATES_CONFIRMED_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<String>>(raw).toSet()
                } catch (_: Exception) {
                    emptySet()
                }
            } ?: emptySet()

            val deviceRole = prefs[Keys.DEVICE_ROLE]?.let { raw ->
                DeviceRole.entries.firstOrNull { it.name == raw }
            } ?: DeviceRole.CONTROLLER

            val preferredTargetPlatform = prefs[Keys.PREFERRED_TARGET_PLATFORM]?.let { raw ->
                TargetPlatform.entries.firstOrNull { it.name == raw }
            } ?: TargetPlatform.WINDOWS

            val targetAllowedScopes = prefs[Keys.TARGET_ALLOWED_SCOPES_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<String>>(raw)
                        .filter { it in TargetScopeRegistry.validIds }
                        .toSet()
                } catch (_: Exception) {
                    TargetScopeRegistry.defaultAllowedScopes
                }
            } ?: TargetScopeRegistry.defaultAllowedScopes

            val trustedWindowsPeers = prefs[Keys.TRUSTED_WINDOWS_PEERS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<TrustedWindowsPeerRecord>>(raw)
                        .filter { TrustedWindowsPeerRecordValidator.isValid(it) }
                        .distinctBy { it.deviceId }
                        .takeLast(MAX_TRUSTED_WINDOWS_PEERS)
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()

            CoconutPreferences(
                themeMode = themeMode,
                refreshInterval = interval,
                companionReferenceTag = referenceTag,
                allowlistedApps = allowlistedApps,
                wakeProfile = wakeProfile,
                grantedFolder = grantedFolder,
                completedDeviceQaIds = completedQaIds,
                completedReleaseGateIds = confirmedReleaseGateIds,
                deviceRole = deviceRole,
                preferredTargetPlatform = preferredTargetPlatform,
                targetAllowedScopes = targetAllowedScopes,
                trustedWindowsPeers = trustedWindowsPeers
            )
        }

    override suspend fun setThemeMode(mode: CoconutThemeMode) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setRefreshInterval(interval: TelemetryRefreshInterval) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.REFRESH_INTERVAL] = interval.name
        }
    }

    override suspend fun setCompanionReferenceTag(tag: String) {
        val sanitized = tag.trim().take(64)
        context.coconutDataStore.edit { prefs ->
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.COMPANION_REFERENCE_TAG)
            } else {
                prefs[Keys.COMPANION_REFERENCE_TAG] = sanitized
            }
        }
    }

    override suspend fun saveAllowlistedApps(apps: List<AllowlistedAppEntry>) {
        val encoded = json.encodeToString(apps)
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.ALLOWLISTED_APPS_JSON] = encoded
        }
    }

    override suspend fun saveWakeProfile(profile: WakeTargetProfile) {
        val encoded = json.encodeToString(profile)
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.WAKE_PROFILE_JSON] = encoded
        }
    }

    override suspend fun saveGrantedFolder(folder: GrantedFolderInfo?) {
        context.coconutDataStore.edit { prefs ->
            if (folder == null) {
                prefs.remove(Keys.GRANTED_FOLDER_JSON)
            } else {
                prefs[Keys.GRANTED_FOLDER_JSON] = json.encodeToString(folder)
            }
        }
    }

    override suspend fun saveDeviceQaCompletedIds(completedIds: Set<String>) {
        val sorted = completedIds.map { it.trim() }.filter { it.isNotEmpty() }.sorted()
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.DEVICE_QA_COMPLETED_JSON] = json.encodeToString(sorted)
        }
    }

    override suspend fun saveReleaseGateConfirmedIds(confirmedIds: Set<String>) {
        val sorted = confirmedIds.map { it.trim() }.filter { it.isNotEmpty() }.sorted()
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.RELEASE_GATES_CONFIRMED_JSON] = json.encodeToString(sorted)
        }
    }

    override suspend fun setDeviceRole(role: DeviceRole) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.DEVICE_ROLE] = role.name
        }
    }

    override suspend fun setPreferredTargetPlatform(platform: TargetPlatform) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_TARGET_PLATFORM] = platform.name
        }
    }

    override suspend fun saveTargetAllowedScopes(scopes: Set<String>) {
        val sanitized = scopes.filter { it in TargetScopeRegistry.validIds }.sorted()
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.TARGET_ALLOWED_SCOPES_JSON] = json.encodeToString(sanitized)
        }
    }

    override suspend fun saveTrustedWindowsPeer(peer: TrustedWindowsPeerRecord) {
        require(TrustedWindowsPeerRecordValidator.isValid(peer)) {
            "The Windows peer record does not match its advertised public-key identity."
        }
        context.coconutDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_WINDOWS_PEERS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<TrustedWindowsPeerRecord>>(raw)
                        .filter { TrustedWindowsPeerRecordValidator.isValid(it) }
                        .distinctBy { it.deviceId }
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()
            val updated = (current.filterNot { it.deviceId == peer.deviceId } + peer)
                .takeLast(MAX_TRUSTED_WINDOWS_PEERS)
            prefs[Keys.TRUSTED_WINDOWS_PEERS_JSON] = json.encodeToString(updated)
        }
    }

    override suspend fun forgetTrustedWindowsPeer(deviceId: String) {
        val sanitizedDeviceId = deviceId.trim()
        context.coconutDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_WINDOWS_PEERS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<TrustedWindowsPeerRecord>>(raw)
                        .filter { TrustedWindowsPeerRecordValidator.isValid(it) }
                        .distinctBy { it.deviceId }
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()
            val updated = current.filterNot { it.deviceId == sanitizedDeviceId }
            if (updated.isEmpty()) {
                prefs.remove(Keys.TRUSTED_WINDOWS_PEERS_JSON)
            } else {
                prefs[Keys.TRUSTED_WINDOWS_PEERS_JSON] = json.encodeToString(updated)
            }
        }
    }

    override suspend fun clearTrustedWindowsPeers() {
        context.coconutDataStore.edit { prefs ->
            prefs.remove(Keys.TRUSTED_WINDOWS_PEERS_JSON)
        }
    }

    override suspend fun resetToDefaults() {
        context.coconutDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
