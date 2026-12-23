// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.ActiveAlarm
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.MathLevel

private enum class Step { Ring, Math, Scan }

private val ActiveAlarm.challengeStep
    get() = when (alarm.challenge.type) {
        ChallengeType.None -> Step.Ring
        ChallengeType.Math -> Step.Math
        ChallengeType.Qr -> Step.Scan
    }

/** From the ringing alarm to its challenge. A snoozed alarm goes straight to the challenge. */
@Composable
fun AlarmFlow(
    active: ActiveAlarm,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableStateOf(if (active.isRinging) Step.Ring else active.challengeStep) }
    var isWrongCode by rememberSaveable { mutableStateOf(false) }
    val challenge = active.alarm.challenge

    fun leaveChallenge() = if (active.isRinging) step = Step.Ring else onClose()

    // While it rings, there is no way out other than the buttons.
    BackHandler { if (step != Step.Ring) leaveChallenge() }

    when (step) {
        Step.Ring -> RingScreen(
            active = active,
            onSnooze = onSnooze,
            onStop = { if (challenge.type == ChallengeType.None) onDismiss() else step = active.challengeStep },
            modifier = modifier
        )

        Step.Math -> {
            // Someone who cannot scan gets the same sums whatever the alarm.
            val isMath = challenge.type == ChallengeType.Math
            MathScreen(
                level = if (isMath) challenge.level else MathLevel.Medium,
                count = challenge.sums,
                onSolve = onDismiss,
                modifier = modifier
            )
        }

        Step.Scan -> ScanScreen(
            title = stringResource(R.string.scan_your_code),
            text = stringResource(if (isWrongCode) R.string.scan_wrong_code else R.string.scan_your_code_text),
            onCode = { if (it == challenge.qrCode) onDismiss() else isWrongCode = true },
            onClose = ::leaveChallenge,
            onCannotScan = { step = Step.Math },
            modifier = modifier
        )
    }
}
