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

import com.pandulapeter.campfire.testing.HardText
import kotlin.random.Random

/** One thing done to the text of a song, where [at] says and with what [pick] says, or the song everything after is done to. */
internal data class SongDamage(val kind: Kind, val at: Int, val pick: Int) {

    enum class Kind {
        /** The song starts as this one, which is the first where none is named. */
        SONG,

        /** A number becomes one nobody means: none, too many, below zero. */
        NUMBER,

        /** What a directive or a field of a tune says becomes something it cannot. */
        VALUE,

        /** A character the notations read is put in, or one is taken out. */
        MARK,
        LINE_TAKEN,
        LINE_REPEATED,
        LINES_SWAPPED,

        /** A few lines of another song, wherever they fall. */
        LINES_BROUGHT,

        /** A line is repeated until there are thousands of bars. */
        LINE_MANY_TIMES,
        DIRECTIVE,
        TEXT,
        CUT,
    }

    fun doneTo(text: String, songs: List<String>): String {
        val lines = text.split('\n')
        val line = at % lines.size
        fun withLine(change: (String) -> String) = lines.toMutableList().also { it[line] = change(it[line]) }.joinToString("\n")
        return when (kind) {
            Kind.SONG -> songs[pick % songs.size]
            Kind.NUMBER -> NUMBER.findAll(text).toList().let { numbers -> if (numbers.isEmpty()) text else text.replaceRange(numbers[at % numbers.size].range, NUMBERS[pick % NUMBERS.size]) }
            Kind.VALUE -> VALUE.findAll(text).toList().let { values -> if (values.isEmpty()) text else text.replaceRange(values[at % values.size].groups[2]!!.range, VALUES[pick % VALUES.size]) }
            Kind.MARK -> withLine { old -> (pick / MARKS.length % (old.length + 1)).let { place -> if (pick % 3 == 0) old.removeRange(place, minOf(place + 1, old.length)) else old.replaceRange(place, place, "${MARKS[pick % MARKS.length]}") } }
            Kind.LINE_TAKEN -> lines.filterIndexed { index, _ -> index != line }.joinToString("\n")
            Kind.LINE_REPEATED -> withLine { "$it\n$it" }
            Kind.LINES_SWAPPED -> lines.toMutableList().also { it[line] = lines[pick % lines.size].also { _ -> it[pick % lines.size] = lines[line] } }.joinToString("\n")
            Kind.LINES_BROUGHT -> songs[pick % songs.size].split('\n').let { other -> withLine { old -> "$old\n${other.drop(pick / songs.size % other.size).take(8).joinToString("\n")}" } }
            Kind.LINE_MANY_TIMES -> withLine { old -> List(if (pick % 4 == 0) MANY else FEW) { old }.joinToString("\n") }
            Kind.DIRECTIVE -> withLine { old -> "$old\n{${DIRECTIVES[pick % DIRECTIVES.size]}: ${VALUES[pick / DIRECTIVES.size % VALUES.size]}}" }
            Kind.TEXT -> withLine { old -> HardText.entries[pick % HardText.entries.size].text.take(LONGEST_TEXT).let { hard -> old.replaceRange(old.length / 2, old.length / 2, hard) } }
            Kind.CUT -> text.take(at % (text.length + 1))
        }
    }

    private companion object {
        const val MANY = 1_500
        const val FEW = 40
        const val LONGEST_TEXT = 2_000
        const val MARKS = "|:[](){}<>.-~%x=/\\\"'^_,!$&*z3"
        val NUMBER = Regex("\\d+")

        /** A directive's or an ABC field's name and what it says. */
        val VALUE = Regex("(\\{[^:{}\\n]+:\\s*|(?m)^[A-Zw]:)([^}\\n]*)")
        val NUMBERS = listOf("0", "1", "2", "7", "13", "29", "31", "99", "299", "301", "1000", "65536", "2147483647", "2147483648", "99999999999999999999", "-1", "-3", "0.5", "1e9", "", "٣", "½")
        val DIRECTIVES = listOf(
            "tempo", "time", "key", "capo", "transpose", "x_campfire_style", "x_campfire_over", "x_campfire_track", "start_of_grid", "start_of_tab", "start_of_abc", "x_campfire_time",
            "key-guitar", "tempo-guitar!", "start_of_grid-ukulele", "start_of_verse-guitar", "start_of_tab-guitar!",
        )
        val VALUES = listOf(
            "", " ", "0", "0/0", "0/4", "4/0", "4/4", "5/8", "7/8", "12/8", "3/2", "1/1", "16/16", "17/4", "4/3", "-4/4", "4/-4", "4", "/", "C", "C|", "none", "4/4 3/4", "2+3/8", "1000000/4", "4/1000000",
            "30", "300", "1", "10000", "99999999999", "-120", "120.5", "60-80", "NaN", "Infinity", "fast", "1/4=0", "1/0=120", "0/4=120", "1/4=99999999", "Allegro 1/4=60", "\"quick\"", "1/8=", "=120",
            "Mine", "Four", "Verse", "nobody", "funk", "waltz", "Am", "H", "Z", "C#m7b5/G", "K:none", "HP", "D clef=tab", "C octave=99", "kick: x", "bass: R R R R R R R", "guitar: ~", "bass:", ": x",
            "label=\"x\" shape=\"0x0\"", "shape=\"99999x99999\"", "shape=\"1+4x4+1\"", "x x x | y", "1/0", "0/1", "1/1000000", "1/64",
        )
    }
}

/** [songs]' first with [damages] done to it, one after another. */
internal fun brokenSong(songs: List<String>, damages: List<SongDamage>): String = damages.fold(songs.first()) { text, damage -> damage.doneTo(text, songs) }

/** A song of [songCount] and a few things done to it, most of them small. */
internal fun songDamagesOf(random: Random, songCount: Int): List<SongDamage> = listOf(SongDamage(SongDamage.Kind.SONG, at = 0, pick = random.nextInt(songCount))) +
    List(random.nextInt(1, 7)) { SongDamage(KINDS.random(random), at = random.nextInt(1_000_000), pick = random.nextInt(1_000_000)) }

/** The kinds as often as they come. */
private val KINDS = SongDamage.Kind.entries.flatMap { kind ->
    List(
        when (kind) {
            SongDamage.Kind.SONG -> 0
            SongDamage.Kind.NUMBER, SongDamage.Kind.VALUE, SongDamage.Kind.MARK -> 6
            SongDamage.Kind.LINE_MANY_TIMES, SongDamage.Kind.CUT -> 1
            else -> 2
        },
    ) { kind }
}
