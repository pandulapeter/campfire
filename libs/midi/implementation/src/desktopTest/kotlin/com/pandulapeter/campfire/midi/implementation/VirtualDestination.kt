/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import java.io.File

/** A virtual output of macOS or Linux that this process stands behind, there until the process ends. */
internal object VirtualDestination {

    init {
        System.load(File(System.getProperty("campfire.midiReceiver"), System.mapLibraryName("campfiremidireceiver")).absolutePath)
    }

    /** The system's error, 0 being none. */
    @JvmStatic
    external fun create(name: String): Int

    /** The next byte sent to it, waited for. */
    @JvmStatic
    external fun read(): Int
}
