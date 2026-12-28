/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing.device

import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

/** Hands the device each of [messages], written as a manual or a MIDI monitor writes them. */
internal fun SimulatedDevice.receive(vararg messages: String, clock: TimeSource.WithComparableMarks = STOPPED_CLOCK) =
    messages.forEach { message -> receive(message.split(" ").map { it.toInt(16) }, clock.markNow()) }

/** Marks of two clocks cannot be compared, so every message that does not name one shares this. */
private val STOPPED_CLOCK = TestTimeSource()
