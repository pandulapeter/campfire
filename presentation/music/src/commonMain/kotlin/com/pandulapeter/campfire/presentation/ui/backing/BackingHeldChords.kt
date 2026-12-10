/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/** Whether the voice sounds for as long as it is held, rather than dying away by itself as a plucked or struck one does. */
internal val InstrumentVoice.isHeld get() = this == InstrumentVoice.PAD || this == InstrumentVoice.ORGAN || this == InstrumentVoice.TONE

/**
 * A held voice's sounds, a track's [bars] of them in loop order, with a held chord (`~`) that reaches its bar's end held
 * on over the bar line through the next bar's held chord of the same name, which is then not struck: a pad swelling
 * again, or an organ's percussion clicking again, at every bar line of one chord is not how either is played. Across one
 * bar line only, so that an edit, a mute, or a solo, which the engine leaves a ringing hit to finish, reaches a held
 * chord at most two bars late; never across the loop's end, nor into a bar of another meter or tempo ([timings], each
 * bar's), which a sound measured in its first bar's would not fill, and not where the two bars ([barMillisOf]) would
 * outlast [LONGEST_HELD_MILLIS], the next bar then striking the chord again as written.
 */
internal fun heldOverBarLines(
    bars: List<List<BackingSound>>,
    timings: List<BackingSectionTiming>,
    barMillisOf: (loopBar: Int) -> Int,
): List<List<BackingSound>> {
    val held = bars.map { it.toMutableList() }
    for (loopBar in 0 until held.size - 1) {
        if (timings.getOrNull(loopBar) != timings.getOrNull(loopBar + 1)) continue
        val barMillis = barMillisOf(loopBar)
        val last = held[loopBar].lastOrNull() ?: continue
        val next = held[loopBar + 1].firstOrNull() ?: continue
        val isSameChordHeld = last.isSustained && next.isSustained && last.chord != null && last.chord == next.chord
        val end = 1 + next.end
        // The next bar's first sound is taken away below, so a sound held on into a bar is never held on again from it.
        if (isSameChordHeld && last.end >= 1 - EPSILON && next.start <= EPSILON && (end - last.start) * barMillis <= LONGEST_HELD_MILLIS) {
            held[loopBar][held[loopBar].lastIndex] = last.copy(end = end)
            held[loopBar + 1].removeAt(0)
        }
    }
    return held
}

/**
 * The longest a held voice sounds, as the engine renders it (`InstrumentSynthesizer.longestRingMillisOf`): a hit held
 * past it would fall silent before its end.
 */
internal const val LONGEST_HELD_MILLIS = 16_000
