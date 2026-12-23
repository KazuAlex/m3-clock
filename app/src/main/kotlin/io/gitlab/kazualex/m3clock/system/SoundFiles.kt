// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.net.toUri
import androidx.core.os.UserManagerCompat
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Copies of the sounds of the alarms, so that they still play when the original is gone. They are in
 * device-protected storage, to be readable before the phone is first unlocked.
 */
class SoundFiles(private val context: Context) {
    private val folder get() = context.createDeviceProtectedStorageContext().filesDir.resolve("sounds")

    fun copyOf(sound: Sound): File = folder.resolve(
        when (sound) {
            Sound.Default -> "default"
            is Sound.Phone -> UUID.nameUUIDFromBytes(sound.uri.toByteArray()).toString()
            is Sound.File -> sound.id
        }
    )

    /** Where to play this sound from, best first. */
    fun sourcesOf(sound: Sound): List<Uri> {
        val copy = copyOf(sound).takeIf { it.exists() }?.toUri()
        return when (sound) {
            // It follows the phone's settings, which the copy does not.
            Sound.Default -> listOfNotNull(original(sound), copy)

            else -> listOfNotNull(copy, original(sound))
        }
    }

    private fun original(sound: Sound): Uri? = when (sound) {
        // The phone's sounds cannot be listed before the first unlock.
        Sound.Default -> if (UserManagerCompat.isUserUnlocked(context)) {
            context.clockApplication.phoneSounds.default?.uri?.toUri()
        } else {
            null
        }

        is Sound.Phone -> sound.uri.toUri()

        is Sound.File -> null
    }

    /** Null when the file cannot be read or has no sound. */
    fun import(uri: Uri): Sound.File? {
        val sound = Sound.File(id = UUID.randomUUID().toString(), name = nameOf(uri))
        val copy = copyOf(sound)
        if (copy(uri, copy) && hasAudio(copy)) return sound
        copy.delete()
        return null
    }

    private fun copy(uri: Uri, target: File): Boolean = try {
        folder.mkdirs()
        val partial = folder.resolve("${target.name}.partial")
        context.contentResolver.openInputStream(uri)?.use { input ->
            partial.outputStream().use { input.copyTo(it) }
        } != null && partial.renameTo(target)
    } catch (e: IOException) {
        Log.w(TAG, "Could not copy the sound", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to copy the sound", e)
        false
    }

    private fun nameOf(uri: Uri): String {
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME)
        val name = context.contentResolver.query(uri, columns, null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        return (name ?: uri.lastPathSegment.orEmpty()).substringBeforeLast('.')
    }

    private fun hasAudio(file: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        } catch (e: RuntimeException) {
            // What Android throws for a file it cannot read.
            Log.w(TAG, "Not a sound", e)
            false
        } finally {
            retriever.release()
        }
    }

    /**
     * Copies the phone's sounds that alarms use, and deletes the copies no alarm uses. Recent ones are
     * kept: the alarm may not be saved yet.
     */
    fun update(state: AppState, now: Long) {
        val alerts = state.alarms.map { it.alert } + state.active.map { it.alarm.alert } + state.defaultAlert
        val sounds = alerts.mapNotNull { it.sound }.toSet() + Sound.Default
        sounds.forEach { sound ->
            val target = copyOf(sound)
            if (sound == Sound.Default || !target.exists()) original(sound)?.let { copy(it, target) }
        }
        val used = sounds.map { copyOf(it).name }
        folder.listFiles().orEmpty()
            .filter { it.name !in used && now - it.lastModified() > KEPT_FOR }
            .forEach { it.delete() }
    }

    private companion object {
        const val TAG = "M3Clock"
        val KEPT_FOR = TimeUnit.DAYS.toMillis(1)
    }
}
