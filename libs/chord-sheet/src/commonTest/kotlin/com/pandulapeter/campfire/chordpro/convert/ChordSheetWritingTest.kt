/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertTrue

/** What a song that does not show how its chords are written takes from the other songs of its book ([ChordSheetWriting]). */
class ChordSheetWritingTest {

    private fun line(text: String, bold: Boolean = false) =
        ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), 20.0 + index * 6.0, 26.0 + index * 6.0, 10.0, isBold = bold) })

    private val names = listOf("Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir", "Ginkgo", "Hazel", "Juniper", "Larch", "Maple", "Oak")

    /** A book whose songs have [rows] over their lyrics, its first one [more] too, its last one being [last]. */
    private fun lastOf(rows: List<String>, last: List<String>, more: List<String> = emptyList()): String {
        fun song(name: String, lines: List<String>) = ChordSheet.Page(listOf(line(name, bold = true)) + lines.map { line(it) })
        val pages = names.mapIndexed { index, name -> song(name, (if (index == 0) rows + more else rows).flatMap { listOf(it, "Words of $name sung in time") }) }
        return ChordSheetConverter.convert(ChordSheet(pages + song("Willow", last))).last()
    }

    private val latin = listOf("do     sim", "lam    sol7", "fa#m   mi7")

    @Test
    fun `a lone syllable over its lyric is a chord where the book names its chords in small Latin letters`() {
        val song = listOf("do     sol", "Over the hill", "la", "Under the willow", "mi", "down by the river")

        assertTrue("[La]Under the willow\n[Mi]down by the river" in lastOf(latin, song), lastOf(latin, song))
    }

    @Test
    fun `a syllable sung over and over is no chord in such a book either`() {
        val song = listOf("do     sol", "Under the willow", "la la la", "down by the river")

        assertTrue("la la la" in lastOf(latin, song), lastOf(latin, song))
    }

    @Test
    fun `a book of two ways to name chords says nothing of a song’s syllables`() {
        val song = lastOf(listOf("do     sim", "C      Am", "F      G7", "Em     D"), listOf("la", "Under the willow", "mi", "down by the river"))

        assertTrue("[la]" !in song.lowercase(), song)
    }

    @Test
    fun `a minus is a minor where the book marks its minors so`() {
        val song = lastOf(listOf("A-     D-", "E-     G"), listOf("C      A -", "Under the willow"))

        assertTrue("[C]Under [A-]the willow" in song, song)
    }

    @Test
    fun `small names are minors in a song without capitals where its book marks them so`() {
        val song = lastOf(listOf("DO     la", "FA     mi", "SOL    re"), listOf("la     mi", "Under the willow", "re     la", "down by the river"))

        assertTrue("[Lam]Under [Mim]the willow" in song, song)
    }

    @Test
    fun `a B beside the chords of a key with flats is flat in a book that calls the natural one H`() {
        val song = listOf("B      F", "Under the willow")

        assertTrue("[Bb]Under [F]the willow" in lastOf(listOf("C      G", "H7     Em"), song), lastOf(listOf("C      G", "H7     Em"), song))
        assertTrue("[B]Under [F]the willow" in lastOf(listOf("C      G"), song))
    }

    @Test
    fun `a B is flat by its song’s own key in a book that never writes an H`() {
        val rows = listOf("Dm     Gm", "Under the willow", "C      F", "down by the river", "B      F", "Over the hill")
        val song = lastOf(listOf("C      G", "D      Em"), rows + rows)

        assertTrue("[Bb]Over th[F]e hill" in song && "[B]" !in song, song)
    }

    @Test
    fun `a B beside the chords of a key with sharps stays natural in a book of flat ones`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("Em     Bm     C", "Under the willow tree", "G      F#     B", "down by the river bank"))

        assertTrue("[Bm]" in song && "[B]" in song && "[Bb" !in song, song)
    }

    @Test
    fun `a B alone on its row is flat as the others of its song are`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("B      F", "Under the willow", "B  (2x)", "down by the river"))

        assertTrue("[B]" !in song && "B (2x)" !in song, song)
    }

    @Test
    fun `a B between bars set close is flat as one apart is`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("F|B|C|F", "Under the willow"))

        assertTrue("[Bb]" in song && "[B]" !in song, song)
    }

    @Test
    fun `a bass on B stays natural in a song whose other B is flat`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("F    C/B    B", "Under the willow tree"))

        assertTrue("[C/B]" in song && "[Bb]" in song, song)
    }

    @Test
    fun `a bass on B is flat under a chord that holds the flat note`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("Gm7/B   B", "Beneath the willow tree", "g/B    F", "down by the river"))

        assertTrue("[Gm7/Bb]Beneath [Bb]the" in song && "[g/Bb]down" in song, song)
    }

    @Test
    fun `a syllable trailing off keeps its dots beside chords the book spells its own way`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("B      F", "Under the willow", "Lá...", "", "F", "down by the river"))

        assertTrue("Lá..." in song && "[Bb]" in song, song)
    }

    @Test
    fun `a suspended E says nothing of flats`() {
        val song = lastOf(listOf("C      G", "H7     Em"), listOf("Esus4  B", "Under the willow", "A      D", "down by the river"))

        assertTrue("[B]" in song, song)
    }

    @Test
    fun `small names on the notes of major chords stay major in a song without capitals`() {
        val song = lastOf(listOf("DO     la", "FA     mi", "SOL    re"), listOf("sol    do", "Under the willow", "re     sol", "down by the river"))

        assertTrue("[Sol]Under [Do]the willow" in song, song)
    }

    @Test
    fun `small names stay major beside the capitals a keyboard gave each row’s first one`() {
        val song = lastOf(listOf("DO     la", "FA     mi", "SOL    re"), listOf("Sol    do", "Under the willow", "Re     sol", "down by the river"))

        assertTrue("[Sol]Under [Do]the willow" in song, song)
    }

    @Test
    fun `small names are minors beside a capital where the book marks them so`() {
        val song = lastOf(listOf("DO     la", "FA     mi", "SOL    re"), listOf("la     mi", "Under the willow", "SI7    mi", "down by the river", "la     mi", "Under the willow", "la     mi", "Under the willow"))

        assertTrue("[Lam]Under [Mim]the willow" in song, song)
    }

    @Test
    fun `a song of single chords is played where its book shows rows of them`() {
        val song = lastOf(listOf("C      G", "Am     F"), listOf("C", "Under the willow", "G", "down by the river"))

        assertTrue("[C]Under the willow\n[G]down by the river" in song, song)
    }

    @Test
    fun `a line of one syllable stays sung in a book of Latin rows`() {
        val song = lastOf(listOf("DO      SOL", "REm     FA"), listOf("La", "Under the willow", "Si", "down by the river"))

        assertTrue("[La]" !in song && "[Si]" !in song, song)
    }

    @Test
    fun `chords in brackets among a sung syllable leave it sung`() {
        val song = lastOf(listOf("[C] Down the [G] road"), listOf("[E7] La la la [Am] La la la [A7] la la la", "[Dm] Under the willow", "La la la [E7] la la la"))

        assertTrue("[E7] La la la [Am] La la la [A7] la la la" in song, song)
    }

    @Test
    fun `a row or two in letters leave a book the small Latin names of its other songs`() {
        val rows = listOf("do     sim", "lam    sol7")

        assertTrue("[Lam]Under [Mim]the willow" in lastOf(rows, listOf("lam    mim", "Under the willow"), more = listOf("Em     Am")))
        assertTrue("[Do]Under [Fa#]the willow" in lastOf(rows, listOf("do     fa#", "Under the willow"), more = listOf("Do*    Do#*")))
        // The song's own letters come first.
        val lettered = lastOf(rows, listOf("Em     Am", "Under the willow", "lam    mim", "down by the river"), more = listOf("Em     Am"))
        assertTrue("[Lam]" !in lettered, lettered)
    }

    @Test
    fun `a book’s small names are minors in a song that takes its spelling where the others show them so`() {
        val song = lastOf(listOf("DO     la", "FA     mi", "SOL    re"), listOf("la     mi", "Under the willow"), more = listOf("Em     Am"))

        assertTrue("[Lam]Under [Mim]the willow" in song, song)
    }
}
