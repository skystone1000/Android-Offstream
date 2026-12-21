package com.example.musify.userdata

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

object UserDataSerializer : Serializer<UserData> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = UserData()

    override suspend fun readFrom(input: InputStream): UserData = try {
        json.decodeFromString(UserData.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("userdata.json can't be read", e)
    }

    override suspend fun writeTo(t: UserData, output: OutputStream) =
        output.write(json.encodeToString(UserData.serializer(), t).encodeToByteArray())
}

/** Likes, playlists, history and the last queue, kept in one file. [data] is null until it has been read once. */
class UserDataRepository(private val store: DataStore<UserData>, private val scope: CoroutineScope) {
    val data: StateFlow<UserData?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun loaded(): UserData = data.filterNotNull().first()

    /** Changes are applied in the order they are made. */
    fun update(op: UserData.() -> UserData) {
        scope.launch { store.updateData { it.op() } }
    }

    /** Like [update], for a change that also returns something, such as the id of a new playlist. */
    suspend fun <T> updateAndGet(op: UserData.() -> Pair<UserData, T>): T {
        var result: T? = null
        store.updateData { old -> old.op().also { result = it.second }.first }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
}
