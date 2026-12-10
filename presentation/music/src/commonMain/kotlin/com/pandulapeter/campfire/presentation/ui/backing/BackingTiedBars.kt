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

/**
 * A step track's sounds, [bars] of them in loop order, with every bar opening on a hold (`-`, [opensOnHold]) holding on
 * the sound that reaches the end of the bar played before it ([read] hands it in as the tie, see [stepSoundsOf]): over
 * the same chord the earlier sound lasts on and the tied piece is taken out, over another the piece stays, the chord
 * struck again on the bar line. A run of whole bars of holds carries the sound on. Nothing is carried after a rest, from
 * or into a bar [read] gives nothing for (the track not heard there), nor between bars of another meter or tempo
 * ([timings]). A held voice ([isHeld]) keeps [heldOverBarLines]' limits, one bar line and [LONGEST_HELD_MILLIS]
 * ([barMillisOf]), the next bar then striking it again.
 *
 * The bar before the loop's first is its last, as the bass's `chordBefore` reads it, so that every pass plays the same:
 * where the first bar opens on a hold and the loop ends on a sound, the bars are read again with it tied into the first.
 * Positions are [read]'s, swung and cut, a bar's end being its played length ([lengthOf], a short bar's cut).
 */
internal fun tiedOverBarLines(
    bars: Int,
    read: (loopBar: Int, tie: BackingSound?) -> List<BackingSound>,
    opensOnHold: (loopBar: Int) -> Boolean,
    lengthOf: (loopBar: Int) -> Double,
    timings: List<BackingSectionTiming>,
    isHeld: Boolean,
    barMillisOf: (loopBar: Int) -> Int,
): List<List<BackingSound>> {
    if ((0 until bars).none(opensOnHold)) return (0 until bars).map { read(it, null) }
    val fold = TieFold(bars, read, opensOnHold, lengthOf, timings, isHeld, barMillisOf)
    val first = fold.run(entering = null)
    // What enters the first bar is what the loop's last leaves, which a run that started with nothing has found.
    return if (opensOnHold(0) && first.open != null) fold.run(entering = first.open).bars else first.bars
}

/** A sound reaching the end of the bar just read: its [owner] bar, whose last sound it is, starting [reach] bars before that end. */
private class OpenSound(val sound: BackingSound, val owner: Int, val reach: Double)

private class TieFold(
    private val bars: Int,
    private val read: (loopBar: Int, tie: BackingSound?) -> List<BackingSound>,
    private val opensOnHold: (loopBar: Int) -> Boolean,
    private val lengthOf: (loopBar: Int) -> Double,
    private val timings: List<BackingSectionTiming>,
    private val isHeld: Boolean,
    private val barMillisOf: (loopBar: Int) -> Int,
) {

    class Result(val bars: List<List<BackingSound>>, val open: OpenSound?)

    fun run(entering: OpenSound?): Result {
        val lists = mutableListOf<MutableList<BackingSound>>()
        val ends = mutableMapOf<Int, Double>()
        var open = entering
        for (loopBar in 0 until bars) {
            val previous = (loopBar - 1).mod(bars)
            val incoming = open?.takeIf { opensOnHold(loopBar) && timings[loopBar] == timings[previous] }
            val list = read(loopBar, incoming?.sound).toMutableList()
            val piece = list.firstOrNull()?.takeIf { incoming != null && it.start <= EPSILON }
            val isJoined = incoming != null && piece != null && canJoin(incoming, piece, loopBar, previous)
            if (isJoined) {
                ends[incoming.owner] = incoming.reach + piece.end
                list.removeAt(0)
            }
            val length = lengthOf(loopBar)
            open = when {
                list.lastOrNull()?.let { it.end >= length - EPSILON } == true -> OpenSound(list.last(), loopBar, length)
                isJoined && list.isEmpty() && piece.end >= length - EPSILON -> OpenSound(incoming.sound, incoming.owner, incoming.reach + length)
                else -> null
            }
            lists += list
        }
        // An owner's open sound is its list's last: a tied piece is a bar's first, before any sound of its own.
        ends.forEach { (owner, end) -> lists[owner].lastOrNull()?.let { lists[owner][lists[owner].lastIndex] = it.copy(end = end) } }
        return Result(lists, open)
    }

    /** Whether [piece], tied in at [loopBar]'s start, goes on as [incoming]'s sound rather than striking its chord again. */
    private fun canJoin(incoming: OpenSound, piece: BackingSound, loopBar: Int, previous: Int) = piece.chord == incoming.sound.chord &&
        (!isHeld || (incoming.owner == previous && (incoming.reach + piece.end - incoming.sound.start) * barMillisOf(loopBar) <= LONGEST_HELD_MILLIS))
}
