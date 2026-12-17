/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * The library file a song or setlist [arrivedAs], where that is a numbered sibling of [desired], the name its header
 * or title gives (`x_2.cho` for `x.cho`), and [members] - the library files of that name's family - list it under
 * some spelling.
 */
internal fun listedNumberedSibling(arrivedAs: String, desired: String, members: List<String>, extensions: List<String>): String? {
    val arrivedAsKeys = arrivedAs.familyKeys(extensions)
    if (arrivedAsKeys.size < 2 || arrivedAsKeys[1] != desired.familyKeys(extensions).firstOrNull()) return null
    return members.firstOrNull { it == arrivedAs } ?: members.firstOrNull { it.isSpellingOf(arrivedAs) }
}

/** Whether this listed name is [name] as a file system that ignores case and Unicode form would read it. */
internal fun String.isSpellingOf(name: String) = LibraryFiles.isSameLibraryName(this, name)

/** The desired name and the unnumbered name a numbered sibling belongs to, without an extension. */
internal fun String.familyKeys(extensions: List<String>): List<String> {
    val extension = extensions.firstOrNull { endsWith(it, ignoreCase = true) } ?: return emptyList()
    val name = LibraryFiles.identityKey(dropLast(extension.length))
    return listOfNotNull(name, LibraryFiles.withoutCollisionSuffix(name))
}

/** One pass over the library's names, so that looking a family up costs nothing per incoming file. */
internal fun Collection<String>.groupedByFamily(extensions: List<String>): Map<String, List<String>> {
    val families = mutableMapOf<String, MutableList<String>>()
    forEach { fileName -> fileName.familyKeys(extensions).forEach { families.getOrPut(it) { mutableListOf() } += fileName } }
    return families
}

/** Keeps archive siblings in their library order while preserving the archive order of every other entry. */
internal fun <T> List<T>.inArrivingOrder(
    extensions: List<String>,
    fileName: (T) -> String,
    sourceFileName: (T) -> String?,
) = sortedBy { item ->
    val desired = fileName(item).familyKeys(extensions).firstOrNull()
    val arrivedAs = sourceFileName(item)?.familyKeys(extensions).orEmpty()
    if (desired == null || arrivedAs.size < 2 || arrivedAs[1] != desired) {
        1
    } else {
        arrivedAs[0].removePrefix(desired).filter { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE
    }
}
