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
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

internal actual fun createMidiPorts(): MidiPorts = if (NativeMidi.isPresent) DesktopMidiPorts() else UnsupportedMidiPorts

internal actual fun createDriverDispatcher(): CoroutineDispatcher =
    Executors.newCachedThreadPool { runnable -> Thread(runnable, "MIDI driver").apply { isDaemon = true } }.asCoroutineDispatcher()
