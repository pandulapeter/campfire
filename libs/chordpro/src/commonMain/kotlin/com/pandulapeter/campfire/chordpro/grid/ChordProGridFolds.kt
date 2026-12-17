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

/**
 * Folding a grid for a part: where a lyric section's chords match a grid only once its written-out run is a repeat
 * ([MatchingGrid.folds]), the grid is rewritten so before the part is sung over it, by every writer taking that match.
 */
public object ChordProGridFolds {

    /**
     * [text] with the grid [environment] folded into a repeat of its run where the lyric section [section]
     * ([LyricSection.section]) matches it only so, every other part sung over it playing the bars it played (its `times`
     * written where its chords no longer say them). Unchanged where the section matches the grid as written or not at
     * all, and where another part would need more passes than a directive can say.
     */
    public fun withFoldFor(text: String, section: Int, environment: Int): String {
        val before = ChordProSungSections.sectionsOf(text).filterNot { it.isRecall }
        val folds = before.firstOrNull { it.section == section }?.matchingGrids?.firstOrNull { it.environment == environment }?.folds ?: return text
        if (folds < 2) return text
        val others = before.filter { it.section != section && it.grid == environment }
        if (others.any { it.times * folds > ChordProGridPlayback.MAX_COUNT }) return text
        val folded = GridFolds.withFolded(text, environment)
        val after = ChordProSungSections.sectionsOf(folded, SectionMatches.NONE).filterNot { it.isRecall }.associateBy { it.section }
        return others.fold(folded) { written, other ->
            val times = other.times * folds
            val sungOver = after[other.section]?.sungOver
            if (sungOver == null || after[other.section]?.times == times) written else ChordProSungSections.withSungOver(written, other.section, sungOver.name, sungOver.styleName, times)
        }
    }
}
