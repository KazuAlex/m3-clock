package io.gitlab.kazualex.m3clock.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.gitlab.kazualex.m3clock.model.AppState
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Kept in device-protected storage, so that alarms still ring after a restart, before the first unlock. */
fun createAppStateStore(context: Context, scope: CoroutineScope): DataStore<AppState> {
    val storage = context.createDeviceProtectedStorageContext()
    return DataStoreFactory.create(
        serializer = AppStateSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { AppState() },
        scope = scope,
        produceFile = { storage.dataStoreFile("state.json") }
    )
}

internal object AppStateSerializer : Serializer<AppState> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = AppState()

    override suspend fun readFrom(input: InputStream): AppState = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable state", e)
    }

    override suspend fun writeTo(t: AppState, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}
