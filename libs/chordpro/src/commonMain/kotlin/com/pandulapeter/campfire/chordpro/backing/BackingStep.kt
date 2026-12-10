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

    /** The step this version plays for it: itself, or a [Modified] step's own. */
    public val played: BackingStep get() = this

    /**
     * Whether the step grid can edit a track holding it: not for a step this version cannot read ([Unknown]) nor one it
     * plays only in part ([Modified]), which are kept as written.
     */
    public val isEditable: Boolean get() = this !is Unknown && this !is Modified

    /** Nothing is struck (`.`). */
    public data object Rest : BackingStep

    /** A drum's hit, or the whole chord struck on any other instrument (`x`), [isAccent] for a louder one (`X`). */
    public data class Hit(val isAccent: Boolean) : BackingStep

    /** One note of the chord the grid names (`R`, `2`, `3`, `4`, `5`, `6`, `7`, `8`). */
    public data class Note(val role: BackingRole) : BackingStep

    /**
     * The sound of the step before lasts through this one too (`-`); a bar's first ones hold on the sound reaching the
     * end of the bar played before it. After a rest, a rest.
     */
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
     * A known [step] written with modifiers (`x@60`, `X?`, `R'`): its head is [step]'s token, and each modifier after it
     * starts with one of `'` `^` `!` `?` `@` `>`. This version plays [step] and writes back [token] as written; a later one
     * reads what the modifiers say.
     */
    public data class Modified(val step: BackingStep, val token: String) : BackingStep {
        override val played: BackingStep get() = step
    }

    /**
     * A [token] this version cannot read, which a later one may have written: heard as a rest, written back as it was,
     * so that no edit of this version destroys it. A parenthesised group (`(x x x)`, a later tuplet) is one, a single
     * step whatever stands inside it.
     */
    public data class Unknown(val token: String) : BackingStep
}

/**
 * Which note of a chord a [BackingStep.Note] plays: its root, second, third, fourth, fifth, sixth, seventh, or the root
 * an octave up, in the order of a scale from the root.
 */
public enum class BackingRole { ROOT, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH, OCTAVE }
