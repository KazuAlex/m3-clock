// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock

import android.app.Application
import android.content.Context
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraXConfig
import io.gitlab.kazualex.m3clock.data.ClockRepository
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.data.createAppStateStore
import io.gitlab.kazualex.m3clock.model.CityCatalog
import io.gitlab.kazualex.m3clock.system.AndroidClockSystem
import io.gitlab.kazualex.m3clock.system.PhoneSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class M3ClockApplication :
    Application(),
    CameraXConfig.Provider {
    /** For work that must finish even if the screen that started it closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository by lazy {
        ClockRepository(createAppStateStore(this, scope), AndroidClockSystem(this), scope)
    }

    val cityCatalog by lazy { resources.openRawResource(R.raw.cities).bufferedReader().useLines(::CityCatalog) }

    val phoneSounds by lazy { PhoneSounds(this) }

    /** Starts the QR code scanner faster, by looking for the back camera only. */
    override fun getCameraXConfig(): CameraXConfig = CameraXConfig.Builder
        .fromConfig(Camera2Config.defaultConfig())
        .setAvailableCamerasLimiter(CameraSelector.DEFAULT_BACK_CAMERA)
        .build()
}

val Context.clockApplication get() = applicationContext as M3ClockApplication

/** Changes the saved state without waiting. */
fun M3ClockApplication.update(change: StateChange) {
    scope.launch { repository.update(change) }
}
