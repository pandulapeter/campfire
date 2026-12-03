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
 * What a file that arrived beside a song, with no folder of its own, is compared by to be the one the song names as
 * [source]: its bare name, as the library tells names apart. Null for an address, which is no file.
 */
fun songFileReferenceKey(source: String): String? = source.takeIf { "://" !in it }
    ?.replace('\\', '/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    ?.let(LibraryFiles::identityKey)
