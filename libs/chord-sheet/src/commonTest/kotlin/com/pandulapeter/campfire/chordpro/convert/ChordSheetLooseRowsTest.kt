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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetLooseRowsTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** [row] as a sheet’s first chord row, over a lyric, between a title and a row nothing is odd about. */
    private fun sheetOf(row: String) = convert("The Mill\n\n$row\nThe river runs beside the old mill wheel\nAm          G\nAnd nobody is home\n")

    private fun assertRead(row: String, vararg names: String) {
        val line = sheetOf(row).lines().first { "wheel" in it }
        val chords = Regex("\\[([^\\]]+)]").findAll(line).map { it.groupValues[1] }.toList()
        assertTrue(names.toList() == chords, "$row was read as $line")
    }

    @Test
    fun `chords joined by arrows pointing left are left as the sheet has them`() {
        assertSung("Am <- C <- G")
        assertSung("Am <-- C <-- G")
        assertSung("Am \u2190 C \u2190 G")
        assertRead("Am     C     G  <- x2", "Am", "C", "G", "*x2")
    }

    @Test
    fun `chords in one pair of parentheses are a part of their row in a sheet of bare letters too`() {
        val song = convert("The Mill\n\nG        C\nThe river runs\nG   (C   D)\nBeside the mill")

        assertTrue("[G]Besid[C]e th[D]e mill" in song, song)
    }

    @Test
    fun `a flat sign with no note before it is no chord`() {
        for (line in listOf("1 2 \u266d3 4 5 6 \u266d7", "\u266d3 5 \u266d7", "bVII = \u266d7", "\u266d")) {
            val text = "Am    C    G\nHello there my friend\n$line"
            assertTrue(line in (ChordSheetConverter.convertFragment(text) ?: text), line)
            assertTrue(line in convert(text), line)
        }
        for (row in listOf("\u266d7   Am", "(\u266d7)  Am", "\u266d(Am)")) assertTrue("Hello there" in convert("$row\nHello there my friend"), row)
    }

    @Test
    fun `a flat or sharp sign set apart from its note belongs to it`() {
        assertRead("B \u266d   E \u266d   A \u266d", "Bb", "Eb", "Ab")
        assertRead("F \u266f   C \u266f   B", "F#", "C#", "B")
    }

    @Test
    fun `two names joined and nothing else are a legend`() = assertSung("H = B")

    @Test
    fun `a remark ending a row keeps its own parentheses`() {
        val song = convert("The Mill\n\nAm   C   G   (C -> D*) x2 or so(no chords)\n\nAm       C\nThe river runs")

        assertTrue("[Am] [C] [G] [*(C -> D*) x2 or so(no chords)]" in song, song)
    }

    @Test
    fun `an optional chord over a tab leaves the ones after it over their strings`() {
        val song = convert("The Mill\n\nAm       C\nThe river runs\n\n  G   D(A)     D\ne|-3---2-------2-|\nB|-0---3-------3-|\nG|-0---2-------2-|")

        assertTrue("  G   D (A)    D\n" in song, song)
    }

    @Test
    fun `a row over signs alone stands above them`() {
        val song = convert("The Mill\n\nAm       C\n||1|2| |||1||\n\nAm       C\nThe river runs")

        assertTrue("[Am] [C]\n||1|2|" in song, song)
    }

    @Test
    fun `a staff whose bars are drawn as a box’s is a tab under its chords`() {
        val song = convert("The Mill\n\nAm       C\nThe river runs\n\n    Dm    A\ne\u256b-2-5-3----2--\u253c\nB\u256b-----3-------\u253c\nG\u256b-----2-------\u253c")

        assertTrue("{start_of_tab}" in song && "[Dm]" !in song, song)
    }

    private fun assertSung(row: String) = sheetOf(row).let { assertTrue(row in it, it) }

    @Test
    fun `signs round and between the chords of a row are no part of it`() {
        assertRead("(Dm      F      C)", "Dm", "F", "C")
        assertRead("[Dm      F      C]", "Dm", "F", "C")
        assertRead("Am  ·  C  ·  G", "Am", "C", "G")
        assertRead("Am > C > G", "Am", "C", "G")
        assertRead("Am     Cm\\G     D", "Am", "Cm/G", "D")
        assertRead("(Am     F)     C", "Am", "F", "C")
        assertRead("Am     F     (C     G)", "Am", "F", "C", "G")
        assertRead("G.     D     Em....", "G", "D", "Em")
        assertRead("Am     C=F     G", "Am", "C", "F", "G")
        assertTrue("[Am][F][C][G]" in sheetOf("Am,F,C,G").replace(" ", ""), sheetOf("Am,F,C,G"))
        assertRead("G#m_____F#_____E", "G#m", "F#", "E")
        assertRead("G    G7/C/G7    Em", "G", "G7", "C", "G7", "Em")
    }

    @Test
    fun `the signs a songbook writes after a chord’s numbers are read and written as the notation has them`() {
        assertRead("Bm7(5-)     E7(9+)     A7(4/9)", "Bm7(b5)", "E7(#9)", "A7(4,9)")
        assertRead("C#\u00ba     DO7(7+)     A\u00d8", "C#\u00b0", "DO7(maj7)", "A\u00f8")
    }

    @Test
    fun `names run together are parted beside chords that stand alone`() {
        assertRead("Dm     E7     AmAmG", "Dm", "E7", "Am", "Am", "G")
        assertRead("C     G/DB7     Em", "C", "G/D", "B7", "Em")
    }

    @Test
    fun `a repeat count stuck to a brace leaves the row its chords`() = assertRead("Am     F     C     G }x2", "Am", "F", "C", "G", "*x2")

    @Test
    fun `a sharp or a bass or a minus set apart by a space belongs to its name`() {
        assertRead("F #     E      B7", "F#", "E", "B7")
        assertRead("A /F#     A /F#     Em", "A/F#", "A/F#", "Em")
        assertRead("A- -    D-    E-    A -", "A-", "D-", "E-", "A-")
        assertRead("G -     D     Em", "G", "D", "Em")
    }

    @Test
    fun `a seventh set apart by a space belongs to its name`() {
        assertRead("MI 7      LA-     RE", "MI7", "LA-", "RE")
        assertRead("LA-  LA -7    MI-    RE", "LA-", "LA-7", "MI-", "RE")
        assertRead("Am   G 7     C", "Am", "G7", "C")
    }

    @Test
    fun `minuses are minors in a song that sets every one of them apart`() {
        val song = convert("The Mill\n\nLA -       MI\nThe river runs beside the mill\nRE -       LA\nAnd nobody is home")

        assertTrue("[LA-]The river [MI]runs" in song && "[RE-]And" in song, song)
    }

    @Test
    fun `a dash set behind a letter is a minor only where the song sticks one to a name too`() {
        val dashed = convert("Green River Stone\n\nC        G -\ngreen river stone\nF        C -\npaper lantern hill")
        assertTrue("[C]green riv[G]er stone" in dashed && "[F]paper lan[C]tern hill" in dashed, dashed)
        val marked = convert("Green River Stone\n\nA-       D -\ngreen river stone\nE -      A-\npaper lantern hill")
        assertTrue("[A-]green riv[D-]er stone" in marked && "[E-]paper lan[A-]tern hill" in marked, marked)
    }

    @Test
    fun `dashes between chords or after a fuller one are no minors`() {
        val between = convert("The Mill\n\nA -       E - D\nThe river runs beside the mill\nD -       A\nAnd nobody is home")
        assertTrue("A-" !in between && "D-" !in between, between)
        val after = convert("The Mill\n\nA -       D7 -\nThe river runs beside the mill\nD -       A\nAnd nobody is home")
        assertTrue("A-" !in after && "D-" !in after, after)
        val held = convert("The Mill\n\nAm        G -\nThe river runs beside the mill\nC         D -\nAnd nobody is home\nC         G -\nAnd nobody is up")
        assertTrue("G-" !in held && "D-" !in held, held)
    }

    @Test
    fun `a seventh joining the chord before it leaves its row one of chords`() {
        val song = convert("The Mill\n\nDO    FA    SOL    DO -7\nThe river runs beside the old mill wheel")

        assertTrue("[FA]" in song && "[SOL]" in song && "-7" in song, song)
    }

    @Test
    fun `a chord row written with typographic hyphens is one`() = assertRead("LA\u2010   RE   MI\u22127   SOL", "LA-", "RE", "MI-7", "SOL")

    @Test
    fun `a syllable held with dashes keeps its chords`() =
        assertTrue("[C]" in convert("The Mill\n\nAm       C\nThe river runs\nG      C      G\nA-------------men").lines().last { "men" in it })

    @Test
    fun `a dash set apart is no minor where the song marks its minors with a letter`() = listOf("Em", "e ").forEach { minor ->
        val song = convert("The Mill\n\nC-   D -   G\nThe river runs\nC - D      $minor\nThe river runs\nC-   $minor    G\nThe river runs")

        assertTrue("[D-]" !in song && "[Dm]" !in song, song)
    }

    @Test
    fun `a chord alone under another one alone is never its lyric`() {
        val song = convert("The Mill\n\nh        C\nThe river runs\n                     a\n                     a\n\nG        C\nThe river runs")

        assertTrue("]a" !in song, song)
    }

    @Test
    fun `a sharp set apart belongs to the last of the names a dash joins`() {
        val song = convert("The Mill\n\nSOL      mi\nThe river runs\nRE       mi   SOL\nThe river runs on\nRE       LA-fa #\nThe river runs")

        assertTrue("ru[Fa#m]ns" in song, song)
    }

    @Test
    fun `counts between a row’s chords leave it all of them`() {
        val song = convert("The Mill\n\nAm       C\nThe river runs\n\nAm C (4x) D G(4x)")

        assertTrue("[Am] [C] [*4x] [D] [G] [*4x]" in song, song)
    }

    @Test
    fun `a chord alone between two rows is never a row’s lyric`() {
        val song = convert("The Mill\n\nG    Fis\nThe river runs\n\nG    fis\nfis\nG    fis\nd\nE    fis\nThe mill")

        assertTrue("]fi" !in song && "]d" !in song, song)
    }

    @Test
    fun `a string of a tab with no fret on it keeps its dashes`() {
        val song = convert("The Mill\n\nSOL      lam\nThe river runs\nSOL      mim\nAnd nobody\n\nD-------------\nA-----3-------")

        assertTrue("D-------------" in song, song)
    }

    @Test
    fun `a remark is a note among a row’s chords whatever it is stuck to and names`() {
        assertRead("C     D(strum)     G", "C", "D", "*strum", "G")
        assertRead("C     G  (hit the E note on the D string)", "C", "G")
        assertTrue("(hit the E note on the D string)" in sheetOf("C     G  (hit the E note on the D string)"))
    }

    @Test
    fun `the second key a sheet prints in brackets behind each chord is left out`() {
        assertRead("C(D)      Am(Bm)      G(A)", "C", "Am", "G")
        assertRead("C [D]     Am [Bm]     G [A]", "C", "Am", "G")
    }

    @Test
    fun `chords and remarks stuck together in turn are parted`() =
        assertRead("Am    Dm(V)Em(VII)    C", "Am", "Dm", "*V", "Em", "*VII", "C")

    @Test
    fun `a letter with signs beside itself is no chord row`() {
        val song = convert("The Mill\n\nH.=H\n\nAm       C\nThe river runs")

        assertTrue("H.=H" in song, song)
    }

    @Test
    fun `chords stacked over a lyric at the end of a song are kept`() {
        val song = convert("The Mill\n\nA7 Dm }x2\n\nDm\nThe river runs\nA7\nBeside the mill\nDm\nGm\nA7\nAnd nobody is home")

        assertTrue("[Dm] [Gm]\n[A7]And nobody" in song, song)
    }

    @Test
    fun `a bracketed progression with bars keeps its bars and its count`() {
        val song = convert("The Mill\n\nAm       C\nThe river runs\n\n[F#m|A|F#m|A|Bm|E] x2")

        assertTrue("[F#m] | [A] | [F#m] | [A] | [Bm] | [E] x2" in song, song)
    }

    @Test
    fun `a chord in brackets behind another that is no second key of it stays in its brackets`() {
        assertRead("C(D)      Am(F)       G(A)", "C", "(D)", "Am", "(F)", "G", "(A)")
        assertRead("C(D)      Am          G", "C", "(D)", "Am", "G")
    }

    @Test
    fun `a song’s number in front of its first row is no chord`() {
        assertRead("15   C      G7      C", "*15", "C", "G7", "C")
        assertRead("2.   C      G7      C", "*2.", "C", "G7", "C")
    }

    @Test
    fun `a line as likely sung or typed as a word stays one`() {
        listOf("La… La… La…", "Hm hm hm, hm hm....", "E, e, e, e", "C G 7", "AH, AH AH AH", "DE EDDA", "D: G A D", "Em = Mi Am = La", "Fmaj/ A", "A little, D").forEach(::assertSung)
    }

    @Test
    fun `letters parted by signs are chords only in a sheet that shows a fuller name`() {
        val result = convert("Choices\n\nA; B; C\nPick the one you like the best\n\nB; C; D\nAnd write it down")

        assertFalse("[A]" in result, result)
    }

    @Test
    fun `a long line of signs and brackets is read in time proportional to it`() {
        assertTakesTimeInProportion(wholeSize = 40_000, inputOf = { size -> "(".repeat(size / 2) + "Am=".repeat(size / 6) }) { sheetOf(it) }
    }

    @Test
    fun `a row over sung words is played though the line above it ends in a colon`() {
        fun song(above: String, below: String) = convert("The Mill\n\nlam      re\nThe river runs along\nre       sol\nAnd nobody is home\n$above\nlam      do\n$below")

        assertTrue("[Lam]Beside" in song("and he said to me:", "Beside the mill"), song("and he said to me:", "Beside the mill"))
        assertTrue("\nlam      do\n" in song("Keys to try:", "sol      re\nBeside the mill"))
        assertTrue("\nlam      do\n" in song("Acordes:", "Beside the mill"))
    }

    @Test
    fun `a name with a figure is another chord than the syllable it is written with`() {
        fun song(row: String) = convert("The Mill\n\nlam      re\nThe river runs along\nre       sol\nAnd nobody is home\n$row\nBeside the mill")

        assertTrue("[Re]Beside [RE7]the mill" in song("re     RE7"), song("re     RE7"))
        assertTrue("[Sol]" !in song("SOL    sol").substringAfter("home"), song("SOL    sol"))
    }

    @Test
    fun `a figure behind a slash of its own is a note on the chord before it`() {
        val song = convert("The Mill\n\nLAm      RE\nThe river runs along\nRE     /7+    SOL\nBeside the old mill")

        assertTrue("[RE]Beside [*/7+]the old [SOL]mill" in song, song)
    }

    @Test
    fun `a minus between two names marks the first a minor where the song marks its minors so`() {
        fun chordsOf(row: String) = convert("The Mill\n\nla-      re\nThe river runs along\nmi-      sol\nAnd nobody is home\n$row\nBeside the old mill wheel")
            .lines().first { "wheel" in it }.let { line -> Regex("\\[([^\\]]+)]").findAll(line).map { it.groupValues[1] }.toList() }

        assertEquals(listOf("Re", "La-", "Sol", "Mi-"), chordsOf("re    la-sol    mi-"))
        assertEquals(listOf("Re", "Do", "Fa", "Sol"), chordsOf("re    do-fa-sol"))
    }

    @Test
    fun `beats counted in one word are kept in a row of their own and move no chord over a lyric`() {
        fun song(row: String) = convert("The Mill\n\nAm       C\nThe river runs along\n$row\nAnd nobody is home by the mill")

        assertEquals(song("Am        F        C"), song("Am ///    F ///   C"))
        val alone = convert("The Mill\n\nAm       C\nThe river runs along\n\nAm /// F /// C\n\nAm       C\nAnd nobody is home")
        assertTrue("[Am] /// [F] /// [C]" in alone, alone)
    }

    @Test
    fun `names run together are parted in the spelling the song shows`() {
        fun latin(row: String) = convert("The Mill\n\nlam      re\nThe river runs along\nre       sol\nAnd nobody is home\n$row\nBeside the old mill wheel")
        fun german(row: String) = convert("The Mill\n\nfis      A\nThe river runs along\n$row\nBeside the old mill wheel")

        fun chordsOf(song: String) = Regex("\\[([^\\]]+)]").findAll(song.lines().first { "wheel" in it }).map { it.groupValues[1] }.toList()
        assertEquals(listOf("Sim7", "LA", "Re", "Sol"), chordsOf(latin("sim7LA    re     sol")))
        assertEquals(listOf("Re", "Fa#", "SOL", "Lam", "Re"), chordsOf(latin("reFa#SOL    lam    re")))
        assertEquals(listOf("DO7", "FA", "DO", "FA", "Re"), chordsOf(latin("DO7FADOFA    re")))
        assertEquals(listOf("DO", "Mi", "La", "SOL", "Mi"), chordsOf(latin("DOmi  la    SOLmi")))
        assertEquals(listOf("E", "A", "D", "A"), chordsOf(german("E    A    DA")))
        assertEquals(listOf("E", "D", "F#", "A"), chordsOf(german("E    DFisz    A")))
        // One in small letters alone is a word, and in a song that spells nothing so is one of bare letters.
        assertTrue("\nre    sol   fare\n" in latin("re    sol   fare"))
        assertEquals(listOf("E", "A", "*DA"), chordsOf(convert("The Mill\n\nAm       C\nThe river runs along\nE    A    DA\nBeside the old mill wheel")))
    }

    @Test
    fun `a chord stuck behind a remark of two words is one of its row`() = assertRead("Am    C    (like before)G", "Am", "C", "*like before", "G")

    @Test
    fun `optional chords in brackets that touch are kept as a note of their row`() {
        val song = convert("The Mill\n\nAm7       G\nThe river runs along\n\nEm Bm (D E7)(G Bm)\n\nAm7       G\nAnd nobody is home")
        assertTrue("\n[Em] [Bm] [*D E7, G Bm]\n" in song, song)
    }

    @Test
    fun `a word that is no chord stays where it stands among a row’s chords`() {
        assertRead("Am7        G       riff", "Am7", "G", "*riff")
        assertRead("C     G     Cmad9", "C", "G", "*Cmad9")
        assertRead("D       B0m       G", "D", "*B0m", "G")
        assertRead("Am7   Eb dim   B m7   riff", "Am7", "Ebdim", "Bm7", "*riff")
        assertRead("3 D C", "*3", "D", "C")
        assertRead("вст. Dm    A#    F", "*вст.", "Dm", "A#", "F")
        assertRead("Fa    Do    Lam    2v", "Fa", "Do", "Lam", "*2v")
        assertRead("A   E   közben lassan   F#m   D", "A", "E", "*közben lassan", "F#m", "D")
        assertRead("C      Am     FGC", "C", "Am", "*FGC")
        assertRead("C    /4     F  G", "C", "*/4", "F", "G")
        val alone = convert("The Mill\n\nAm       C\nThe river runs\n\nE  A  G#m  A } 2 рази\n\nAm       C\nAnd nobody is home")
        assertTrue("[E] [A] [G#m] [A] [*2 рази]" in alone, alone)
    }

    @Test
    fun `a line of short words is sung though more of them are chords’ names`() {
        listOf(
            "E A te", "Mi La Re mio", "Do Re Mi so la ti do", "A B C baby", "Am I A fool", "Em Em Em oi", "Es As bald", "E H te", "Am a já a ty", "Reina em Mim", "S O S D E", "Am     and nobody knows",
            "A malom Hm (96)", "The river runs, C D|Em|C D|", "C     #m     Fm7     G", "Am7     Hx/     F     G7", "[C]free G7   C   G7", "Dmi ráno A Dmi vlak A",
        ).forEach(::assertSung)
    }

    @Test
    fun `a line with its chords in brackets among its words is no row`() {
        val song = convert("The Mill\n\nAm      G\nThe river runs\n\nOn [G] such a [E7] road [Am] G F G\n[C] Beside the [F] old mill\n\nC  G  Am7  G      starting note E\n(C) Beside the (F) old mill")

        assertTrue("[*such" !in song && "[*On]" !in song && "starting note E\n" in song, song)
    }

    @Test
    fun `a line of names and words right under a row is its lyric`() {
        val song = convert("The Mill\n\nAm      C\nThe river runs\n\nAm  G  D7\nA.  I. D7\nAm      C\nAnd nobody is home")

        assertTrue("[*I.]" !in song, song)
    }

    @Test
    fun `a remark in a row of a sheet without columns gives it none`() {
        val rows = listOf("Dm F I C Dm", "Gm Dm C Dm", "C Dm", "Gm Dm7 F")
        val song = convert("The Mill\n\n" + rows.joinToString("\n\n") { "$it\nThe river runs along the old mill road" })

        assertTrue("[Dm] [F] [*I] [C] [Dm]\n" in song && "[C] [Dm]\n" in song, song)
    }

    @Test
    fun `a tuning or a list behind its label is no row of the song`() = listOf(
        "Tuning D A D G B E", "Keys to try: Am  C  or  G", "Am     G  (and then twice the", "D-----7-10-- A--5---   G",
    ).forEach(::assertSung)

    @Test
    fun `a word among chords makes no row where the text has none but it`() {
        val text = convert("The Mill\n\nAm  Dm  both\nWhat the two have in common is a note")

        assertTrue("Am  Dm  both" in text, text)
    }

    @Test
    fun `signs no name is written with are no part of the chord they are stuck to`() {
        assertRead("Bbmaj7     Am&     Dm", "Bbmaj7", "Am", "Dm")
        assertRead("A     G@     F#\u2192", "A", "G", "F#")
        assertRead("Am7     G     C     \u266a=D", "Am7", "G", "C", "*\u266a=D")
        assertRead("Am7     G     \u201eD\u201d", "Am7", "G", "*\u201eD\u201d")
    }

    @Test
    fun `a sharp typed in full width is the sharp it is`() = assertRead("F\uff03     C\uff03m7     B", "F#", "C#m7", "B")

    @Test
    fun `an invisible mark or a drawn line stuck to a chord is no part of it`() = assertRead("Am7\u200e     G     C\u2500\u2524     D", "Am7", "G", "C", "D")

    @Test
    fun `a sign that may say which chord it is stays on its name`() = listOf("\u266e", "\u2205", "\u25cb", "\uff0b", "\uff0d", "\u02da", "\u207a", "\uf023").forEach { sign ->
        assertRead("Am7     G     C     D$sign", "Am7", "G", "C", "*D$sign")
        assertRead("Am7     G     C     ${sign}D", "Am7", "G", "C", "*${sign}D")
    }

    @Test
    fun `chords printed among the words of their lines make no rows of them`() {
        val song = convert("The Mill\n\nDm      A\n\nDm River A7 Dm running A7\nDm Under A7 Dm bridges A7\n\nDm      A")

        assertTrue("Dm River A7 Dm running A7" in song, song)
    }
}
