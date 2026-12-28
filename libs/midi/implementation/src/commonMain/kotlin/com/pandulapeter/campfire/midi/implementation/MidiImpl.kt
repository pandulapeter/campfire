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

import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.midi.api.MidiPorts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.annotation.Single

/** [MidiSender] as Koin knows it: a singleton whose scope is the app's. */
@Single
internal class MidiImpl(ports: MidiPorts) : Midi by MidiSender(
    ports = ports,
    scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    dispatcher = Dispatchers.Default,
    driver = createDriverDispatcher(),
)
