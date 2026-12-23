package com.skystone1000.offstream.userdata

import androidx.datastore.core.DataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val UserDataSerializer = JsonSerializer(UserData.serializer(), UserData())

/**
 * Likes, playlists and history, kept in one file. [data] is null until it has been read once. Everything here goes by the ids of the
 * last scan ([phone]): what is stored under other ids is matched before anybody sees it or changes it, and saved after each scan.
 */
class UserDataRepository(
    private val store: DataStore<UserData>, private val scope: CoroutineScope, private val phone: StateFlow<PhoneFiles?>,
    private val canReadSubtitle: (uri: String) -> Boolean, private val matchOn: CoroutineDispatcher = Dispatchers.Default,
    /** Offstream was installed, not updated. */
    private val isNewInstall: () -> Boolean = { false },
) {
    val data: StateFlow<UserData?> = combine(store.dataOr(UserData()), phone) { data, phone -> on(phone, data) }
        .flowOn(matchOn).stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch { phone.filterNotNull().collect { update { this } } }
    }

    /** [stored] under the ids of [phone]. */
    fun on(phone: PhoneFiles?, stored: UserData): UserData {
        if (phone == null) return stored
        // Data without a version is from before Offstream stored files, and its ids are good. But not if Android moved it here from another phone.
        val isMoved = stored.mediaVersion.isEmpty() && phone.version.isNotEmpty() && stored != UserData() && isNewInstall()
        val matched = if (isMoved) stored.matched(phone, trustIds = false) else stored.matched(phone)
        // The permission to read a file that the user picked stays on the phone where they did.
        return if (stored.mediaVersion.isEmpty() || stored.mediaVersion == phone.version) matched else matched.keepSubtitles(canReadSubtitle)
    }

    /**
     * Matches before the change, because that is about ids of today, and after it, so that new ids get their file. DataStore runs this where it was
     * called, which is the main thread, so it moves away from there; inside of DataStore's own turn, so that the order stays.
     */
    private suspend fun save(op: (UserData, PhoneFiles?) -> UserData): Boolean = store.tryUpdate { old ->
        withContext(matchOn) { phone.value.let { phone -> on(phone, op(on(phone, old), phone)) } }
    }

    /** Changes are applied in the order they are made. */
    fun update(op: UserData.() -> UserData) {
        scope.launch { save { user, _ -> user.op() } }
    }

    /** What is stored, or null when it can't be read. Unlike [data], this never stands in with nothing. */
    suspend fun current(): UserData? = try {
        on(phone.value, store.data.first())
    } catch (_: IOException) {
        null
    }

    /** Adds what a backup holds. False when it couldn't be saved. */
    suspend fun restore(backup: UserData): Boolean = save { user, phone -> user.plus(backup.forPhone(phone)) }

    /** Takes what isn't on the phone out of a playlist or Liked. Without a scan nobody knows what that is, and nothing goes. */
    fun removeMissing(playlistId: String) {
        scope.launch { save { user, phone -> if (phone == null) user else user.removeMissing(playlistId, phone::isMissing) } }
    }

    /** Like [update], for a change that also returns something, such as the id of a new playlist. Null when it couldn't be saved. */
    suspend fun <T : Any> updateAndGet(op: UserData.() -> Pair<UserData, T>): T? {
        var result: T? = null
        return if (save { old, _ -> old.op().also { result = it.second }.first }) result else null
    }
}
