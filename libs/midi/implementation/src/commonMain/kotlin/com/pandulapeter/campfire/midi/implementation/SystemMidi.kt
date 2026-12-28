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
import kotlinx.coroutines.CoroutineDispatcher

/** The outputs of the system the app runs on. Nothing native is loaded before they are asked for. */
internal expect fun createMidiPorts(): MidiPorts

/** Where calls to [createMidiPorts]' outputs may block for good: a daemon thread to spare for each. */
internal expect fun createDriverDispatcher(): CoroutineDispatcher
