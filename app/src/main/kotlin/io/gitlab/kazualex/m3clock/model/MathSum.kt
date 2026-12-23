// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class MathSum(val text: String, val result: Int) {
    companion object {
        fun random(level: MathLevel, random: Random = Random): MathSum = when (level) {
            MathLevel.Easy -> addition(random.nextInt(2, 10), random.nextInt(2, 10))

            MathLevel.Medium -> addition(random.nextInt(12, 50), random.nextInt(12, 50))

            MathLevel.Hard -> {
                val a = random.nextInt(12, 20)
                val b = random.nextInt(3, 10)
                val c = random.nextInt(11, 50)
                MathSum("$a × $b + $c", a * b + c)
            }
        }

        private fun addition(a: Int, b: Int) = MathSum("$a + $b", a + b)
    }
}
