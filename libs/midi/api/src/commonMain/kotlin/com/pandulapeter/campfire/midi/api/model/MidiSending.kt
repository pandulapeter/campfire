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

/** What sending a sound came to. */
public sealed interface MidiSending {

    /** Every message was handed over. MIDI has no answer, so never that the device received them. */
    public data object Sent : MidiSending

    /** A newer sound of the same sender took its place before any of it was sent. */
    public data object Superseded : MidiSending

    /** Not sent, or not all of it. */
    public data class Failed(val failure: MidiFailure) : MidiSending

    /** Several outputs could be the one meant, and none was picked: the player has to pick again. */
    public data object Ambiguous : MidiSending

    /** The system or the driver has not answered for two seconds. One message may still arrive, and nothing after it. */
    public data object NotAnswering : MidiSending
}
