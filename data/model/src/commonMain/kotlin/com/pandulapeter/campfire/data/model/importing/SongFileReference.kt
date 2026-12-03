/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * What a loose file, by name alone, is compared by to be the one the song names as
 * [source]: its bare name, as the library tells names apart. Null for an address, which is no file.
 */
fun songFileReferenceKey(source: String): String? = source.takeIf { "://" !in it }
    ?.replace('\\', '/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    ?.let(LibraryFiles::identityKey)

/**
 * Where a file lies, as [songFileReferenceKey] compares names: [path] (a song's `src`, or a file's own name) resolved
 * against [folder], `\` read as `/` and `.` and `..` resolved (`../B/c.png` from `/x/A` is `/x/B/c.png`). Null for an
 * address, an absolute path, or one climbing above [folder]'s root. Only files already in the batch are compared by it,
 * so a path out of a song's folder reads nothing new.
 */
fun songFilePathKey(folder: String, path: String): String? {
    if ("://" in path) return null
    val value = path.replace('\\', '/')
    if (value.startsWith('/') || value.getOrNull(1) == ':') return null
    if (value.substringAfterLast('/') in setOf("", ".", "..")) return null
    val segments = ArrayDeque(folder.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." })
    value.split('/').forEach { segment ->
        when (segment) {
            "", "." -> Unit
            ".." -> segments.removeLastOrNull() ?: return null
            else -> segments.addLast(segment)
        }
    }
    return LibraryFiles.identityKey(segments.joinToString("/"))
}
