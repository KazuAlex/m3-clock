// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.ContentUris
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.provider.MediaStore.Audio.Media
import io.gitlab.kazualex.m3clock.model.Sound

/** The alarm sounds that come with the phone. They differ from one brand to another. */
class PhoneSounds(private val context: Context) {
    val all: List<Sound.Phone> by lazy {
        val columns = arrayOf(Media._ID, Media.TITLE)
        val order = "${Media.TITLE} COLLATE NOCASE"
        context.contentResolver.query(COLLECTION, columns, "${Media.IS_ALARM} != 0", null, order)?.use {
            buildList {
                while (it.moveToNext()) {
                    add(Sound.Phone(ContentUris.withAppendedId(COLLECTION, it.getLong(0)).toString(), it.getString(1)))
                }
            }
        }.orEmpty()
    }

    /** The one chosen in the phone's settings, or else the first one. */
    val default: Sound.Phone? get() {
        val chosen = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)?.withoutQuery()
        return all.find { it.uri == chosen } ?: all.firstOrNull()
    }

    /** Android adds the title of the sound to its address. */
    private fun Uri.withoutQuery() = buildUpon().clearQuery().build().toString()

    private companion object {
        val COLLECTION: Uri = Media.INTERNAL_CONTENT_URI
    }
}
