// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.modules.SerializersModule

/** Kept in device-protected storage, so that alarms still ring after a restart, before the first unlock. */
fun createAppStateStore(context: Context, scope: CoroutineScope): DataStore<AppState> {
    // Not dataStoreFile(), which goes back to the usual storage, unreadable until then.
    val file = context.createDeviceProtectedStorageContext().filesDir.resolve("state.json")
    return DataStoreFactory.create(
        serializer = AppStateSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { AppState() },
        scope = scope,
        produceFile = { file }
    )
}

internal object AppStateSerializer : Serializer<AppState> {
    private val json = Json {
        ignoreUnknownKeys = true
        serializersModule = SerializersModule {
            // The app used to have its own sounds. Without this, nothing at all could be read.
            polymorphicDefaultDeserializer(Sound::class) { Sound.Default.serializer() }
        }
    }

    override val defaultValue = AppState()

    override suspend fun readFrom(input: InputStream): AppState = try {
        val saved = json.parseToJsonElement(input.readBytes().decodeToString())
        json.decodeFromJsonElement<AppState>(saved.withTimers()).withCurrentCities()
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable state", e)
    }

    override suspend fun writeTo(t: AppState, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}

/** The first versions only had one timer. Without a duration, it was not in use. */
private fun JsonElement.withTimers(): JsonElement {
    val timer = (this as? JsonObject)?.get("timer") as? JsonObject
    return if (timer == null || "total" !in timer) this else JsonObject(this + ("timers" to JsonArray(listOf(timer))))
}

/** The only cities of the first versions, and what they are called now. */
private val FIRST_CITIES = mapOf(
    "Montreal" to "Montreal CA",
    "Dakar" to "Dakar SN",
    "Tokyo" to "Tokyo JP",
    "Noumea" to "Nouméa NC",
    "Paris" to "Paris FR",
    "London" to "London GB",
    "NewYork" to "New York US",
    "Mumbai" to "Mumbai IN",
    "Sydney" to "Sydney AU",
    "SaoPaulo" to "São Paulo BR"
)

/** They were always shown in the same order. */
private fun AppState.withCurrentCities() = if (cities.any { it in FIRST_CITIES }) {
    copy(cities = FIRST_CITIES.filterKeys { it in cities }.values.toList())
} else {
    this
}
