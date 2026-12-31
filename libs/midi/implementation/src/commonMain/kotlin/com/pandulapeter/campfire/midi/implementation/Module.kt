/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.MidiPorts
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

@Module
@ComponentScan
object MidiModule {

    /** The outputs of a system that has none, for an app that is to reach no device. */
    val unsupportedPorts: MidiPorts get() = UnsupportedMidiPorts

    /** A definition of its own, which is where a test or a screen tour puts simulated outputs, or none. */
    @Single
    fun midiPorts(): MidiPorts = createMidiPorts()
}
