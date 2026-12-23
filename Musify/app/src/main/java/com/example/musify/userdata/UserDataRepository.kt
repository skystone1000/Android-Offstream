package com.example.musify.userdata

import androidx.datastore.core.DataStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

val UserDataSerializer = JsonSerializer(UserData.serializer(), UserData())

/**
 * Likes, playlists and history, kept in one file. [data] is null until it has been read once. Everything here goes by the ids of the
 * last scan ([phone]): what is stored under other ids is matched before anybody sees it or changes it, and saved after each scan.
 */
class UserDataRepository(
    private val store: DataStore<UserData>, private val scope: CoroutineScope, private val phone: StateFlow<PhoneFiles?>,
    private val canReadSubtitle: (uri: String) -> Boolean, matchOn: CoroutineDispatcher = Dispatchers.Default,
) {
    val data: StateFlow<UserData?> = combine(store.dataOr(UserData()), phone) { data, phone -> data.on(phone) }
        .flowOn(matchOn).stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch { phone.filterNotNull().collect { update { this } } }
    }

    private fun UserData.on(phone: PhoneFiles?): UserData {
        if (phone == null) return this
        val matched = matched(phone)
        // The permission to read a file that the user picked stays on the phone where they did.
        return if (mediaVersion.isEmpty() || mediaVersion == phone.version) matched else matched.keepSubtitles(canReadSubtitle)
    }

    /** Before the change, because the change is about ids of today. And after it, so that new ids get their file. */
    private suspend fun save(op: (UserData) -> UserData): Boolean = store.tryUpdate { old -> phone.value.let { op(old.on(it)).on(it) } }

    /** Changes are applied in the order they are made. */
    fun update(op: UserData.() -> UserData) {
        scope.launch { save(op) }
    }

    /** Like [update], for a change that also returns something, such as the id of a new playlist. Null when it couldn't be saved. */
    suspend fun <T : Any> updateAndGet(op: UserData.() -> Pair<UserData, T>): T? {
        var result: T? = null
        return if (save { old -> old.op().also { result = it.second }.first }) result else null
    }
}
