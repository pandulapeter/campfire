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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking

/**
 * [theirs] with the changes [ours] made to [base] made too, line by line: null where a line one of them changed is
 * changed by the other, or stands next to one it changed (two insertions at one place included), whose order
 * nothing decides. Lines are split at `\n` alone, so a `\r` stays in its line and a CRLF file compares as written.
 */
internal fun linesMerged(base: String, ours: String, theirs: String): String? {
    val baseLines = base.split("\n")
    val ourHunks = hunksOf(baseLines, ours.split("\n"))
    val theirHunks = hunksOf(baseLines, theirs.split("\n"))
    if (ourHunks.any { a -> theirHunks.any { b -> a.start <= b.end && b.start <= a.end } }) return null
    val merged = ArrayList<String>(baseLines.size)
    var cursor = 0
    (ourHunks + theirHunks).sortedBy { it.start }.forEach { hunk ->
        merged.addAll(baseLines.subList(cursor, hunk.start))
        merged.addAll(hunk.lines)
        cursor = hunk.end
    }
    merged.addAll(baseLines.subList(cursor, baseLines.size))
    return merged.joinToString("\n")
}

/**
 * Whether [merged] names and holds its grooves as soundly as [ours] and [theirs] do: no groove named and not held, and
 * no name held twice, that neither of them already had (a built-in named by its id counts the same on every side). A
 * line merge alone cannot see this, since a groove is named across lines: one side renaming or removing a groove while
 * the other adds a line naming it elsewhere merges into a file naming a groove it no longer holds.
 */
internal fun isMergeSound(merged: String, ours: String, theirs: String): Boolean {
    val result = GrooveNaming(merged)
    val sides = listOf(GrooveNaming(ours), GrooveNaming(theirs))
    return result.unresolved.all { name -> sides.any { name in it.unresolved } } && result.doubled.all { name -> sides.any { name in it.doubled } }
}

/** The grooves [text] names but holds no block of ([unresolved]), and those it holds more than once ([doubled]). */
private class GrooveNaming(text: String) {
    private val held = ChordProBacking.stylesIn(text).map { it.normalized().name }
    val unresolved = BackingDraftReading(text).referencedGrooves - held.toSet()
    val doubled = held.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
}

/** The base's lines `[start, end)` replaced by [lines]; an insertion where [start] equals [end]. */
private class Hunk(val start: Int, val end: Int, val lines: List<String>)

/**
 * The hunks that turn [base] into [changed], in base order: the common prefix and suffix dropped, the middles diffed by a
 * longest common subsequence. Middles past [MAX_DIFF_CELLS] become one hunk, which then overlaps anything in it.
 */
private fun hunksOf(base: List<String>, changed: List<String>): List<Hunk> {
    var prefix = 0
    while (prefix < base.size && prefix < changed.size && base[prefix] == changed[prefix]) prefix++
    var suffix = 0
    while (suffix < base.size - prefix && suffix < changed.size - prefix && base[base.size - 1 - suffix] == changed[changed.size - 1 - suffix]) suffix++
    val a = base.subList(prefix, base.size - suffix)
    val b = changed.subList(prefix, changed.size - suffix)
    if (a.isEmpty() && b.isEmpty()) return emptyList()
    if (a.size.toLong() * b.size > MAX_DIFF_CELLS || a.isEmpty() || b.isEmpty()) return listOf(Hunk(prefix, prefix + a.size, b))
    val width = b.size + 1
    // The length of the longest common subsequence of a[i..] and b[j..], filled from the end.
    val lengths = IntArray((a.size + 1) * width)
    for (i in a.indices.reversed()) {
        for (j in b.indices.reversed()) {
            lengths[i * width + j] = if (a[i] == b[j]) lengths[(i + 1) * width + j + 1] + 1 else maxOf(lengths[(i + 1) * width + j], lengths[i * width + j + 1])
        }
    }
    val hunks = mutableListOf<Hunk>()
    var start = -1
    var inserted = mutableListOf<String>()
    var i = 0
    var j = 0
    fun close() {
        if (start >= 0) hunks += Hunk(prefix + start, prefix + i, inserted)
        start = -1
        inserted = mutableListOf()
    }
    while (i < a.size || j < b.size) {
        when {
            i < a.size && j < b.size && a[i] == b[j] -> {
                close()
                i++
                j++
            }

            j == b.size || (i < a.size && lengths[(i + 1) * width + j] >= lengths[i * width + j + 1]) -> {
                if (start < 0) start = i
                i++
            }

            else -> {
                if (start < 0) start = i
                inserted += b[j]
                j++
            }
        }
    }
    close()
    return hunks
}

private const val MAX_DIFF_CELLS = 4_000_000L
