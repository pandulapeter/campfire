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

import com.pandulapeter.campfire.chordpro.tabs.PlayableTab

/**
 * What a [SongPlay] plays: a grid ([PlayedGrid]), a tab ([PlayedTab]), or an ABC tune ([PlayedTune]). Either way the
 * play's bars are the band's chords; a tab's or a tune's notes are its own, beside them.
 *
 * [environment] counts the environments of its own kind only (a grid's [PlayableGrid.environment], a tab's
 * [PlayableTab.environment], a tune's [PlayableTune.environment]), so grid 0 and tab 0 are two plays: whoever names a play by it names its kind too.
 */
public sealed interface PlaySource {

    /** Which environment of its kind it is, counted from 0 in the order the song writes them. */
    public val environment: Int

    /** The `{tempo}` in force at its first line, as the file writes it, null where the song names none. */
    public val tempo: String?

    /** The `{time}` in force at its first line, as the file writes it, null where the song names none: what it plays in. */
    public val time: String?
}

/** A grid played: at its place, or under a lyric section sung over it. */
public data class PlayedGrid(val grid: PlayableGrid) : PlaySource {
    override val environment: Int get() = grid.environment
    override val tempo: String? get() = grid.tempo
    override val time: String? get() = grid.time
}

/** A tab played at its place, its file not leaving it out (`{x_campfire_tab: play="false"}`). */
public data class PlayedTab(val tab: PlayableTab) : PlaySource {
    override val environment: Int get() = tab.environment
    override val tempo: String? get() = tab.tempo
    override val time: String? get() = tab.time
}

/** An ABC tune played at its place, as the caller heard it ([PlayableTune]). */
public data class PlayedTune(val tune: PlayableTune) : PlaySource {
    override val environment: Int get() = tune.environment
    override val tempo: String? get() = tune.tempo
    override val time: String get() = tune.time
}
