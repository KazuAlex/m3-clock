// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** For the tests on a tablet: room for both ways of holding it. */
const val TABLET = "w1280dp-h1280dp-mdpi"

val WIDE = DpSize(1280.dp, 800.dp)
val TALL = DpSize(800.dp, 1280.dp)

val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

infix fun SemanticsNodeInteraction.isLeftOf(other: SemanticsNodeInteraction) =
    getUnclippedBoundsInRoot().right <= other.getUnclippedBoundsInRoot().left

infix fun SemanticsNodeInteraction.isAbove(other: SemanticsNodeInteraction) =
    getUnclippedBoundsInRoot().bottom <= other.getUnclippedBoundsInRoot().top
