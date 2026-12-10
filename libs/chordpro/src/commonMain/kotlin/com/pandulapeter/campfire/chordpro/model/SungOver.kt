/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

/**
 * The grid a lyric section is sung over, as its `{x_campfire_over}` names it, or, where it writes none, a hidden grid
 * whose label names the section ([isImplicit]): the backing plays that grid's bars again at the section's place
 * (`grid/`'s `ChordProPlays`). A section holding a grid line of its own has none.
 */
public data class SungOver(
    /** The name the directive gives, trimmed: a grid's label, or the name of the section an unlabelled grid stands in. */
    val name: String,
    /**
     * The groove the section's own groove line names (`{x_campfire_groove}`, beside its directive or inside its block), as a
     * writer writes a style's name, or null where it names none: then it plays its grid's.
     */
    val groove: String?,
    /**
     * Which of the song's directives that took effect this is, counted from 0 in the order the file writes them: what
     * names the section's play, as a grid's environment names a grid's. Every piece of a section, and a recall of its
     * chorus, carries the same one.
     */
    val ordinal: Int,
    /**
     * How many passes of the grid play at the section's place, as the directive's `times` says: 1 where less than 1, at
     * most 16, as a grid's own trailing count; null where it says nothing readable, when the play takes as many as the
     * section's chords match (`grid/`'s `ChordProPlays.timesOf`).
     */
    val times: Int? = null,
    /**
     * Whether no directive names the grid: the section writes no `{x_campfire_over}`, and a hidden grid's label names it
     * (its label, else its kind's name, compared as [com.pandulapeter.campfire.chordpro.grid.ChordProPlays] compares
     * labels). [name] is then that grid's label, which only a hidden grid answers to, and nothing of it is in the file.
     */
    val isImplicit: Boolean = false,
)
