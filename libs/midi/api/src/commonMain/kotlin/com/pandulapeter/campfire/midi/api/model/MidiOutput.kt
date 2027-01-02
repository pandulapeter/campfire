/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.model

/**
 * An output as the system lists it.
 *
 * @param name What the system calls it, which is no identity: two devices of a model may share one, and Windows may put
 *   "2- " before it, or before its part in brackets, and Android a code into it.
 * @param handle Where the system has it now, valid only until the outputs change, and never stored.
 * @param uniqueId What the system knows it by for good, as text whatever form the system gives it in, since it is stored.
 *   Null where it has nothing of the kind: on Windows, Linux, Android, and the web, and on macOS and iOS for an output of another program.
 */
public data class MidiOutput(
    val name: String,
    val handle: Int,
    val uniqueId: String? = null,
)
