/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import kotlin.random.Random

/** Everything that can happen to a song or a setlist, by the user's hands or from outside; the user walks to where each is offered. */
internal enum class NameAction(val weight: Int = 1) {
    CREATE(weight = 3),
    OPEN(weight = 2),
    OPEN_IN_SETLIST(weight = 6),
    PAGE(weight = 6),
    EDIT(weight = 8),
    TYPE(weight = 8),
    RETITLE_IN_EDITOR(weight = 2),
    SAVE(weight = 6),
    LEAVE(weight = 3),

    /** A song's file opened from outside the app over an editor with everything saved: its own song's or another's. */
    COVER_EDITOR(weight = 14),

    /** The menu's Duplicate under another title, the copy given words of its own and saved. */
    DUPLICATE(weight = 2),

    /** The details' form, which writes the header into the file; its name does not follow. */
    RETITLE(weight = 4),

    /** The menu's Update file name. */
    RENAME_FILE(weight = 6),
    DELETE(weight = 4),
    RESTORE(weight = 4),
    NEW_SETLIST(weight = 4),

    /** The details' form of a setlist, whose file follows its title. */
    RETITLE_SETLIST(weight = 3),
    DELETE_SETLIST(weight = 3),
    RESTORE_SETLIST(weight = 6),
    TICK(weight = 12),
    TEMPO(weight = 3),
    CAPO(weight = 3),
    TRANSPOSE(weight = 3),

    /** A key picked by its name, which sets the transposition rather than stepping it, to the one it has included. */
    PICK_KEY(weight = 3),
    RESET,

    /** The number of the song on screen for a MIDI device, which is the library's where the song is open in a setlist too. */
    MIDI(weight = 3),

    /** A tempo set and at once moved into the song's file from the Tempo sheet, a song being renamed included. */
    SAVE_TO_SONG(weight = 4),

    /** A transposition moved into the song's file while a setlist that transposes it too waits to be restored, which it then is. */
    SAVE_KEY_TO_SONG(weight = 4),
    SYNC_CHANGES(weight = 10),
    SYNC_DELETES(weight = 6),
    SYNC_BRINGS(weight = 2),

    /** Another device gives a setlist another name, or deletes it, while one of its songs is open from it. */
    SYNC_MOVES_SETLIST(weight = 3),

    /** One song or two, now and then with a setlist of them. */
    IMPORT(weight = 5),

    /** Import or Cancel in the review, each name already taken numbered or replaced. */
    ANSWER_IMPORT(weight = 5),

    /**
     * The app left and ended by the system, whatever is under way, then come back to from Recents or opened anew; now and
     * then a sync run changes or deletes a song's file while it is not there.
     */
    END_PROCESS(weight = 4),

    /** Waits until nothing is under way any more, and compares. */
    SETTLE(weight = 4),
}

/** One thing happening, [waitMillis] after the one before it; [pick] chooses among what the action has several of. */
internal data class NameStep(val action: NameAction, val waitMillis: Long, val pick: Int) {
    override fun toString() = "$action after $waitMillis ms (pick $pick)"
}

/** [count] steps of [random]'s, half of them while what the one before started is still under way. */
internal fun nameStepsOf(random: Random, count: Int): List<NameStep> = List(count) {
    var left = random.nextInt(NameAction.entries.sumOf(NameAction::weight))
    val action = NameAction.entries.first { action ->
        left -= action.weight
        left < 0
    }
    val waitMillis = when (random.nextInt(8)) {
        in 0..2 -> 0L
        in 3..4 -> random.nextLong(1, 40)
        in 5..6 -> random.nextLong(40, 700)
        else -> random.nextLong(700, 3_000)
    }
    NameStep(action, waitMillis, pick = random.nextInt(PICKS))
}

private const val PICKS = 5_040
