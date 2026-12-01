/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.presentation.ui.chords.model.ChordKeys
import com.pandulapeter.campfire.presentation.ui.rendering.homeKeyOf
import com.pandulapeter.campfire.presentation.ui.rendering.writtenKeyOf

/**
 * The keys the Chords section's cells of [song], in the standard notation as the page plays it, are in, on the screen
 * and in the PDF alike: at home, the home its [analysis] finds ([homeKeyOf]), else the key its `{key}` and its capo say
 * the chords are in (`SongKeys.ofChords`, the one reading of a capo chart's key). The written key is weighed against the
 * shapes only where the walk found no home, and never in a songbook ([isSongbook], which is never walked), too long to
 * weigh: that one is counted against its key as written, with no key changes. Elsewhere a chord first played after a
 * key change, directed or written out, is in the key it moved to ([ChordKeys.moved]), counted from the home's stretch.
 */
internal fun chordKeysOf(song: ChordProSong, analysis: SongScaleAnalysis?, isSongbook: Boolean): ChordKeys? {
    if (isSongbook) return writtenKeyOf(song)?.let { ChordKeys(it, emptyMap()) }
    val homeGroup = analysis?.groups?.firstOrNull { it.isHome }
    val home = analysis?.let { homeKeyOf(it.groups) } ?: SongKeys.ofChords(song) ?: return null
    // The analysis's groups hold its numbered copies of the blocks, so the home's stretch is found among those.
    val walked = if (homeGroup != null) song.copy(blocks = analysis.numbered) else song
    return ChordKeys(home, SongKeys.keysOfChords(walked, homeGroup?.blocks?.firstOrNull(), home))
}
