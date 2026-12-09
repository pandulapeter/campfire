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
 * One click, as it is heard.
 *
 * @param beatIndex The beat of the bar it is on, from 0.
 * @param barIndex The bar since the click started (or since the bar was last restarted), from 0.
 * @param level How the beat sounds; a subdivision carries its beat's level, since a muted beat mutes its
 *   subdivisions too.
 * @param isSubdivision Whether it is one of the clicks between the beats rather than the beat itself.
 * @param accompanimentBar The bar of the pattern's [Accompaniment] loop it falls in, from 0; null without one, and in its
 *   count-in.
 * @param isClickSounding Whether the click itself sounds on it (at whatever volume): false for the clicks switched off
 *   under an accompaniment ([MetronomePattern.isClickSounding]) and for the subdivisions of its count-in, whose beats
 *   sound even then. Only a click that sounds is felt, so a backing played without its clicks never vibrates.
 * @param timeSignature The signature of the bar it is in: the pattern's, or its accompaniment's span's
 *   ([Accompaniment.spans]), which is how a playhead counts a bar of another meter.
 * @param bpm The tempo of its beat, likewise, which is how a playhead moves between beats.
 */
public data class MetronomeBeat(
    val beatIndex: Int,
    val barIndex: Long,
    val level: BeatLevel,
    val isSubdivision: Boolean,
    val accompanimentBar: Int? = null,
    val isClickSounding: Boolean = true,
    val timeSignature: TimeSignature = TimeSignature.COMMON_TIME,
    val bpm: Int = MetronomePattern.DEFAULT_BPM,
)
