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

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput

/**
 * The MIDI outputs of the system, as its drivers offer them: the lowest seam, below everything that decides what is sent
 * and when, so that all of that runs in tests over simulated devices.
 *
 * **No call here or on a [MidiPort] can be relied on to return**, nor to end when it is cancelled: each one is a driver's,
 * and a driver that hangs cannot be interrupted. A caller waits for one from outside, with a job it can give up on, never
 * with a timeout around the call itself, which would wait for the call to end. Calls come from several threads at once, and
 * a port is closed on another thread than the one it was opened on. What goes wrong is answered, not thrown: a call that
 * throws all the same counts as refused, and a port whose [MidiPort.send] did is closed like any other.
 */
public interface MidiPorts {

    /** Whether there can be any outputs on this platform. Answered at once, with nothing asked of the system. */
    public val isSupported: Boolean

    /**
     * Asks the user to let the app use MIDI where the system wants them asked, which is in a browser alone, and says whether
     * it may. Any other system that [isSupported] answers yes at once. It waits for as long as the user takes, so only what they pressed
     * calls it: [outputs] and [open] never ask, and answer [MidiListing.NotAllowed] and [MidiFailure.NotAllowed] instead.
     */
    public suspend fun requestAccess(): Boolean

    /** The outputs there are now. Asked again before each send, since nothing here says when they change. */
    public suspend fun outputs(): MidiListing

    /**
     * Opens [output], listed by [outputs] just before, though others may have asked for the list again since. Its
     * [MidiOutput.handle] may have become another device's meanwhile, so it is opened only where the output found there
     * still has its name, and is [MidiFailure.Missing] otherwise.
     */
    public suspend fun open(output: MidiOutput): MidiOpening
}
