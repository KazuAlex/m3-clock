// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.LocalDateTime
import java.time.ZoneId

val PARIS: ZoneId = ZoneId.of("Europe/Paris")

/** Epoch milliseconds of a Paris date and time. 2026-12-21 is a Monday. */
fun at(dateTime: String): Long = LocalDateTime.parse(dateTime).atZone(PARIS).toInstant().toEpochMilli()
