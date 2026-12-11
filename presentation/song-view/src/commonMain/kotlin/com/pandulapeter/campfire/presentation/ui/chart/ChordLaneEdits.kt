/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar

/**
 * The cells a bar's sheet edits: one holding cell for a bar with none of its own (empty, a `%`, or what a `%%` covers).
 * Every edit below is one a grid can say: a cell holds one chord, two splitting it in halves (`C~G`), or none, holding
 * the chord before (`.`); a half never holds, since `C~.` is no grid syntax.
 */
fun editableCellsOf(bar: GridLaneBar) = bar.cells.ifEmpty { listOf(emptyList()) }

/**
 * [this] divided into [count] cells covering the same bar: each new cell starts with the chord of the cell starting
 * where it starts, and holds where none does (`C G` in four is `C . G .`), so nothing changes what is heard but the
 * chords no new cell starts on, which only fewer cells lose.
 */
internal fun List<List<String>>.resized(count: Int): List<List<String>> {
    if (count < 1 || count == size || isEmpty()) return this
    return List(count) { index ->
        // The old cell starting at the new one's start, compared in whole numbers: index / count == old / size.
        val old = index * size / count
        if (old * count == index * size) this[old] else emptyList()
    }
}

/**
 * [this] with the part [part] of the cell [cell] made [chord]; a null [chord] holds the chord before. A grid cannot write
 * a half that holds, so a second half held joins the cell into its first half's chord, and a first half held is written
 * as [chordBefore] (the chord sounding before the cell), the whole cell holding where that is its second half's too;
 * unchanged where nothing sounds before it.
 */
internal fun List<List<String>>.withPart(cell: Int, part: Int, chord: String?, chordBefore: String?): List<List<String>> {
    val parts = getOrNull(cell) ?: return this
    val changed = when {
        chord == null && parts.size > 1 -> when {
            part > 0 -> parts.take(1)
            chordBefore == null -> return this
            chordBefore == parts[1] -> emptyList()
            else -> listOf(chordBefore) + parts.drop(1)
        }
        chord == null -> emptyList()
        parts.isEmpty() -> listOf(chord)
        part in parts.indices -> parts.toMutableList().also { it[part] = chord }
        else -> return this
    }
    return toMutableList().also { it[cell] = changed }
}

/**
 * [this] with the cell [cell] split into halves, each its chord ([chordBefore] for one holding the chord before), for
 * the second half to be picked; unchanged where it is split already or nothing sounds before it.
 */
internal fun List<List<String>>.withCellHalved(cell: Int, chordBefore: String?): List<List<String>> {
    val parts = getOrNull(cell) ?: return this
    val chord = parts.singleOrNull() ?: chordBefore.takeIf { parts.isEmpty() } ?: return this
    return toMutableList().also { it[cell] = listOf(chord, chord) }
}

/** [this] with the cell [cell] whole again, holding its first half's chord. */
internal fun List<List<String>>.withCellJoined(cell: Int): List<List<String>> {
    val parts = getOrNull(cell)?.takeIf { it.size > 1 } ?: return this
    return toMutableList().also { it[cell] = parts.take(1) }
}

/**
 * The chord sounding just before the cell [cell] of the bar at [bar] of [bars]: the last chord of a cell before it,
 * looking back through the bar and the bars before; null where none is written before it. A bar a sign repeats is
 * passed over, holding no cells of its own.
 */
fun chordBefore(bars: List<GridLaneBar>, bar: Int, cell: Int): String? {
    bars.getOrNull(bar)?.cells?.take(cell)?.lastOrNull { it.isNotEmpty() }?.let { return it.last() }
    return (minOf(bar, bars.size) - 1 downTo 0).firstNotNullOfOrNull { index -> bars[index].cells.lastOrNull { it.isNotEmpty() }?.last() }
}

/** The root a chord name starts with in the standard notation (`F#` of `F#m7`), or null where it starts with none. */
internal fun rootOf(name: String) = ROOT.find(name)?.value

/** What [name] names after its root and before a slash chord's bass (`m7` of `F#m7`, `7` of `G7/B`), empty for a major. */
internal fun qualityOf(name: String) = rootOf(name)?.let { name.removePrefix(it).substringBefore('/') } ?: ""

/** The bass a slash chord names after its slash (`B` of `G/B`), or null where [name] names none. */
internal fun bassOf(name: String) = name.substringAfter('/', "").takeIf { it.isNotEmpty() }

/** The index among [keys] (`libraryKeys`) of the key sounding as [name]'s root, whichever way either spells it. */
internal fun rootIndexIn(keys: List<String>, name: String?): Int? {
    val root = name?.let(::rootOf)?.let(ChordProChords::parse)?.root ?: return null
    return keys.indexOfFirst { ChordProChords.parse(it)?.root == root }.takeIf { it >= 0 }
}

/** The index among [keys] of the key sounding as [name]'s bass, null where it names none. */
internal fun bassIndexIn(keys: List<String>, name: String?): Int? = rootIndexIn(keys, name?.let(::bassOf))

/**
 * [name] on [root], its quality kept: a major on [root] where there is no chord yet. A slash chord's bass is dropped,
 * since a bass mostly names the chord's own inversion, which a new root makes another chord's.
 */
internal fun withRoot(name: String?, root: String) = root + (name?.let(::qualityOf) ?: "")

/** [name] as [quality] on its root, a slash chord keeping its bass; unchanged where it has no root to keep. */
internal fun withQuality(name: String, quality: String) = rootOf(name)?.let { it + quality + (bassOf(name)?.let { bass -> "/$bass" } ?: "") } ?: name

/** [name] over the bass [bass] (`G/B`), or with no bass where [bass] is null; unchanged where it has no root. */
internal fun withBass(name: String, bass: String?) = rootOf(name)?.let { it + qualityOf(name) + (bass?.let { "/$it" } ?: "") } ?: name

private val ROOT = Regex("^[A-G][#b]?")
