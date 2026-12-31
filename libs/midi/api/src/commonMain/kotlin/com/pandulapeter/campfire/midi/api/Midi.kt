/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api

import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget

/**
 * Sends sounds to MIDI devices, over [MidiPorts] whose calls may never return: every call here but [requestAccess]
 * does, and a device that hangs holds up no other.
 *
 * It sends only what it is asked to, when it is asked to. Nothing that failed is sent later by itself.
 */
public interface Midi {

    /** Whether this platform can send at all, known without asking the system: where it cannot, nothing of MIDI is shown. */
    public val isSupported: Boolean

    /**
     * Whether the app may use MIDI, asking the user where a browser wants them asked, for as long as they take to answer. Only
     * for a button of theirs: [outputs] and [send] never ask.
     */
    public suspend fun requestAccess(): Boolean

    /** The outputs there are now, or null where the system has not answered for two seconds. */
    public suspend fun outputs(): MidiListing?

    /**
     * Sends [steps] to [target] as a whole, never cut off by a later sound, and says what came of it.
     *
     * An output takes one sound at a time. Of those waiting for it with the same [sender] only the newest is sent, the
     * others being [MidiSending.Superseded]. A caller that is cancelled takes nothing back.
     *
     * @param sender Whose sound it is: two devices set up on one output (a channel each) have a sender each, or the sound
     *   of one would take the place of the other's.
     */
    public suspend fun send(sender: String, target: MidiTarget, steps: List<MidiStep>): MidiSending
}
