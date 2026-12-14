/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong

/** The ABC tunes of a song, numbered as [ChordProPlays.playsOf] finds them. */
public object ChordProTunes {

    /**
     * The text of every `{start_of_abc}` environment of [song], in order, by [PlayableTune.environment]: each section of
     * the song's own blocks holding its lines (an environment is always a section of its own), a recalled chorus none.
     */
    public fun tunesOf(song: ChordProSong): List<String> = song.blocks.mapNotNull { block -> (block as? ChordProBlock.Section)?.abcText() }
}

/** The tune a section holds, its lines joined, or null where it is no `{start_of_abc}` environment. */
internal fun ChordProBlock.Section.abcText(): String? {
    val tune = lines.filter { it is ChordProLine.Verbatim || it is ChordProLine.Blank }
    if (tune.none { it is ChordProLine.Verbatim && it.environment == ABC_ENVIRONMENT }) return null
    return tune.joinToString("\n") { (it as? ChordProLine.Verbatim)?.text.orEmpty() }
}

private const val ABC_ENVIRONMENT = "abc"
