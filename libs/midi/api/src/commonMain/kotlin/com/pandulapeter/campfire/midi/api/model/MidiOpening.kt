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

import com.pandulapeter.campfire.midi.api.MidiPort

/** What opening an output came to. */
public sealed interface MidiOpening {

    public data class Opened(val port: MidiPort) : MidiOpening

    public data class Failed(val failure: MidiFailure) : MidiOpening
}
