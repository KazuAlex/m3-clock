// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import io.gitlab.kazualex.m3clock.model.Sound
import org.robolectric.Robolectric

/** A phone with a few alarm sounds. */
class FakePhoneSounds : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cursor = MatrixCursor(projection)
        // Like Android, which has many other sounds.
        if (selection == "is_alarm != 0") NAMES.forEachIndexed { index, name -> cursor.addRow(listOf(index, name)) }
        return cursor
    }

    override fun getType(uri: Uri) = null

    override fun insert(uri: Uri, values: ContentValues?) = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        private val NAMES = listOf("Argon", "Carbon", "Neon")

        fun install() {
            Robolectric.setupContentProvider(FakePhoneSounds::class.java, MediaStore.AUTHORITY)
        }

        fun sound(name: String) = Sound.Phone("content://media/internal/audio/media/${NAMES.indexOf(name)}", name)
    }
}
