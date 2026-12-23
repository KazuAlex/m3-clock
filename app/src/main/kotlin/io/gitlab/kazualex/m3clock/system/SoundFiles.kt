package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * The audio files chosen for the alarms. They are copied, so that alarms still sound when the original
 * is deleted, and into device-protected storage, to be readable before the phone is first unlocked.
 */
class SoundFiles(private val context: Context) {
    private val folder get() = context.createDeviceProtectedStorageContext().filesDir.resolve("sounds")

    fun file(sound: Sound.File): File = folder.resolve(sound.id)

    /** Null when the file cannot be read or has no sound. */
    fun import(uri: Uri): Sound.File? {
        val sound = Sound.File(id = UUID.randomUUID().toString(), name = nameOf(uri))
        val copy = file(sound)
        val isCopied = try {
            folder.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { input.copyTo(it) }
            } != null
        } catch (e: IOException) {
            Log.w(TAG, "Could not copy the sound", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to copy the sound", e)
            false
        }
        if (isCopied && hasAudio(copy)) return sound
        copy.delete()
        return null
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

    /** Deletes the files no alarm uses. Recent ones are kept: the alarm may not be saved yet. */
    fun clean(state: AppState, now: Long) {
        val alerts = state.alarms.map { it.alert } + state.active.map { it.alarm.alert } + state.defaultAlert
        val used = alerts.mapNotNull { (it.sound as? Sound.File)?.id }.toSet()
        folder.listFiles().orEmpty()
            .filter { it.name !in used && now - it.lastModified() > KEPT_FOR }
            .forEach { it.delete() }
    }

    private companion object {
        const val TAG = "M3Clock"
        val KEPT_FOR = TimeUnit.DAYS.toMillis(1)
    }
}
