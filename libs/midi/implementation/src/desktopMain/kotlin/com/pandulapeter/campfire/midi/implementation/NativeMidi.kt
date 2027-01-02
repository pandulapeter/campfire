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

/**
 * The desktop's MIDI helper: a small JNI library of the app's own (`campfiremidi`, built from `native/` beside this source
 * set by `compileMidiHelper`) over the system's MIDI, CoreMIDI on macOS, WinMM on Windows, and ALSA on Linux. The packages carry it as an
 * app resource, the folder the launcher names in `compose.application.resources.dir`.
 *
 * Every function may block, for good where a driver hangs. An error is the system's own number, 0 being none.
 */
internal object NativeMidi {

    private val library = System.getProperty("compose.application.resources.dir")
        ?.let { File(it, System.mapLibraryName("campfiremidi")) }
        ?.takeIf(File::isFile)

    /** Whether this build has the helper: known without loading it. */
    val isPresent = library != null

    /** Loads the helper on the first call. Throws a [LinkageError] where that fails, then and every time after. */
    val loaded: NativeMidi by lazy {
        System.load(checkNotNull(library).absolutePath)
        this
    }

    /**
     * Fills the arrays with the outputs there are, as many as fit, and returns how many. A unique ID left at 0 is none, and
     * [error] gets why the system could not be asked.
     */
    @JvmStatic
    external fun list(handles: IntArray, uniqueIds: IntArray, names: Array<String?>, error: IntArray): Int

    /** A port to the output at [handle] if it is still called [name], or 0 with the reason in [error]. */
    @JvmStatic
    external fun open(handle: Int, name: String, error: IntArray): Long

    /** The error, if any. */
    @JvmStatic
    external fun send(port: Long, message: ByteArray): Int

    @JvmStatic
    external fun close(port: Long)
}
