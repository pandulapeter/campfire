/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.TokenType
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.MetadataKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame

class ChordProHighlighterTest {

    /** The text each token covers, which is what a reader of a highlighting bug actually wants to see. */
    private fun spans(text: String) = ChordProHighlighter.tokenize(text).map { it.type to text.substring(it.start, it.end) }

    @Test
    fun `directive is split into its name and its value`() {
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{title:", TokenType.DIRECTIVE_VALUE to " Song", TokenType.DIRECTIVE_NAME to "}"),
            spans("{title: Song}"),
        )
    }

    @Test
    fun `the closing brace of a directive with a value is coloured like the opening one`() {
        // The value is the only part of the line that is not the directive itself, so the brace that ends it belongs
        // with the brace that starts it.
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_prechorus:",
                TokenType.DIRECTIVE_VALUE to " Pre-Chorus",
                TokenType.DIRECTIVE_NAME to "}",
            ),
            spans("{start_of_prechorus: Pre-Chorus}"),
        )
    }

    @Test
    fun `the chords of a comment or a label are coloured as chords and nothing else in it`() {
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{c:",
                TokenType.DIRECTIVE_VALUE to " Intro: ",
                TokenType.CHORD to "[G]",
                TokenType.DIRECTIVE_VALUE to " [*softly] [Chorus x2] [] ",
                TokenType.CHORD to "[F#m]",
                TokenType.DIRECTIVE_VALUE to " ",
                TokenType.CHORD to "[a]",
                TokenType.DIRECTIVE_NAME to "}",
            ),
            spans("{c: Intro: [G] [*softly] [Chorus x2] [] [F#m] [a]}"),
        )
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{soc:",
                TokenType.DIRECTIVE_VALUE to " ",
                TokenType.CHORD to "[Am]",
                TokenType.DIRECTIVE_NAME to "}",
            ),
            spans("{soc: [Am]}"),
        )
    }

    @Test
    fun `the chords of a comment’s text are the ones the transposition moves`() {
        val text = "Outro: [D] [*softly] [A] [Chorus x2] [bm] [b]"

        assertEquals(listOf("[D]", "[A]", "[b]"), ChordProHighlighter.chordsOfShownText(text).map { text.substring(it.start, it.end) })
    }

    @Test
    fun `the brackets of a setting are not chords`() {
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{title:", TokenType.DIRECTIVE_VALUE to " Song [G]", TokenType.DIRECTIVE_NAME to "}"),
            spans("{title: Song [G]}"),
        )
    }

    @Test
    fun `a directive with no colon is split after its name`() {
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{title ", TokenType.DIRECTIVE_VALUE to "Song", TokenType.DIRECTIVE_NAME to "}"),
            spans("{title Song}"),
        )
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{title:", TokenType.DIRECTIVE_VALUE to " a: b", TokenType.DIRECTIVE_NAME to "}"),
            spans("{title: a: b}"),
        )
    }

    @Test
    fun `the brackets of an abc block are not chords`() {
        assertEquals(
            listOf(TokenType.CHORD to "[C]"),
            spans("{start_of_abc}\n[CEG]\n{end_of_abc}\n[C]").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `the chord symbols of an abc tune are chords and its annotations and comments and fields and text blocks are not`() {
        val text = "{start_of_abc}\nX:1\nK:C\n\"^Chorus\"\"Am\"A2 \"^softly\"B \"G7\"c|[CEG] % \"C\"\n%\"D\"\nw: \"E\"\n" +
            "%%begintext\n\"F\" said\n%%endtext\n\"Dm\"d\n{end_of_abc}\n\"C\""
        assertEquals(
            listOf(TokenType.CHORD to "\"Am\"", TokenType.CHORD to "\"G7\"", TokenType.CHORD to "\"Dm\""),
            spans(text).filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `the names of a line of a tab that holds only chord names are chords`() {
        val text = "{start_of_tab}\nAm    C  | x2\ne|--0--1--|\nPlay it Am\n{end_of_tab}\nAm"
        assertEquals(
            listOf(TokenType.CHORD to "Am", TokenType.CHORD to "C"),
            spans(text).filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `a count line in a tab is not coloured as chords`() {
        assertEquals(
            emptyList(),
            spans("{start_of_tab}\n1 & 2 & 3 & 4 &\n1 2 3 4 5 6\n{end_of_tab}").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `a tab’s chord row is coloured as the transposition renames it`() {
        assertEquals(
            listOf(TokenType.CHORD to "G", TokenType.CHORD to "D"),
            spans("{start_of_tab}\nG  N.C.  D | x2\ne|--0--1--|\n{end_of_tab}").filter { it.first == TokenType.CHORD },
        )
        assertEquals(
            listOf(TokenType.CHORD to "Sol", TokenType.CHORD to "Re"),
            spans("{start_of_tab}\nSol  Re\n{end_of_tab}").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `a parenthesis or beat slash around a tab’s chords is left plain`() {
        val text = "{start_of_tab}\n(G  D) x2\nG / / / | D\n{end_of_tab}"
        val chords = ChordProHighlighter.tokenize(text).filter { it.type == TokenType.CHORD }

        assertEquals(listOf("G", "D", "G", "D"), chords.map { text.substring(it.start, it.end) })
        assertEquals(listOf(16, 19), chords.take(2).map { it.start })
    }

    @Test
    fun `any end of an environment ends a grid`() {
        assertEquals(
            listOf(TokenType.CHORD to "Am", TokenType.CHORD to "[Am]"),
            spans("{start_of_grid}\n| Am |\n{end_of_verse}\n[Am]La").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `any end of an environment ends a tab`() {
        assertEquals(
            listOf(TokenType.CHORD to "[3]"),
            spans("{start_of_tab}\ne|--[3]--|\n{end_of_chorus}\ne|--[3]--|").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `any end of an environment ends an abc block`() {
        assertEquals(
            listOf(TokenType.CHORD to "[C]"),
            spans("{start_of_abc}\n[CEG]\n{end_of_verse}\n[C]").filter { it.first == TokenType.CHORD },
        )
    }

    @Test
    fun `directive without a value is all name`() {
        assertEquals(listOf(TokenType.DIRECTIVE_NAME to "{start_of_chorus}"), spans("{start_of_chorus}"))
    }

    @Test
    fun `directive with an empty value is all name`() {
        // There is no value text to colour differently yet, so the whole thing reads as one directive.
        assertEquals(listOf(TokenType.DIRECTIVE_NAME to "{key: }"), spans("{key: }"))
    }

    @Test
    fun `chords and annotations are told apart`() {
        assertEquals(
            listOf(TokenType.CHORD to "[Am]", TokenType.ANNOTATION to "[*softly]", TokenType.CHORD to "[G/B]"),
            spans("[Am]word [*softly] more [G/B]end"),
        )
    }

    @Test
    fun `an annotation is an annotation whatever the spaces inside its brackets`() {
        assertEquals(
            listOf(TokenType.CHORD to "[Am]", TokenType.ANNOTATION to "[ *softly]", TokenType.ANNOTATION to "[*a ]"),
            spans("[Am]word [ *softly] more [*a ] end"),
        )
    }

    @Test
    fun `the marks of a chord row are annotations and the words of a sung line are not`() {
        assertEquals(
            listOf(TokenType.CHORD to "[G]", TokenType.ANNOTATION to "|", TokenType.CHORD to "[C]", TokenType.ANNOTATION to "x4"),
            spans("[G] | [C] x4"),
        )
        assertEquals(listOf(TokenType.CHORD to "[D]", TokenType.ANNOTATION to "x4"), spans("[D]x4"))
        assertEquals(listOf(TokenType.CHORD to "[G]", TokenType.ANNOTATION to "x4"), spans("[G] <i>x4</i>"))
        assertEquals(listOf(TokenType.CHORD to "[G]", TokenType.CHORD to "[C]"), spans("[G]Row [C]row x2"))
        assertEquals(listOf(TokenType.CHORD to "[G]", TokenType.CHORD to "[C]"), spans("[G]x[C]4"))
        assertEquals(emptyList(), spans("x4"))
    }

    @Test
    fun `the beat dots and bar line and count of a dotted chord row are annotations`() {
        val dots = List(3) { TokenType.ANNOTATION to "." }

        assertEquals(
            listOf(TokenType.CHORD to "[G]") + dots + listOf(TokenType.ANNOTATION to "|", TokenType.CHORD to "[C]") + dots +
                listOf(TokenType.ANNOTATION to "x2"),
            spans("[G] . . . | [C] . . . x2"),
        )
    }

    @Test
    fun `an empty bracket is not a chord`() {
        assertEquals(listOf(TokenType.CHORD to "[Am]"), spans("[] [ ] [Am]"))
    }

    @Test
    fun `a chord with spaces inside its brackets is still a chord`() {
        assertEquals(listOf(TokenType.CHORD to "[ Am ]"), spans("[ Am ]word"))
    }

    @Test
    fun `the highlighter and the parser agree about every bracket of a line`() {
        listOf("[Am]a [ *x]b [] c [ G/B ]d", "[*a ] [  *N.C.] la", "[ ] [C]", "no brackets").forEach { line ->
            val highlighted = ChordProHighlighter.tokenize(line).map { it.type == TokenType.ANNOTATION }
            val parsed = ChordProParser.parse(line).blocks
                .filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
                .filterIsInstance<ChordProLine.Lyrics>().flatMap { it.chords }
                .map { it.isAnnotation }

            assertEquals(parsed, highlighted, line)
        }
    }

    @Test
    fun `hash lines are comments - wherever they are indented to`() {
        assertEquals(listOf(TokenType.COMMENT to "  # not sung [Am]"), spans("  # not sung [Am]"))
    }

    @Test
    fun `brackets inside a tab are left alone`() {
        val text = "{start_of_tab}\ne|--[3]--|\n{end_of_tab}\n[Am]after"
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_tab}",
                TokenType.DIRECTIVE_NAME to "{end_of_tab}",
                TokenType.CHORD to "[Am]",
            ),
            spans(text),
        )
    }

    @Test
    fun `the brackets above a staff are chords`() {
        val text = "{start_of_tab}\n[Am]      [C]\ne|--0--1--|\n{end_of_tab}"
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_tab}",
                TokenType.CHORD to "[Am]",
                TokenType.CHORD to "[C]",
                TokenType.DIRECTIVE_NAME to "{end_of_tab}",
            ),
            spans(text),
        )
    }

    @Test
    fun `the chord cells of a grid are chords and its bars and beats and count are marks and its margin is plain`() {
        val text = "{start_of_grid}\nA |: Am . C~G | / % :| x2\n{end_of_grid}\nAm"
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_grid}",
                TokenType.ANNOTATION to "|:",
                TokenType.CHORD to "Am",
                TokenType.ANNOTATION to ".",
                TokenType.CHORD to "C",
                TokenType.ANNOTATION to "~",
                TokenType.CHORD to "G",
                TokenType.ANNOTATION to "|",
                TokenType.ANNOTATION to "/",
                TokenType.ANNOTATION to "%",
                TokenType.ANNOTATION to ":|",
                TokenType.ANNOTATION to "x2",
                TokenType.DIRECTIVE_NAME to "{end_of_grid}",
            ),
            spans(text),
        )
    }

    @Test
    fun `a grid’s voltas and strokes are read and text after its last bar that is no count stays plain`() {
        val text = "{sog}\n| G |1 C :|2 D | fast x2\n|S d~u . |\n{eog}"
        assertEquals(
            listOf(
                TokenType.ANNOTATION to "|",
                TokenType.CHORD to "G",
                TokenType.ANNOTATION to "|1",
                TokenType.CHORD to "C",
                TokenType.ANNOTATION to ":|2",
                TokenType.CHORD to "D",
                TokenType.ANNOTATION to "|",
                TokenType.ANNOTATION to "|S",
                TokenType.CHORD to "d~u",
                TokenType.ANNOTATION to ".",
                TokenType.ANNOTATION to "|",
            ),
            spans(text).filter { it.first != TokenType.DIRECTIVE_NAME },
        )
    }

    @Test
    fun `a style’s name is told apart wherever a line names one`() {
        fun styleNames(text: String) = spans(text).filter { it.first == TokenType.STYLE_NAME }.map { it.second }
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{x_campfire_style:", TokenType.DIRECTIVE_VALUE to " ", TokenType.STYLE_NAME to "Riff", TokenType.DIRECTIVE_NAME to "}"),
            spans("{x_campfire_style: Riff}"),
        )
        assertEquals(listOf("Driving rock"), styleNames("{start_of_abc}\n{x_campfire_style: Driving rock}\n{end_of_abc}"))
        assertEquals(listOf("Riff"), styleNames("{x_campfire_start_of_style: label=\"Riff\" time=\"4/4\"}"))
        assertEquals(listOf("Riff"), styleNames("{x_campfire_start_of_style: time=\"4/4\" label=Riff}"))
        assertEquals(listOf("6=8 feel"), styleNames("{x_campfire_start_of_style: 6=8 feel}"))
        assertEquals(listOf("Funk"), styleNames("{start_of_grid: label=\"Chorus\"}\n{x_campfire_style: Funk}"))
        assertEquals(listOf("folk"), styleNames("{x_campfire_over: label=\"Chorus\" times=\"2\"}\n{x_campfire_style: folk}"))
    }

    @Test
    fun `a tab’s play line is a directive inside a tab and marked anywhere else`() {
        val line = "{x_campfire_tab: play=\"true\"}"
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{x_campfire_tab:", TokenType.DIRECTIVE_VALUE to " play=\"true\"", TokenType.DIRECTIVE_NAME to "}"),
            spans("{start_of_tab}\n$line\ne|-0-|\n{end_of_tab}").drop(1).take(3),
        )
        assertEquals(listOf(TokenType.INVALID to line), spans(line))
        assertEquals(listOf(TokenType.INVALID to line), spans("{start_of_verse}\n$line\n{end_of_verse}").filter { it.first == TokenType.INVALID })
    }

    @Test
    fun `the name of a section or a grid is never a style’s`() {
        listOf(
            "{x_campfire_over: Riff}",
            "{x_campfire_over: label=\"Riff\"}",
            "{start_of_grid: Riff}",
            "{start_of_verse: backing=\"Riff\"}",
            "{start_of_grid: x_campfire_backing=\"Riff\"}",
            "{x_campfire_over: label=\"Verse\" backing=\"Riff\"}",
            "{x_campfire_backing: Riff}",
            "{meta: x_campfire_style Riff}",
            "{x_campfire_style}",
            "{meta: composer Riff}",
        ).forEach { text -> assertFalse(spans(text).any { it.first == TokenType.STYLE_NAME }, text) }
    }

    @Test
    fun `a backing track is read as its name and instrument and steps`() {
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{x_campfire_track:",
                TokenType.DIRECTIVE_VALUE to "rhythm",
                TokenType.DIRECTIVE_NAME to "guitar:",
                TokenType.CHORD to "x",
                TokenType.ANNOTATION to ".",
                TokenType.ANNOTATION to "-",
                TokenType.ANNOTATION to "|",
                TokenType.CHORD to "R",
                TokenType.DIRECTIVE_VALUE to "q",
                TokenType.CHORD to "~",
                TokenType.DIRECTIVE_NAME to "}",
            ),
            spans("{x_campfire_track: rhythm guitar: x . -|R q ~}"),
        )
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{x_campfire_track:",
                TokenType.DIRECTIVE_NAME to "pad:",
                TokenType.CHORD to "Strum",
                TokenType.DIRECTIVE_NAME to "}",
            ),
            spans("{x_campfire_track: pad: Strum}"),
        )
    }

    @Test
    fun `a backing line that is no track is a plain value`() {
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME to "{x_campfire_track:", TokenType.DIRECTIVE_VALUE to " # kick: x", TokenType.DIRECTIVE_NAME to "}"),
            spans("{x_campfire_track: # kick: x}"),
        )
    }

    @Test
    fun `the first and last cells of a grid row without outer bar lines are chords`() {
        val text = "{start_of_intro}\n{start_of_grid}\nG    |    D    |    Em    |    C\n{end_of_grid}\n{end_of_intro}"
        assertEquals(
            listOf("G", "D", "Em", "C"),
            ChordProHighlighter.tokenize(text).filter { it.type == TokenType.CHORD }.map { text.substring(it.start, it.end) },
        )
    }

    @Test
    fun `the chord cells of an indented grid line are found where they are written`() {
        val text = "{sog}\n  | Am  . |\n{eog}"
        val chord = ChordProHighlighter.tokenize(text).single { it.type == TokenType.CHORD }
        assertEquals("Am", text.substring(chord.start, chord.end))
        assertEquals(text.indexOf("Am"), chord.start)
    }

    @Test
    fun `a delegate block’s braces and hash lines are not tokens`() {
        val text = "{start_of_ly}\n{ c d e }\n#(x)\n{end_of_ly}"
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_ly}",
                TokenType.DIRECTIVE_NAME to "{end_of_ly}",
            ),
            spans(text),
        )
    }

    @Test
    fun `offsets are absolute across lines`() {
        val text = "one\n[Am]two"
        assertEquals(listOf(ChordProHighlighter.Token(TokenType.CHORD, 4, 8)), ChordProHighlighter.tokenize(text))
    }

    @Test
    fun `an unfinished line still highlights what it has`() {
        // Whatever is being typed has to look like what it is becoming, so a missing brace is not a reason to stop.
        assertEquals(listOf(TokenType.CHORD to "[Am]"), spans("{title: half typed\n[Am]word"))
    }

    @Test
    fun `windows line endings do not shift the offsets`() {
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{title:",
                TokenType.DIRECTIVE_VALUE to " Song",
                TokenType.DIRECTIVE_NAME to "}",
                TokenType.CHORD to "[Am]",
            ),
            spans("{title: Song}\r\n[Am]word"),
        )
    }

    @Test
    fun `old Mac line endings do not hide the directives`() {
        assertEquals(spans("{title: A}\n{c: x}\n[C]hello"), spans("{title: A}\r{c: x}\r[C]hello"))
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{title:",
                TokenType.DIRECTIVE_VALUE to " A",
                TokenType.DIRECTIVE_NAME to "}",
                TokenType.DIRECTIVE_NAME to "{c:",
                TokenType.DIRECTIVE_VALUE to " x",
                TokenType.DIRECTIVE_NAME to "}",
                TokenType.CHORD to "[C]",
            ),
            spans("{title: A}\r{c: x}\r[C]hello"),
        )
    }

    @Test
    fun `brackets inside a tab of a CR-only file are left alone`() {
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{start_of_tab}",
                TokenType.DIRECTIVE_NAME to "{end_of_tab}",
                TokenType.CHORD to "[Am]",
            ),
            spans("{start_of_tab}\re|--[3]--|\r{end_of_tab}\r[Am]after"),
        )
    }

    @Test
    fun `a file mixing its line endings is highlighted line by line`() {
        assertEquals(
            listOf(
                TokenType.DIRECTIVE_NAME to "{title:",
                TokenType.DIRECTIVE_VALUE to " A",
                TokenType.DIRECTIVE_NAME to "}",
                TokenType.DIRECTIVE_NAME to "{c:",
                TokenType.DIRECTIVE_VALUE to " x",
                TokenType.DIRECTIVE_NAME to "}",
                TokenType.CHORD to "[C]",
            ),
            spans("{title: A}\r\n{c: x}\r[C]la\nlo"),
        )
    }

    @Test
    fun `a directive whose value cannot be read is marked whole`() {
        listOf(
            "{time: 5/7}",
            "  {meta: time three four}",
            "{tempo: fast}",
            "{capo: second}",
            "{capo: -1}",
            "{duration: about 4 min}",
            "{transpose: up}",
            "{key: S}",
            "{key: capo 2}",
            "{meta: key xyz}",
            "{meta: cover not an address}",
            "{meta: link ftp://example.com}",
            "{language: und}",
            "{chordcolour: not a colour}",
            "{textcolour: #12345}",
            "{image: center}",
            "{image: src= width=50}",
        ).forEach { line ->
            assertEquals(listOf(TokenType.INVALID to line), spans(line), line)
        }
    }

    @Test
    fun `a directive whose value can be read is not marked`() {
        listOf(
            "{time: 6/8}",
            "{time: C|}",
            "{meta: time 3/4}",
            "{tempo: ♩ = 96}",
            "{capo: 2}",
            "{duration: 4:28}",
            "{key: F#m}",
            "{key: a}",
            "{key: Bb-Dur}",
            "{key: Dm (capo 2)}",
            "{key: a-moll}",
            "{key: Esz-dúr}",
            "{key: D dorian}",
            "{key: fisz-moll}",
            "{key: H}",
            "{key: Sol mayor}",
            "{key: (G)}",
            "{transpose: -3f}",
            "{transpose}",
            "{time}",
            "{key: }",
            "{meta: lang}",
            "{meta: cover https://example.com/cover.jpg}",
            "{meta: link https://example.com Lesson}",
            "{language: en-US}",
            "{title: 5/7}",
            "{unknown: whatever}",
            "{chordcolour: #FF0000}",
            "{chordcolour: Dark Red}",
            "{textcolour: foreground}",
            "{textcolour: }",
            "{image: photo.jpg}",
            "{image: src=a.png id=logo}",
            "{image: id=logo scale=50%}",
            "{image-piano: photo.jpg}",
        ).forEach { line ->
            assertEquals(false, spans(line).any { it.first == TokenType.INVALID }, line)
        }
    }

    @Test
    fun `a directive inside an environment handed to another program is not marked`() {
        assertEquals(
            false,
            spans("{start_of_abc}\n{time: whatever}\n{end_of_abc}").any { it.first == TokenType.INVALID },
        )
    }

    @Test
    fun `a second line of what a song only says once is marked whole`() {
        val duplicates = { text: String -> spans(text).filter { it.first == TokenType.DUPLICATE }.map { it.second } }
        assertEquals(listOf("{t: B}"), duplicates("{title: A}\n{artist: X}\n{t: B}"))
        assertEquals(listOf("{year: 1999}", "  {meta: year 2000}"), duplicates("{year: 1998}\n{year: 1999}\n  {meta: year 2000}"))
        assertEquals(listOf("{key: G}"), duplicates("{key: }\n\nla\n{key: G}"))
        assertEquals(emptyList(), duplicates("{key: }\n{key: G}\n\nla"))
        assertEquals(listOf("{key: G}"), duplicates("{key: S}\n{key: G}\n\nla"))
        assertEquals(listOf("{title: }"), duplicates("{title: }\n{title: A}\n{title: }"))
        assertEquals(listOf("{meta: cover https://b.com/b.jpg}"), duplicates("{meta: cover https://a.com/a.jpg}\n{meta: cover https://b.com/b.jpg}"))
    }

    @Test
    fun `what a song may say again is not marked as a second line`() {
        listOf(
            "{tag: A}\n{tag: B}\n{meta: tag C}",
            "{meta: language en}\n{language: hu}",
            "{meta: link https://a.com}\n{meta: link https://b.com}",
            "{meta: attachment a.pdf}\n{meta: attachment b.mp3}",
            "{tempo: 90}\n{time: 3/4}\nla\n{tempo: 120}\n{time: 4/4}",
            "{define: C base-fret 1 frets x 3 2 0 1 0}\n{define: C base-fret 1 frets x 3 2 0 1 0}",
            "{title: A}\n{start_of_abc}\n{title: B}\n{end_of_abc}",
        ).forEach { text ->
            assertEquals(false, spans(text).any { it.first == TokenType.DUPLICATE }, text)
        }
    }

    @Test
    fun `an unreadable line leaves its kind free for the next one`() {
        assertEquals(
            listOf(TokenType.INVALID to "{capo: second}", TokenType.DIRECTIVE_NAME to "{capo:", TokenType.DIRECTIVE_VALUE to " 2", TokenType.DIRECTIVE_NAME to "}"),
            spans("{capo: second}\n{capo: 2}"),
        )
    }

    @Test
    fun `empty text has nothing to highlight`() {
        assertEquals(emptyList(), ChordProHighlighter.tokenize(""))
    }

    /**
     * Every spelling the parser reads for each metadata kind, as the only line of a song: `{meta: name value}` for all of
     * them, and the standalone directive under the long name and every short one for all but the cover, the link, and
     * the attachment, which are only ever read as `{meta}` items. The language's short name is a `{meta}` key as well.
     */
    private val metadataSpellings = MetadataKind.entries.associate { kind ->
        val names = listOf(kind.longName) + kind.aliases
        val standalone = if (kind == MetadataKind.COVER || kind == MetadataKind.LINK || kind == MetadataKind.ATTACHMENT) emptyList() else names
        val meta = if (kind == MetadataKind.LANGUAGE) names else listOf(kind.longName)
        kind.longName to standalone.map { name -> { value: String -> "{$name: $value}" } } +
            meta.map { name -> { value: String -> "{meta: $name $value}" } }
    }

    private val metadataValues = listOf(
        "", "fast", "-1", "3/5", "1:2:3", "abc", "120", "3/4", "2", "3:30", "en", "https://example.com/cover.jpg",
    )

    /** What the song comes out with for [kind], read the way the app reads it, or null where it says nothing usable. */
    private fun ChordProMetadata.readValue(kind: String): Any? = when (kind) {
        "title" -> title
        "subtitle" -> subtitle
        "artist" -> artist
        "composer" -> composer
        "lyricist" -> lyricist
        "arranger" -> arranger
        "sorttitle" -> sortTitle
        "sortartist" -> sortArtist
        "copyright" -> copyright
        "album" -> album
        "year" -> year
        // The parser keeps any key, but one that names none is as good as missing to the stepper that shows it.
        "key" -> key?.takeIf(ChordProTransposer::isKey)
        "capo" -> capo
        "tempo" -> ChordProTempo.parse(tempo)
        "time" -> ChordProTime.parse(time)
        "duration" -> ChordProDuration.parse(duration)
        "tag" -> tags.firstOrNull()
        "language" -> languages.firstOrNull()
        "cover" -> coverArt
        "link" -> links.firstOrNull()
        "attachment" -> attachments.firstOrNull()
        else -> error("Unknown kind $kind")
    }?.takeIf { it.toString().isNotEmpty() }

    @Test
    fun `a metadata line is marked unreadable exactly where the song comes out without what it says`() {
        metadataSpellings.forEach { (kind, spellings) ->
            spellings.forEach { spelling ->
                metadataValues.forEach { value ->
                    val line = spelling(value)
                    val isInvalid = ChordProHighlighter.tokenize(line).any { it.type == TokenType.INVALID }
                    val isDropped = value.isNotEmpty() && ChordProParser.parse(line).metadata.readValue(kind) == null
                    assertEquals(isDropped, isInvalid, "$kind: $line")
                }
            }
        }
    }

    @Test
    fun `a standalone cover or link directive is read by neither the parser nor the highlighter`() {
        listOf("{cover: https://example.com/cover.jpg}", "{link: https://example.com}", "{cover: abc}", "{link: abc}").forEach { line ->
            assertFalse(ChordProHighlighter.tokenize(line).any { it.type == TokenType.INVALID }, line)
            val metadata = ChordProParser.parse(line).metadata
            assertNull(metadata.coverArt, line)
            assertEquals(emptyList(), metadata.links, line)
        }
    }

    @Test
    fun `a directive for some players is highlighted as the directive it is written on`() {
        mapOf(
            "{comment-guitar: Intro [G] softly}" to "{comment: Intro [G] softly}",
            "{comment-guitar!: Intro [G] softly}" to "{comment: Intro [G] softly}",
            "{capo-ukulele: 2}" to "{capo: 2}",
            "{capo-ukulele: second}" to "{capo: second}",
            "{key-guitar: xyz}" to "{key: xyz}",
            "{chordcolor-guitar: red}" to "{chordcolour: red}",
            "{image-piano: center}" to "{image: center}",
            "{start_of_verse-guitar: [Am] Intro}" to "{start_of_verse: [Am] Intro}",
        ).forEach { (conditional, plain) ->
            assertEquals(spans(plain).map { it.first }, spans(conditional).map { it.first }, conditional)
        }
        assertEquals(listOf(TokenType.INVALID to "{key-guitar: xyz}"), spans("{key-guitar: xyz}"))
    }

    @Test
    fun `a directive for some players neither says a field once nor is read past`() {
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME, TokenType.DIRECTIVE_VALUE, TokenType.DIRECTIVE_NAME),
            spans("{title: Song}\n{title-guitar: Other}").drop(3).map { it.first },
        )
        assertEquals(
            listOf(TokenType.DIRECTIVE_NAME, TokenType.DIRECTIVE_VALUE, TokenType.DIRECTIVE_NAME),
            spans("{title-guitar: Other}\n{title: Song}").drop(3).map { it.first },
        )
    }

    @Test
    fun `a directive for some players is highlighted incrementally as a whole reading finds it`() {
        assertIncremental("{title: Song}\n{comment: [G] x}\n", "{title: Song}\n{comment-guitar: [G] x}\n")
        assertIncremental("{title: Song}\n{comment-guitar: [G] x}\n", "{title: Song}\n{comment-guitar!: [G] x}\n")
    }

    /** Highlights [old], then [new] from it, and checks that the result is what a reading of [new] alone finds. */
    private fun assertIncremental(old: String, new: String) {
        val highlighting = ChordProHighlighter.highlight(new, ChordProHighlighter.highlight(old))
        assertEquals(new, highlighting.text)
        assertEquals(ChordProHighlighter.tokenize(new), highlighting.tokens, "from \"$old\" to \"$new\"")
    }

    private val longSong = buildString {
        append("{title: Long}\n{artist: Someone}\n{key: Am}\n\n")
        repeat(4) { verse ->
            append("{start_of_verse: Verse ${verse + 1}}\n[Am]There is a [C]house\n{comment: softly [G]}\n{end_of_verse}\n\n")
            append("{start_of_chorus}\n[C]Oh mother [G]tell\n{end_of_chorus}\n\n")
        }
        append("{start_of_tab}\ne|--[C]--|\n[C]  [G]\nAm  G\n{end_of_tab}\n{start_of_grid}\n| C . G . |\n{end_of_grid}\n")
        append("{start_of_abc}\nX:1\n{title: Tune}\n# not a comment\n\"Am\"A \"G\"B|\n%%begintext\n\"C\"\n%%endtext\n\"D\"d\n{end_of_abc}\n[F]End\n")
    }

    @Test
    fun `an edit inside a directive is highlighted as a full reading would`() {
        assertIncremental(longSong, longSong.replace("{artist: Someone}", "{artist: Someone Else}"))
        assertIncremental(longSong, longSong.replace("{comment: softly [G]}", "{comment: softly [G"))
        assertIncremental("{title: A}\n{time: 3/4}\n[C]la", "{title: A}\n{time: 3/}\n[C]la")
    }

    @Test
    fun `an edit that opens or closes an environment is read on into the lines it changes`() {
        assertIncremental(longSong, longSong.replace("{start_of_tab}", "{start_of_ta}"))
        assertIncremental(longSong, longSong.replaceFirst("{start_of_chorus}", "{start_of_chorus"))
        assertIncremental(longSong, longSong.replace("{end_of_grid}", ""))
        assertIncremental(longSong, longSong.replace("{start_of_abc}", "{start_of_abd}"))
        assertIncremental(longSong, longSong.replace("{end_of_abc}", "{end_of_ab}"))
        assertIncremental(longSong, longSong.replace("X:1", "X:[C]1"))
        assertIncremental(longSong, longSong.replace("%%begintext", "%%begintex"))
        assertIncremental(longSong, longSong.replace("%%endtext", "%%endtex"))
        assertIncremental(longSong.replace("%%endtext", "%%endtex"), longSong)
        val countedSong = longSong.replace("Am  G\n{end_of_tab}", "Am  G\n1 & 2 & 3 & 4 &\n{end_of_tab}")
        assertIncremental(countedSong, countedSong.replace("1 & 2 & 3 & 4 &", "1 & 2 & G & 4 &"))
        assertIncremental(countedSong.replace("1 & 2 & 3 & 4 &", "1 & 2 & G & 4 &"), countedSong)
    }

    @Test
    fun `deleting the first of a once-only directive makes the next one the one read`() {
        val song = "{title: First}\n{title: Second}\n{artist: A}\n\n[C]Line\n{title: Third}\n[G]Line"
        assertIncremental(song, song.replace("{title: First}\n", ""))
        assertIncremental(song, song.replace("{title: First}", "{title: }"))
        assertIncremental(song.replace("{title: First}\n", ""), song)
    }

    @Test
    fun `an edit that moves the start of the body is read on past it`() {
        // The empty key in the header makes the key in the body a second one, until it is the header's too.
        val song = "{key}\nla\n{key: D}\n[C]Line\n{key: E}\n[G]Line"
        assertIncremental(song, song.replace("la\n", ""))
        assertIncremental(song.replace("la\n", ""), song)
        assertIncremental(song, song.replace("la", "{tempo: 90}"))
        assertIncremental("{title: T}\nla\n{key: G}\n{key: D}\n[C]x", "{title: T}\n{key: C}\n{key: G}\n{key: D}\n[C]x")
    }

    @Test
    fun `an edit between a carriage return and its line feed splits or joins the lines`() {
        val song = "{title: A}\r\n{title: B}\r\n[C]la\r\n"
        assertIncremental(song, song.replaceFirst("\r\n", "\rx\n"))
        assertIncremental(song, song.replaceFirst("\r\n", "\r"))
        assertIncremental(song.replaceFirst("\r\n", "\r"), song)
        assertIncremental(song, song.replaceFirst("\r\n", "\r\n\n"))
        assertIncremental("a\rb", "a\r\nb")
    }

    @Test
    fun `typing and deleting a song one character at a time keeps every highlighting whole`() {
        var highlighting = ChordProHighlighter.highlight("")
        for (end in 1..longSong.length) {
            val text = longSong.substring(0, end)
            highlighting = ChordProHighlighter.highlight(text, highlighting)
            assertEquals(ChordProHighlighter.tokenize(text), highlighting.tokens, "typed up to $end")
        }
        for (start in 1..longSong.length) {
            val text = longSong.substring(start)
            highlighting = ChordProHighlighter.highlight(text, highlighting)
            assertEquals(ChordProHighlighter.tokenize(text), highlighting.tokens, "deleted up to $start")
        }
    }

    @Test
    fun `a character typed or deleted anywhere in a song is highlighted as a full reading would`() {
        val base = ChordProHighlighter.highlight(longSong)
        for (index in 0..longSong.length) {
            listOf("{", "}", "\n", "#", "x").forEach { typed ->
                val text = longSong.substring(0, index) + typed + longSong.substring(index)
                assertEquals(ChordProHighlighter.tokenize(text), ChordProHighlighter.highlight(text, base).tokens, "\"$typed\" typed at $index")
            }
            if (index < longSong.length) {
                val text = longSong.removeRange(index, index + 1)
                assertEquals(ChordProHighlighter.tokenize(text), ChordProHighlighter.highlight(text, base).tokens, "deleted at $index")
            }
        }
    }

    @Test
    fun `the same text is answered with the same highlighting`() {
        val highlighting = ChordProHighlighter.highlight(longSong)
        assertSame(highlighting, ChordProHighlighter.highlight(longSong, highlighting))
    }

    @Test
    fun `a key after a title written over several lines is the header’s`() {
        val text = "{title: A long \\\n   title}\n{key: }\n[C]la\n{key: D}\n[D]la"

        // The song starts in the header's key, empty or not, so the line in the body says it again.
        assertEquals(listOf("{key: D}"), spans(text).filter { it.first == TokenType.DUPLICATE }.map { it.second })
        assertIncremental(text.replace("\\", ""), text)
        assertIncremental(text, text.replace("\\", ""))
    }
}
