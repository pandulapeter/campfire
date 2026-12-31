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
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput

/** A platform the app cannot send on yet. */
internal object UnsupportedMidiPorts : MidiPorts {

    override val isSupported = false

    override suspend fun requestAccess() = true

    override suspend fun outputs(): MidiListing = MidiListing.Found(emptyList())

    override suspend fun open(output: MidiOutput): MidiOpening = MidiOpening.Failed(MidiFailure.Missing)
}
