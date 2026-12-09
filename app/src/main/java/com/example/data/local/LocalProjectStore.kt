package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kodaDataStore: DataStore<Preferences> by preferencesDataStore(name = "koda_local_store")

class LocalProjectStore(private val context: Context) {

    private val guestModeKey = booleanPreferencesKey("guest_mode_enabled")

    private fun treeUriKey(projectId: String) = stringPreferencesKey("project_tree_uri_$projectId")
    private fun activeProjectKey(userId: String) = stringPreferencesKey("active_project_$userId")
    private fun activeSessionKey(userId: String) = stringPreferencesKey("active_session_$userId")
    private fun activeChatSessionKey(userId: String) = stringPreferencesKey("active_chat_session_$userId")
    private fun activeCodeSessionKey(userId: String) = stringPreferencesKey("active_code_session_$userId")

    val guestModeEnabled: Flow<Boolean> = context.kodaDataStore.data.map { prefs ->
        prefs[guestModeKey] ?: false
    }

    suspend fun setGuestModeEnabled(enabled: Boolean) {
        context.kodaDataStore.edit { prefs ->
            prefs[guestModeKey] = enabled
        }
    }

    val allProjectTreeUris: Flow<Map<String, String>> = context.kodaDataStore.data.map { prefs ->
        val prefix = "project_tree_uri_"
        prefs.asMap().entries.mapNotNull { (key, value) ->
            val name = key.name
            if (name.startsWith(prefix) && value is String) {
                name.removePrefix(prefix) to value
            } else null
        }.toMap()
    }

    fun observeActiveProjectId(userId: String): Flow<String?> =
        context.kodaDataStore.data.map { it[activeProjectKey(userId)] }

    fun observeActiveSessionId(userId: String): Flow<String?> =
        context.kodaDataStore.data.map { it[activeSessionKey(userId)] }

    fun observeActiveChatSessionId(userId: String): Flow<String?> =
        context.kodaDataStore.data.map { it[activeChatSessionKey(userId)] ?: it[activeSessionKey(userId)] }

    fun observeActiveCodeSessionId(userId: String): Flow<String?> =
        context.kodaDataStore.data.map { it[activeCodeSessionKey(userId)] }

    suspend fun saveProjectTreeUri(projectId: String, uriString: String) {
        context.kodaDataStore.edit { prefs ->
            prefs[treeUriKey(projectId)] = uriString
        }
    }

    suspend fun removeProjectTreeUri(projectId: String) {
        context.kodaDataStore.edit { prefs ->
            prefs.remove(treeUriKey(projectId))
        }
    }

    suspend fun setActiveProjectId(userId: String, projectId: String?) {
        context.kodaDataStore.edit { prefs ->
            if (projectId.isNullOrBlank()) prefs.remove(activeProjectKey(userId))
            else prefs[activeProjectKey(userId)] = projectId
        }
    }

    suspend fun setActiveSessionId(userId: String, sessionId: String?) {
        context.kodaDataStore.edit { prefs ->
            if (sessionId.isNullOrBlank()) prefs.remove(activeSessionKey(userId))
            else prefs[activeSessionKey(userId)] = sessionId
        }
    }

    suspend fun setActiveChatSessionId(userId: String, sessionId: String?) {
        context.kodaDataStore.edit { prefs ->
            if (sessionId.isNullOrBlank()) prefs.remove(activeChatSessionKey(userId))
            else prefs[activeChatSessionKey(userId)] = sessionId
        }
    }

    suspend fun setActiveCodeSessionId(userId: String, sessionId: String?) {
        context.kodaDataStore.edit { prefs ->
            if (sessionId.isNullOrBlank()) prefs.remove(activeCodeSessionKey(userId))
            else prefs[activeCodeSessionKey(userId)] = sessionId
        }
    }
}
