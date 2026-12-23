package com.skystone1000.offstream.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import com.skystone1000.offstream.userdata.dataOr
import com.skystone1000.offstream.userdata.tryUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val AskedForMedia = booleanPreferencesKey("asked_for_media")

/** What is only true on this phone. It is a file of its own, which neither backups nor Android's move to a new phone take along. */
class DeviceState(private val store: DataStore<Preferences>, scope: CoroutineScope) {
    /** The user has turned the media permission down at least once. Null until it has been read. */
    val askedForMedia: StateFlow<Boolean?> = store.dataOr(emptyPreferences()).map { it[AskedForMedia] ?: false }.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setAskedForMedia() { store.tryUpdate { old -> old.toMutablePreferences().apply { this[AskedForMedia] = true } } }
}
