/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

/**
 * [base] with [suffix] behind it, the number of a second file of its name say, [base] cut where the two would pass the 255
 * bytes a name may be on Android, iOS, and Linux: a file named by hand is as long as its system lets it be.
 */
fun nameWithSuffix(base: String, suffix: String) = base.takeBytes(MAX_FILE_NAME_BYTES - suffix.encodeToByteArray().size) + suffix

/**
 * The first [limit] UTF-8 bytes of this string, never cutting a surrogate pair in two: what a file system bounds a name by,
 * where its characters may take four each.
 */
fun String.takeBytes(limit: Int): String {
    var bytes = 0
    var end = 0
    while (end < length) {
        val isPair = this[end].isHighSurrogate() && getOrNull(end + 1)?.isLowSurrogate() == true
        val added = when {
            isPair -> 4
            this[end].code < 0x80 -> 1
            this[end].code < 0x800 -> 2
            else -> 3
        }
        if (bytes + added > limit) break
        bytes += added
        end += if (isPair) 2 else 1
    }
    return substring(0, end)
}

private const val MAX_FILE_NAME_BYTES = 255
