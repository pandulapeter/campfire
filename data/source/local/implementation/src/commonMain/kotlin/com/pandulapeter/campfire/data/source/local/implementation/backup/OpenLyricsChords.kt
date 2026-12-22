/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.convert.ChordSheetLyrics
import com.pandulapeter.campfire.data.formats.document.XmlElement

/**
 * The names of OpenLyrics' chords. Up to version 0.8 a `<chord>` has its whole `name`; from 0.9 on it has a `root` and a
 * `bass`, always in English notation, and a `structure`: one of the format's short codes (`min7`), or the intervals
 * over the root (`m3-5-m7`), each a degree marked `m` (minor), `d` (diminished), or `a` (augmented).
 */
internal object OpenLyricsChords {

    /** The name of [chord] as a bracket can hold it, or null where it has none. */
    fun nameOf(chord: XmlElement): String? {
        val root = chord.attribute("root")?.trim()?.takeIf { it.isNotEmpty() }?.let(::respelled)
        val name = root?.let { note ->
            val suffix = chord.attribute("structure")?.trim()?.let { suffixOf(it) ?: it }.orEmpty()
            // An accidental right after the root would be read as the root's own: Cb6 is no C with a flat sixth.
            val quality = if (suffix.firstOrNull() == 'b' || suffix.firstOrNull() == '#') "($suffix)" else suffix
            val bass = chord.attribute("bass")?.trim()?.takeIf { it.isNotEmpty() }?.let { "/${respelled(it)}" }.orEmpty()
            note + quality + bass
        } ?: chord.attribute("name")
        return name?.let(ChordSheetLyrics::escaped)?.let(ForeignSongHeader::headerValue)
    }

    /** [note], or a key named by one, with a double sharp (`Fx`), which no chord name here has, as the note it sounds. */
    fun respelled(note: String) = if (note.getOrNull(1) == 'x') (DOUBLE_SHARPS[note.first()] ?: note.take(2)) + note.drop(2) else note

    /**
     * What a chord name has after its root for [structure], or null where it is neither a short code nor intervals this
     * knows, a program writing the suffix itself (`m7`) among them.
     */
    private fun suffixOf(structure: String): String? {
        val intervals = (SHORT_CODES[structure] ?: structure).split('-').toMutableSet()
        fun take(vararg names: String) = names.firstOrNull { it in intervals }?.also(intervals::remove)
        if (intervals == setOf("5")) return "5"
        val third = take("3", "m3", "4", "2") ?: return null
        val fifth = take("5", "d5", "a5")
        val seventh = take("7", "m7", "d7")
        val isMinor = third == "m3"
        val isDiminished = fifth == "d5" && (seventh == "d7" && third != "3" || seventh == null && isMinor)
        val isAugmentedTriad = third == "3" && fifth == "a5" && seventh == null
        val suffix = buildString {
            append(if (isDiminished) "dim" else if (isMinor) "m" else if (isAugmentedTriad) "aug" else "")
            when (seventh) {
                "d7" -> if (isDiminished) append('7') else return null
                null -> {
                    if (take("6") != null) append('6')
                    if (take("m6") != null) append("b6")
                }
                else -> {
                    if (seventh == "7") append("maj")
                    // A chord's number is its highest natural extension, which implies the ones under it: a flat ninth
                    // under an eleventh leaves the seventh, with the eleventh added.
                    val extensions = if ("m9" in intervals && "13" !in intervals) emptyList() else listOf("13", "11", "9").filter { take(it) != null }
                    append(extensions.firstOrNull() ?: "7")
                }
            }
            if (!isDiminished && !isAugmentedTriad) append(if (fifth == "d5") "b5" else if (fifth == "a5") "#5" else "")
            if (take("9") != null) append(if (endsWith('6')) "/9" else "add9")
            if (take("m9") != null) append(if (isDiminished) "addb9" else "b9")
            // The tenth is the third, so a minor one beside a major third is what chord names call a sharp ninth.
            if (take("11") != null) append("add11")
            if (take("a9", "m10") != null) append("#9")
            if (take("a11") != null) append("#11")
            if (take("m13") != null) append("b13")
            if (third == "4" || third == "2") append("sus$third")
        }
        return suffix.takeIf { intervals.isEmpty() }
    }

    private val DOUBLE_SHARPS = mapOf('C' to "D", 'D' to "E", 'F' to "G", 'G' to "A", 'A' to "B")

    private val SHORT_CODES = mapOf(
        "power" to "5",
        "min" to "m3-5",
        "aug" to "3-a5",
        "dim" to "m3-d5",
        "dom7" to "3-5-m7",
        "maj7" to "3-5-7",
        "min7" to "m3-5-m7",
        "dim7" to "m3-d5-d7",
        "halfdim7" to "m3-d5-m7",
        "minmaj7" to "m3-5-7",
        "augmaj7" to "3-a5-7",
        "aug7" to "3-a5-m7",
        "maj6" to "3-5-6",
        "maj6b" to "3-5-m6",
        "min6" to "m3-5-6",
        "min6b" to "m3-5-m6",
        "dom9" to "3-5-m7-9",
        "dom9b" to "3-5-m7-m9",
        "maj9" to "3-5-7-9",
        "min9" to "m3-5-m7-9",
        "minmaj9" to "m3-5-7-9",
        "aug9" to "3-a5-m7-9",
        "halfdim9" to "m3-d5-m7-9",
        "sus4" to "4-5",
        "sus2" to "2-5",
        "add9" to "3-5-9",
    )
}
