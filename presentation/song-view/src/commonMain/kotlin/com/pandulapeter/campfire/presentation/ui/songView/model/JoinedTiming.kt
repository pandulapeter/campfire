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

import com.pandulapeter.campfire.chordpro.model.ChordProBlock

/**
 * A change of tempo or time signature the song is laid out without (the metronome switched off, which joins it over and
 * draws no line for it): how the song is played from the section of index [section] on. Nothing on the page shows it;
 * it is what a song scrolling by itself still keeps pace with.
 */
class JoinedTiming(val section: Int, val timing: RenderSection.Timing)

/**
 * The changes of tempo and time signature among [blocks] that were joined over, each in force from the first of the
 * sections made of the blocks after it ([sectionBlocks], the range of blocks each section was made from, in order). A
 * change inside a section it would have cut is in force from the next one: the halves are one run of lines, which names
 * no line to change at. One no section follows changes nothing.
 */
internal fun joinedTimingsOf(blocks: List<ChordProBlock>, sectionBlocks: List<IntRange>): List<JoinedTiming> =
    blocks.mapIndexedNotNull { index, block ->
        val section = sectionBlocks.indexOfFirst { it.first > index }
        (block as? ChordProBlock.Timing)?.takeIf { section >= 0 }?.let { JoinedTiming(section = section, timing = it.toRenderSection()) }
    }
