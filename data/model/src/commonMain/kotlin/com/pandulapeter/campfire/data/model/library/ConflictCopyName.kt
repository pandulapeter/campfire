/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.data.model.library

/**
 * The name of the [number]th copy of [name] that sync keeps beside a file changed on both sides, numbered before its
 * extension: `song (2).cho`. The number is written as it would be for any document rather than with the underscore the
 * app's own names are built of, since the name is whatever another device called the file. The engine names the copy
 * it writes so, and a service that resolves two files under one name in its own listing (Google Drive) numbers the
 * second the same way, so that either reads to every device as the conflict copy it is.
 */
fun conflictCopyName(name: String, number: Int): String {
    val extension = numberedNameExtension(name)
    return nameWithSuffix(base = name.removeSuffix(extension), suffix = " ($number)$extension")
}

/** What a number is put in front of: the two-part extension of a setlist or of notes whole, else everything from the last dot. */
fun numberedNameExtension(name: String) =
    TWO_PART_EXTENSIONS.firstOrNull { name.endsWith(it, ignoreCase = true) }?.let { name.takeLast(it.length) }
        ?: if (name.contains('.')) name.substring(name.lastIndexOf('.')) else ""

/**
 * [name] without the numbers [conflictCopyName] put into it, however many: a copy changed on both sides is numbered again.
 * What was cut to make room for one stays cut.
 */
fun withoutConflictCopyNumbers(name: String): String {
    val extension = numberedNameExtension(name)
    return name.removeSuffix(extension).replace(CONFLICT_COPY_NUMBERS, "") + extension
}

private val TWO_PART_EXTENSIONS = listOf(LibraryFiles.SETLIST_EXTENSION, LibraryFiles.NOTES_EXTENSION)

private val CONFLICT_COPY_NUMBERS = Regex("""( \(\d+\))+$""")
