/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import kotlinx.serialization.Serializable

/** The channel is counted from 0, and the kind is stored by its id, so that one a later version added is kept. */
@Serializable
internal data class MidiDeviceDocument(
    val name: String,
    val channel: Int,
    val kind: String,
    val firstProgram: Int = 0,
    val firstBank: Int = 0,
)

/** Where a device is on this installation. */
@Serializable
internal data class MidiDeviceOutputDocument(
    val name: String,
    val uniqueId: String? = null,
)
