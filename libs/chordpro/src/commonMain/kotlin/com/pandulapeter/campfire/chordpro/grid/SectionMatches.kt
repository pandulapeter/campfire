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

/** Which grids and tabs a reading of lyric sections ([ChordProSungSections.sectionsOf]) tries against each section. */
public enum class SectionMatches {

    /** None: [LyricSection.matchingGrids], [LyricSection.similarGrids], and [LyricSection.matchingTabs] are left empty. */
    NONE,

    /**
     * What [ChordProSungSuggestions] needs: [LyricSection.matchingGrids] of each section that is no recall and is sung over
     * no grid, the other lists left empty.
     */
    SUGGESTIONS,

    /** Every list of every section, for the sheets and menus offering what a section could be sung over. */
    ALL,
}
