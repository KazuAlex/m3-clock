// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@RunWith(AndroidJUnit4::class)
@Config(shadows = [ShadowRetriever::class])
class SoundFilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = SoundFiles(context)

    private fun phoneFile(content: String): Uri {
        val uri = "content://music/My%20song.mp3".toUri()
        shadowOf(context.contentResolver).registerInputStream(uri, content.byteInputStream())
        return uri
    }

    @Test
    fun file_isCopiedWhereItCanBeReadBeforeTheFirstUnlock() {
        val sound = files.import(phoneFile("audio"))!!
        assertEquals("My song", sound.name)
        val copy = files.copyOf(sound)
        assertEquals("audio", copy.readText())
        assertTrue(copy.startsWith(context.createDeviceProtectedStorageContext().dataDir))
    }

    @Test
    fun fileWithoutSound_isRefused() {
        assertNull(files.import(phoneFile("a picture")))
        assertEquals(0, files.copyOf(Sound.File("any", "")).parentFile!!.listFiles()!!.size)
    }

    @Test
    fun phoneSounds_areCopied() {
        FakePhoneSounds.install()
        val neon = FakePhoneSounds.sound("Neon")
        val argon = FakePhoneSounds.sound("Argon")
        listOf(neon, argon).forEach {
            shadowOf(context.contentResolver).registerInputStream(it.uri.toUri(), it.name.byteInputStream())
        }
        assertEquals(listOf(neon.uri.toUri()), files.sourcesOf(neon))

        files.update(AppState(listOf(Alarm(1, alert = Alert(neon)))), System.currentTimeMillis())
        assertEquals("Neon", files.copyOf(neon).readText())
        assertEquals(listOf(files.copyOf(neon).toUri(), neon.uri.toUri()), files.sourcesOf(neon))
        assertEquals("the first one, for lack of a choice", "Argon", files.copyOf(Sound.Default).readText())
    }

    @Test
    fun unusedFiles_areDeletedAfterADay() {
        val used = files.import(phoneFile("audio"))!!
        val unused = files.import(phoneFile("audio"))!!
        val state = AppState(listOf(Alarm(1, alert = Alert(used))))
        val now = System.currentTimeMillis()
        files.update(state, now)
        assertTrue("it may be about to be saved", files.copyOf(unused).exists())
        files.update(state, now + 2 * 24 * 3_600_000)
        assertFalse(files.copyOf(unused).exists())
        assertTrue(files.copyOf(used).exists())
    }
}

/** Finds sound only in files that say so. */
@Implements(MediaMetadataRetriever::class)
class ShadowRetriever {
    private var path = ""

    @Implementation
    fun setDataSource(path: String) {
        this.path = path
    }

    @Implementation
    fun extractMetadata(@Suppress("unused") key: Int) = "yes".takeIf { File(path).readText() == "audio" }

    @Implementation
    fun release() = Unit
}
