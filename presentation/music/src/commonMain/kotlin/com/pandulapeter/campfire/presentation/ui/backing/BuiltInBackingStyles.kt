/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * The backing styles Campfire ships, each a ChordPro file of one `{x_campfire_style}` and its tracks in
 * `composeResources/files/backing`, read by the same reader as a song's own style, so a built-in is nothing a user
 * could not write. A file is named by its id, which `{x_campfire_backing}` stores in the user's songs: never renamed or
 * reused for another style. The `name` inside it is only what the picker shows, and may change.
 */
object BuiltInBackingStyles {

    /** Every built-in style's id, in the order the picker offers them. */
    val ids = listOf(
        "boom-chuck",
        "bluegrass",
        "waltz",
        "strum",
        "folk",
        "island",
        "pop",
        "rock",
        "soul",
        "funk",
        "dance",
        "reggae",
        "shuffle",
        "swing",
        "bossa-nova",
        "ballad",
        "keys-ballad",
        "waltz-ballad",
        "ballad-six-eight",
        "soul-six-eight",
        "worship-pad",
    )

    /** The resource path of the style [id] names, which [read] reads. */
    fun pathOf(id: String) = "$DIRECTORY/$id$EXTENSION"

    /**
     * The style [id] names, or null where it names no built-in. It throws the way reading any resource does, which the
     * caller treats as the style missing.
     */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun read(id: String): BackingStyle? = if (id in ids) {
        ChordProBacking.stylesIn(Res.readBytes(pathOf(id)).decodeToString()).singleOrNull()
    } else {
        null
    }

    private const val DIRECTORY = "files/backing"
    private const val EXTENSION = ".cho"
}
