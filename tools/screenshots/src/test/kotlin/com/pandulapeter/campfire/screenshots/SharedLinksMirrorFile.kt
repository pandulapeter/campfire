/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import kotlinx.serialization.json.JsonPrimitive

/** The shared links' mirror, a `preferenceFiles` entry of `runAppTest`: a working link for each file name of [shares], a setlist's told by its extension. */
internal fun sharedLinksMirror(vararg shares: String) = "shared-links.json" to shares.withIndex().joinToString(
    prefix = """{"revision":"r1","registry":{"version":1,"links":[""",
    postfix = "]}}",
) { (index, fileName) ->
    val kind = if (fileName.endsWith(".setlist.json")) "setlist" else "song"
    """{"shareId":"${('a' + index).toString().repeat(16)}","kind":"$kind","fileName":${JsonPrimitive(fileName)},"title":"T","fileId":"f$index","rlkey":"k$index","state":"ok"}"""
}
