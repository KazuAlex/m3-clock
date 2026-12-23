package io.gitlab.kazualex.m3clock

import android.app.Application
import android.content.Context
import io.gitlab.kazualex.m3clock.data.ClockRepository
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.data.createAppStateStore
import io.gitlab.kazualex.m3clock.system.AndroidClockSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class M3ClockApplication : Application() {
    /** For work that must finish even if the screen that started it closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository by lazy {
        ClockRepository(createAppStateStore(this, scope), AndroidClockSystem(this), scope)
    }
}

val Context.clockApplication get() = applicationContext as M3ClockApplication

/** Changes the saved state without waiting. */
fun M3ClockApplication.update(change: StateChange) {
    scope.launch { repository.update(change) }
}
