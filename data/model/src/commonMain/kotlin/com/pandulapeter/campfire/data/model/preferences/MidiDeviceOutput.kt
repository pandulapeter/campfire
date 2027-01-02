/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The output of this installation a [MidiDevice] is reached through, as the system named it when it was picked.
 *
 * @param uniqueId What the system knows it by for good, where it has anything of the kind.
 */
data class MidiDeviceOutput(
    val name: String,
    val uniqueId: String? = null,
)
