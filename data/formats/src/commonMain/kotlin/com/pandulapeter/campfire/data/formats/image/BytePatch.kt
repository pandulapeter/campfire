/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.image

/** A file being changed in place: read from its [source], copied on the first byte that changes, never longer or shorter. */
internal class BytePatch(private val bytes: ByteArray) {

    val source = HeaderBytes(bytes, limit = bytes.size)

    var result = bytes
        private set

    fun fill(from: Int, until: Int, value: Byte) {
        if (result === bytes) result = bytes.copyOf()
        result.fill(value, from, until)
    }
}
