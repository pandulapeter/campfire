/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.model

/** What asking for the outputs came to. */
public sealed interface MidiListing {

    public data class Found(val outputs: List<MidiOutput>) : MidiListing

    /** The user has not let the app use MIDI, or not yet: a browser asks them, and only once the app requests access. */
    public data object NotAllowed : MidiListing

    /** The system's MIDI could not be asked at all, [code] being its own error: not the same as having no outputs. */
    public data class Unavailable(val code: Int) : MidiListing
}
