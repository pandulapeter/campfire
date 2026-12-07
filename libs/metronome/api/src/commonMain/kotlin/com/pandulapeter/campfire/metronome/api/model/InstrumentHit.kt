/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * Notes struck together on one voice, saying nothing of when: a one-shot phrase places it in milliseconds
 * ([PhraseHit]), and a looped accompaniment will place the same hit by its tick in the bar. The engine has no notion of
 * a chord, a scale, or a style; whoever builds the hits decides which notes sound and in what order.
 *
 * @param notes MIDI note numbers (A4 is 69), all struck at once, sounding at the reference pitch the phrase is played at.
 * @param durationMillis How long the notes ring before they are damped, as a hand stops a string; a voice may die away
 *   sooner by itself.
 * @param level From 0 to 1, squared on its way to a gain as the click's volume is.
 * @param partners The second string of each note's course, in [notes]' order, for an instrument whose strings are pairs
 *   (a twelve-string's octaves, a mandolin's unisons): struck with its note, a moment later and a few cents apart, as the
 *   voice strikes a course. Null for a note on a string of its own; empty where none has one. A voice without strings
 *   sounds a partner as one more note.
 */
public data class InstrumentHit(
    val notes: List<Int>,
    val durationMillis: Int,
    val level: Float = 1f,
    val voice: InstrumentVoice = InstrumentVoice.GUITAR,
    val partners: List<Int?> = emptyList(),
)
