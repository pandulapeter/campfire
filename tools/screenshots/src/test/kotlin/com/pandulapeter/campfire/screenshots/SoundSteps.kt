/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import kotlin.random.Random

/** Everything a player can do to what sounds, by the screen or sheet that has to be open for it ([SoundPlace]). */
internal enum class SoundAction(val places: Set<SoundPlace>, val weight: Int = 1) {
    /** The metronome's play and stop: the tab's button, the song's dock, or the Backing screen's click button. */
    CLICK(setOf(SoundPlace.SONG, SoundPlace.METRONOME, SoundPlace.BACKING), weight = 6),

    /** The backing's play and pause (stop on the Backing screen). */
    BACKING(setOf(SoundPlace.SONG, SoundPlace.BACKING), weight = 6),
    BACKING_STOP(setOf(SoundPlace.SONG), weight = 2),

    /** A later section's play chip. */
    SECTION(setOf(SoundPlace.SONG), weight = 2),

    /** The chip of a tab its song leaves out of its order, which loops alone. */
    TAB(setOf(SoundPlace.SONG), weight = 3),
    PAGE(setOf(SoundPlace.SONG), weight = 2),
    PHRASE(setOf(SoundPlace.SCALE_SHEET, SoundPlace.CHORD_SHEET), weight = 8),
    TONE(setOf(SoundPlace.TUNER, SoundPlace.TUNER_SHEET), weight = 8),
    REFERENCE_PITCH(setOf(SoundPlace.TUNER, SoundPlace.TUNER_SHEET), weight = 4),
    CLOSE_SHEET(SoundPlace.entries.filterTo(mutableSetOf()) { it.isSheet }, weight = 3),
    OPEN_SCALE(setOf(SoundPlace.SONG, SoundPlace.SONGS, SoundPlace.CHORD_SHEET)),
    OPEN_CHORD(setOf(SoundPlace.SONG, SoundPlace.SONGS, SoundPlace.SCALE_SHEET)),
    OPEN_TUNER_SHEET(setOf(SoundPlace.SONG), weight = 2),
    OPEN_EXPORT(setOf(SoundPlace.SONG)),
    GO_TO_SONGS(SoundPlace.entries.filterTo(mutableSetOf()) { !it.isSheet }),
    GO_TO_SONG(setOf(SoundPlace.SONGS, SoundPlace.METRONOME, SoundPlace.TUNER, SoundPlace.BACKING), weight = 4),
    GO_TO_METRONOME(setOf(SoundPlace.SONGS, SoundPlace.BACKING, SoundPlace.TUNER), weight = 3),
    GO_TO_BACKING(setOf(SoundPlace.SONGS, SoundPlace.METRONOME, SoundPlace.TUNER), weight = 3),
    GO_TO_TUNER(setOf(SoundPlace.SONGS, SoundPlace.METRONOME, SoundPlace.BACKING), weight = 3),

    /** A call, or headphones pulled, while everything asked for has settled. */
    LOSE_AUDIO(SoundPlace.entries.toSet()),
    STALL(SoundPlace.entries.toSet()),
    HIDE_APP(SoundPlace.entries.toSet()),

    /** Waits until nothing is pending any more, and compares. */
    SETTLE(SoundPlace.entries.toSet(), weight = 5),
}

/** Where the player is, as far as sound is concerned. */
internal enum class SoundPlace(val isSheet: Boolean = false) {
    SONGS,
    SONG,
    METRONOME,
    BACKING,
    TUNER,
    SCALE_SHEET(isSheet = true),
    CHORD_SHEET(isSheet = true),
    TUNER_SHEET(isSheet = true),
    EXPORT_SHEET(isSheet = true),
}

/** One press, [waitMillis] after the one before it; [pick] chooses among what the action has several of. */
internal data class SoundStep(val action: SoundAction, val waitMillis: Long, val pick: Int) {
    override fun toString() = "$action after $waitMillis ms (pick $pick)"
}

/**
 * [count] presses of [random]'s, each one possible where the ones before it lead: often twice on the same button, the
 * second a moment after the first, which is while the first one's start or stop is still under way.
 */
internal fun soundStepsOf(random: Random, count: Int): List<SoundStep> {
    var places = listOf(SoundPlace.SONGS)
    // A device that stalled is not heard on time, which leaves less to compare: most sequences go without.
    val actions = SoundAction.entries.filter { it != SoundAction.STALL || random.nextInt(4) == 0 }
    return buildList {
        while (size < count) {
            val last = lastOrNull()
            val isRepeated = last != null && last.action in REPEATED && last.action.places.any { it == places.last() } && random.nextInt(3) == 0
            val action = if (isRepeated) last.action else actions.filter { places.last() in it.places }.weighted(random)
            add(SoundStep(action, waitMillis = waitOf(random), pick = if (isRepeated) last.pick else random.nextInt(PICKS)))
            places = places.after(action)
        }
    }
}

/** Where [action] leads from here: the screen, and the sheets over it. */
internal fun List<SoundPlace>.after(action: SoundAction): List<SoundPlace> = when (action) {
    SoundAction.CLOSE_SHEET -> dropLast(1)
    SoundAction.OPEN_SCALE -> listOf(first(), SoundPlace.SCALE_SHEET)
    SoundAction.OPEN_CHORD -> listOf(first(), SoundPlace.CHORD_SHEET)
    SoundAction.OPEN_TUNER_SHEET -> this + SoundPlace.TUNER_SHEET
    SoundAction.OPEN_EXPORT -> this + SoundPlace.EXPORT_SHEET
    SoundAction.GO_TO_SONGS -> listOf(SoundPlace.SONGS)
    SoundAction.GO_TO_SONG -> listOf(SoundPlace.SONG)
    SoundAction.GO_TO_METRONOME -> listOf(SoundPlace.METRONOME)
    SoundAction.GO_TO_BACKING -> listOf(SoundPlace.BACKING)
    SoundAction.GO_TO_TUNER -> listOf(SoundPlace.TUNER)
    else -> this
}

private fun List<SoundAction>.weighted(random: Random): SoundAction {
    var left = random.nextInt(sumOf(SoundAction::weight))
    return first { action ->
        left -= action.weight
        left < 0
    }
}

private fun waitOf(random: Random): Long = when (random.nextInt(10)) {
    in 0..1 -> 0
    in 2..5 -> random.nextLong(1, 120)
    in 6..8 -> random.nextLong(120, 900)
    else -> random.nextLong(900, 4_000)
}

private val REPEATED = setOf(SoundAction.CLICK, SoundAction.BACKING, SoundAction.PHRASE, SoundAction.TONE, SoundAction.SECTION, SoundAction.TAB)
private const val PICKS = 60
