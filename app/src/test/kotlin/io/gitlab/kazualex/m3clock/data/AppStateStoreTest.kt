package io.gitlab.kazualex.m3clock.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Look
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppStateStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun state_isReadableBeforeThePhoneIsFirstUnlocked() = runTest {
        createAppStateStore(context, backgroundScope).updateData { it.copy(look = Look.Dark) }

        val folder = context.createDeviceProtectedStorageContext().dataDir
        assertTrue(folder.walk().any { it.name == "state.json" && it.length() > 0 })
        assertTrue(context.dataDir != folder)
        assertTrue(context.dataDir.walk().none { it.name == "state.json" })
    }
}
