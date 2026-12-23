package com.skystone1000.offstream.userdata

import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val TAG = "OffstreamStores"
private const val RETRY_READ_MS = 2_000L
private val json = Json { ignoreUnknownKeys = true }

/** Keeps a [T] as one JSON file. */
class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        json.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("The stored data can't be read", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) = output.write(json.encodeToString(serializer, t).encodeToByteArray())
}

/** The stored data. While it can't be read, [fallback] stands in for it and reading is tried again. */
fun <T> DataStore<T>.dataOr(fallback: T): Flow<T> = data.retryWhen { e, _ ->
    if (e !is IOException) return@retryWhen false
    Log.w(TAG, "Couldn't read", e)
    emit(fallback)
    delay(RETRY_READ_MS)
    true
}

/** Changes the stored data. False when it couldn't be written, for example because the phone's storage is full. */
suspend fun <T> DataStore<T>.tryUpdate(transform: suspend (T) -> T): Boolean = try {
    updateData(transform)
    true
} catch (e: IOException) {
    Log.w(TAG, "Couldn't save", e)
    false
}
