/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason

/**
 * A backing the engine stopped on its own ([reason]: a call, another app's audio, the output gone, a start refused), at
 * the loop's bar heard last ([bar], null in the count-in): `BackingPlayer.interruption`.
 */
data class BackingInterruption(val reason: MetronomeStopReason, val bar: Int?)
