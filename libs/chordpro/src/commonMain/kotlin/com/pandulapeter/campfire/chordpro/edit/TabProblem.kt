/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback

/**
 * One reason a tab is silent, wholly or in part: its [kind], as [ChordProProblems] marks it in the text, and where: the
 * [bars] of the tab, or its [systems], both counted from 1 in the order written, and both empty where it is said of all
 * of the tab.
 */
public data class TabProblem(
    val kind: ChordProProblem.Kind,
    val bars: List<Int> = emptyList(),
    val systems: List<Int> = emptyList(),
) {

    public companion object {

        /**
         * Every reason each tab of [song] (its tabs as its file writes them) is silent, read for [player], by the tab's
         * environment; a tab that plays whole has no entry.
         */
        public fun problemsIn(song: ChordProSong, player: TabPlayer): Map<Int, List<TabProblem>> =
            ChordProTabPlayback.tabsOf(song, player).associate { it.environment to TabProblems.of(it) }.filterValues { it.isNotEmpty() }
    }
}
