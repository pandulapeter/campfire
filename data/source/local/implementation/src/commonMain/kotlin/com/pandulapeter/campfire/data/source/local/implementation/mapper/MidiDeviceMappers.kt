/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.data.source.local.implementation.model.MidiDeviceDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.MidiDeviceOutputDocument

internal fun MidiDeviceDocument.toModel() = MidiDevice(
    name = name,
    channel = channel.coerceIn(MidiDevice.CHANNELS),
    kindId = kind,
    firstProgram = firstProgram.coerceIn(MidiDevice.FIRST_NUMBERS),
    firstBank = firstBank.coerceIn(MidiDevice.FIRST_NUMBERS),
)

internal fun MidiDevice.toDocument() = MidiDeviceDocument(
    name = name,
    channel = channel,
    kind = kindId,
    firstProgram = firstProgram,
    firstBank = firstBank,
)

internal fun MidiDeviceOutputDocument.toModel() = MidiDeviceOutput(name = name, uniqueId = uniqueId)

internal fun MidiDeviceOutput.toDocument() = MidiDeviceOutputDocument(name = name, uniqueId = uniqueId)
