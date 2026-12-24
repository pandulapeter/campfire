/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.campfire.chordpro.edit.TabProblem

/**
 * Why the tabs of the song drawn are silent, by their environment ([TabProblem.problemsIn]), which their chips say
 * ([TabSilenceChip]). The editor's Visual pane alone provides it, beside [LocalGridBacking]: that one is null for a song
 * with nothing to play, where a silent tab is most in need of it. Song details explains nothing on stage.
 */
internal val LocalTabProblems = compositionLocalOf<Map<Int, List<TabProblem>>> { emptyMap() }

/** The [LocalTabProblems] of the tabs [place] stands for, none for anything else. */
internal fun Map<Int, List<TabProblem>>.at(place: BackingPlace?): List<TabProblem> = (place as? BackingPlace.Tabs)?.environments.orEmpty().flatMap { get(it).orEmpty() }
