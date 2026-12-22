package com.example.musify.userdata

import androidx.datastore.core.DataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

val UserDataSerializer = JsonSerializer(UserData.serializer(), UserData())

/** Likes, playlists and history, kept in one file. [data] is null until it has been read once. */
class UserDataRepository(private val store: DataStore<UserData>, private val scope: CoroutineScope) {
    val data: StateFlow<UserData?> = store.dataOr(UserData()).stateIn(scope, SharingStarted.Eagerly, null)

    /** Changes are applied in the order they are made. */
    fun update(op: UserData.() -> UserData) {
        scope.launch { store.tryUpdate { it.op() } }
    }

    /** Like [update], for a change that also returns something, such as the id of a new playlist. Null when it couldn't be saved. */
    suspend fun <T : Any> updateAndGet(op: UserData.() -> Pair<UserData, T>): T? {
        var result: T? = null
        return if (store.tryUpdate { old -> old.op().also { result = it.second }.first }) result else null
    }
}
