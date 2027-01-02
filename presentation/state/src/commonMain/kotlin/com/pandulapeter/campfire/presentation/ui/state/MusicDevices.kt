/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.tuner.api.Tuner
import org.koin.core.annotation.Factory

/** What the app plays, hears, and tells other instruments with: the click engine, the microphone's, and the MIDI outputs. */
@Factory
class MusicDevices(
    val metronome: Metronome,
    val tuner: Tuner,
    val midi: Midi,
)
