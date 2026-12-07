/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

/**
 * A backing style: the [tracks] that play along with a grid, as one `{start_of_x_campfire_backing}` environment writes
 * them, named by its `name` attribute. See [ChordProBacking].
 */
public data class BackingStyle(val name: String, val tracks: List<BackingTrack>)

/**
 * One line of a [BackingStyle]: the [instrument] it is played on, as written, and the [name] that tells it apart from
 * another track on the same instrument (`rhythm guitar:`), null where the line names the instrument alone.
 */
public data class BackingTrack(val name: String?, val instrument: String, val pattern: BackingPattern) {

    /** The instrument Campfire plays the track on, or null for one it does not know, whose track is muted. */
    val kind: BackingInstrument? get() = BackingInstrument.of(instrument)
}

/** What a [BackingTrack] plays, bar after bar, looped over the grid. */
public sealed interface BackingPattern {

    /** The steps of each bar of a pattern [bars] long (`|` between them), at least one step each, or no bar for silence. */
    public data class Steps(val bars: List<List<BackingStep>>) : BackingPattern

    /** The strokes of the grid's own strum row (`|S`), written `strum`. */
    public data object Strum : BackingPattern
}
