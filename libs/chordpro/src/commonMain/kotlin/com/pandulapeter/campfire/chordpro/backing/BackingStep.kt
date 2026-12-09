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
 * One step of a backing pattern's bar, which lasts the bar divided by its step count. What each means is what it is to
 * the track's instrument; the tokens that write them are in `backing/CLAUDE.md`.
 */
public sealed interface BackingStep {

    /** Nothing is struck (`.`). */
    public data object Rest : BackingStep

    /** A drum's hit, or the whole chord struck on any other instrument (`x`), [isAccent] for a louder one (`X`). */
    public data class Hit(val isAccent: Boolean) : BackingStep

    /** One note of the chord the grid names (`R`, `3`, `5`, `7`, `8`). */
    public data class Note(val role: BackingRole) : BackingStep

    /** The sound of the step before lasts through this one too (`-`); after a rest, a rest. */
    public data object Hold : BackingStep

    /** The whole chord, struck and held until the next step that sounds or the end of the bar (`~`). */
    public data object Sustain : BackingStep

    /**
     * The whole chord struck upward (`u`), lighter than a downstroke and from the highest string, as a strum row's `u`
     * is: with [MutedStroke], how a step track says a strum's direction (D-DU-UDU).
     */
    public data object Upstroke : BackingStep

    /** The strings struck under a damping hand (`m`), a short, soft chuck, as a strum row's `x` is. */
    public data object MutedStroke : BackingStep

    /**
     * A [token] this version cannot read, which a later one may have written: heard as a rest, written back as it was,
     * so that no edit of this version destroys it.
     */
    public data class Unknown(val token: String) : BackingStep
}

/** Which note of a chord a [BackingStep.Note] plays: its root, third, fifth, seventh, or the root an octave up. */
public enum class BackingRole { ROOT, THIRD, FIFTH, SEVENTH, OCTAVE }
