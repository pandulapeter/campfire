/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.notation.abcTune
import com.pandulapeter.campfire.presentation.ui.notation.abcTunesOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.runSlotCount
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT

class RenderSectionsTest {

    private val labels = DefaultSectionLabels(
        verse = "Versszak",
        chorus = "Refrén",
        bridge = "Átkötés",
        tab = "Tab",
        grid = "Rács",
        intro = "Bevezető",
        preChorus = "Pre-refrén",
        solo = "Szóló",
        outro = "Levezetés",
        abc = "ABC-kotta",
        lilyPond = "LilyPond",
        svg = "SVG",
    )

    /**
     * Each section as the comments and key changes it holds, or as its own text where it is one of those between sections.
     *
     * @param isTransposed Whether the song's own `{transpose}` directives are applied, as they are on the page.
     */
    private fun shape(
        text: String,
        shouldShowChords: Boolean = true,
        isTransposed: Boolean = false,
        showsTiming: Boolean = true,
        imageSizes: Map<String, SongImageSize> = emptyMap(),
    ) = prepareSongLyrics(
        song = ChordProParser.parse(text).let { if (isTransposed) ChordProTransposer.transpose(it, 0) else it },
        shouldShowChords = shouldShowChords,
        labels = labels,
        showsTiming = showsTiming,
        imageSizes = imageSizes,
    ).sections.map { section ->
        when (section) {
            is RenderSection.Comment -> "comment ${section.text}"
            is RenderSection.KeyChange -> "key ${section.key}"
            is RenderSection.Timing -> "timing ${section.tempo} ${section.time}"
            is RenderSection.Lines -> "${section.header}: " + section.parts.joinToString { part ->
                when (part) {
                    is RenderSection.Comment -> part.text
                    is RenderSection.KeyChange -> "key ${part.key}"
                    is SectionPart.Lines -> "lines"
                }
            }
            is RenderSection.Chords -> "chords"
            is RenderSection.Image -> "image ${section.image.src} ${section.size}"
            is RenderSection.BackingOffer -> "backing offer"
        }
    }

    @Test
    fun `a picture between sections is a unit of its own - sized as it was read`() {
        val sizes = mapOf("a.jpg" to SongImageSize.Known(400, 300), "gone.jpg" to SongImageSize.Missing)
        assertEquals(
            listOf("Versszak: lines", "image a.jpg Known(width=400, height=300)", "image gone.jpg Missing", "image unread.jpg null", "Refrén: lines"),
            shape("{sov}\nOne\n{eov}\n{image: src=a.jpg}\n{image: gone.jpg}\n{image: src=unread.jpg}\n{soc}\nTwo\n{eoc}", imageSizes = sizes),
        )
    }

    @Test
    fun `a picture inside a section cuts it - the rest headed by its toggle alone`() {
        assertEquals(listOf("Versszak: lines", "image a.jpg null", ": lines"), shape("{sov}\nOne\n{image: a.jpg}\nTwo\n{eov}"))
    }

    @Test
    fun `a song that is only a picture - lyrics only too - keeps it`() {
        assertEquals(listOf("image chart.png null"), shape("{title: Chart}\n{image: chart.png}", shouldShowChords = false))
    }

    @Test
    fun `the diagrams a chord directive asks for stand where it does - side by side - in the shapes of the song`() {
        val song = ChordProParser.parse("{sov}\n[G]One [Am]two\n{chord: [Am]}\n{chord: C}\n[G]Three\n{eov}\n{chord: what}")
        val tuning = ChordTuning.standard(ChordInstrument.GUITAR)
        val model = prepareSongLyrics(song = song, shouldShowChords = true, labels = labels, chordTuning = tuning)
        assertEquals(3, model.sections.size)
        val cells = chordCellsOf(model.chords, tuning, emptyMap())
        val diagrams = withPlacedDiagrams(model.sections, cells)[1] as RenderSection.Chords
        assertEquals(listOf("Am", "C"), diagrams.cells.map { it.name })
        assertTrue(prepareSongLyrics(song = song, shouldShowChords = false, labels = labels, chordTuning = tuning).sections.none { it is RenderSection.Chords })
        assertTrue(prepareSongLyrics(song = song, shouldShowChords = true, labels = labels).sections.none { it is RenderSection.Chords })
    }

    private fun linesOf(text: String, shouldShowChords: Boolean = true, showsTiming: Boolean = true, chordTuning: ChordTuning? = null) = prepareSongLyrics(
        song = ChordProParser.parse(text),
        shouldShowChords = shouldShowChords,
        labels = labels,
        showsTiming = showsTiming,
        chordTuning = chordTuning,
    ).sections.filterIsInstance<RenderSection.Lines>()

    @Test
    fun `a chorus with a chord diagram in it is one card where the diagram draws nothing`() {
        val text = "{soc}\n[Am]Line one\n{chord: Am}\n[G]Line two\n{eoc}"
        listOf(linesOf(text, shouldShowChords = false), linesOf(text)).forEach { sections ->
            val lines = (sections.single().parts.single() as SectionPart.Lines).lines
            assertEquals(listOf("Line one", "Line two"), lines.map { (it as ChordProLine.Lyrics).text })
        }
    }

    @Test
    fun `a section a drawn diagram cuts keeps the fold keys of the sections after it`() {
        val text = "{soc}\n[Am]One\n{chord: Am}\n[G]Two\n{eoc}\n{soc}\n[G]Three\n{eoc}"
        assertEquals(listOf("chorus#1", "chorus#1~1", "chorus#2"), linesOf(text, chordTuning = ChordTuning.GUITAR).map { it.foldKey })
        assertEquals(listOf("chorus#1", "chorus#2"), linesOf(text).map { it.foldKey })
    }

    @Test
    fun `a part after a tempo change keeps its key whether a diagram before it draws or not`() {
        val text = "{tempo: 120}\n{soc}\n[G]One\n{chord: Am}\n[G]Two\n{tempo: 90}\n[G]Three\n{eoc}"
        assertEquals(listOf("chorus#1", "chorus#1~1", "chorus#1~2"), linesOf(text, chordTuning = ChordTuning.GUITAR).map { it.foldKey })
        assertEquals(listOf("chorus#1", "chorus#1~2"), linesOf(text).map { it.foldKey })
    }

    @Test
    fun `a song without diagrams keeps the keys of the parts after its tempo changes`() {
        val text = "{tempo: 120}\n{sov}\n[G]One\n{tempo: 90}\n[G]Two\n{tempo: 80}\n{image: a.jpg}\n[G]Three\n{eov}"
        assertEquals(listOf("verse#1", "verse#1~1"), linesOf(text, showsTiming = false).map { it.foldKey })
        assertEquals(listOf("verse#1", "verse#1~1", "verse#1~2"), linesOf(text).map { it.foldKey })
    }

    @Test
    fun `a recalled chorus with a diagram in it is one card`() {
        val sections = linesOf("{soc}\n[Am]One\n{chord: Am}\n[G]Two\n{eoc}\n{chorus}", chordTuning = ChordTuning.GUITAR)
        assertEquals(listOf("chorus#1", "chorus#1~1", "chorus#2"), sections.map { it.foldKey })
    }

    @Test
    fun `a diagram joined over leaves the places of the next diagram`() {
        val song = ChordProParser.parse("{sov}\n[G]One\n{chord: what}\n[Am]Two\n{eov}\n{chord: C}")
        val model = prepareSongLyrics(song = song, shouldShowChords = true, labels = labels, chordTuning = ChordTuning.GUITAR)
        val sections = withPlacedDiagrams(model.sections, chordCellsOf(model.chords, ChordTuning.GUITAR, emptyMap()))
        assertEquals(2, sections.size)
        assertEquals(listOf("C"), (sections.last() as RenderSection.Chords).cells.map { it.name })
    }

    @Test
    fun `a comment is shown without its markup - the formatting kept beside it - after the transposition moved its chords`() {
        val comment = prepareSongLyrics(
            song = ChordProTransposer.transpose(ChordProParser.parse("{c: <b>Slower</b> from [Am]here}"), 2),
            shouldShowChords = true,
            labels = labels,
            showsTiming = true,
        ).sections.filterIsInstance<RenderSection.Comment>().single()

        assertEquals("Slower from [Bm]here", comment.text)
        assertEquals(listOf(ChordProLine.Lyrics.Formatting(0, 6, ChordProLine.Lyrics.Formatting.Style.BOLD)), comment.formatting)
    }

    @Test
    fun `a timing change is a line of its own between two sections or where it cuts one`() {
        assertEquals(
            listOf("timing 120 4/4", "Versszak: lines", "timing 90 3/4", "Refrén: lines"),
            shape("{tempo: 120}\n{time: 4/4}\n{sov}\n[G]la\n{eov}\n{tempo: 90}\n{time: 3/4}\n{soc}\n[G]la\n{eoc}"),
        )
        assertEquals(
            listOf("timing 120 4/4", "Versszak: lines", "timing 90 4/4", ": lines"),
            shape("{tempo: 120}\n{sov}\n[G]la\n{tempo: 90}\n[G]la\n{eov}"),
        )
    }

    @Test
    fun `a timing change inside a chorus makes two cards`() {
        val model = prepareSongLyrics(ChordProParser.parse("{tempo: 120}\n{soc}\n[G]la\n{tempo: 90}\n[G]la\n{eoc}"), shouldShowChords = true, labels = labels)
        val cards = model.sections.filterIsInstance<RenderSection.Lines>()
        assertEquals(listOf(true, true), cards.map { it.isOnCard })
        assertEquals(listOf("chorus#1", "chorus#1~1"), cards.map { it.foldKey })
    }

    @Test
    fun `with the metronome off a timing change is joined over and the folds keep their keys`() {
        val text = "{tempo: 120}\n{sov}\n[G]la\n{tempo: 90}\n[G]la\n{eov}\n{sov}\n[G]la\n{eov}"
        assertEquals(listOf("Versszak: lines", "Versszak: lines"), shape(text, showsTiming = false))
        val foldKeys = { showsTiming: Boolean ->
            prepareSongLyrics(ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = showsTiming)
                .sections.filterIsInstance<RenderSection.Lines>().map { it.foldKey }
        }
        assertEquals(listOf("verse#1", "verse#2"), foldKeys(false))
        assertEquals(listOf("verse#1", "verse#1~1", "verse#2"), foldKeys(true))
    }

    @Test
    fun `a timing change with no line after it is dropped`() {
        assertEquals(listOf("Versszak: lines"), shape("{tempo: 120}\n{sov}\n[G]la\n{eov}\n{tempo: 90}"))
        assertEquals(
            listOf("timing 120 4/4", "Versszak: lines", "comment Note", "timing 80 4/4", "Versszak: lines"),
            shape("{tempo: 120}\n{sov}\n[G]la\n{eov}\n{tempo: 90}\n{comment_italic: Note}\n{tempo: 80}\n{sov}\n[G]la\n{eov}"),
        )
        assertEquals(
            listOf("timing 120 4/4", "Versszak: lines", "timing 90 4/4", "Tab: "),
            shape("{tempo: 120}\n{sov}\n[G]la\n{eov}\n{tempo: 90}\n{start_of_tab}\ne|--0--|\n{end_of_tab}", shouldShowChords = false),
        )
    }

    @Test
    fun `a key change is named where it stands - between two sections or inside one`() {
        assertEquals(
            listOf("Verse: lines, key A, lines", "key Bb", "Refrén: lines"),
            shape("{key: G}\n{sov: Verse}\n[G]la\n{transpose: 2}\n[G]la\n{eov}\n{transpose: 3}\n{soc}\n[G]la\n{eoc}", isTransposed = true),
        )
    }

    @Test
    fun `a key change before a recall names the key the chorus is repeated in`() {
        assertEquals(
            listOf("Refrén: lines", "key A", "Refrén: lines"),
            shape("{key: G}\n{soc}\n[G]la\n{eoc}\n{transpose: 2}\n{chorus}", isTransposed = true),
        )
    }

    @Test
    fun `a key change says nothing in a song that declares no key and nothing without the chords`() {
        assertEquals(listOf("Verse: lines"), shape("{sov: Verse}\n[G]la\n{transpose: 2}\n[G]la\n{eov}", isTransposed = true))
        assertEquals(
            listOf("Verse: lines"),
            shape("{key: G}\n{sov: Verse}\n[G]la\n{transpose: 2}\n[G]la\n{eov}", shouldShowChords = false, isTransposed = true),
        )
    }

    @Test
    fun `the comments written in a section fold with it and the ones between sections stand alone`() {
        assertEquals(
            listOf("comment before", "Verse: opens, lines, cuts, lines, ends", "comment after", "Refrén: lines"),
            shape("{c: before}\n{sov: Verse}\n{c: opens}\nla\n{c: cuts}\nla\n{c: ends}\n{eov}\n{c: after}\n{soc}\nla\n{eoc}"),
        )
    }

    @Test
    fun `a recalled chorus repeats the comments it opens and ends with`() {
        assertEquals(
            listOf("Refrén: softly, lines, x2", "Refrén: softly, lines, x2"),
            shape("{soc}\n{c: softly}\nla\n{c: x2}\n{eoc}\n\n{chorus}"),
        )
    }

    @Test
    fun `a numbered chorus recall that opens with a comment is headed by the chorus it repeats`() {
        val sections = prepareSongLyrics(
            song = ChordProParser.parse("{soc}\n{c: Softly}\na\n{eoc}\n{soc}\n{c: Loud}\nb\n{eoc}\n{chorus}"),
            shouldShowChords = true,
            labels = labels.copy(shouldNumberSections = true),
        ).sections.filterIsInstance<RenderSection.Lines>()

        assertEquals("Refrén 2", sections.last().header)
    }

    @Test
    fun `a recall of a chorus labelled with the kind’s bare name is numbered like it`() {
        val sections = prepareSongLyrics(
            song = ChordProParser.parse("{soc}\na\n{eoc}\n{soc: Refrén}\nb\n{eoc}\n{chorus}"),
            shouldShowChords = true,
            labels = labels.copy(shouldNumberSections = true),
        ).sections.filterIsInstance<RenderSection.Lines>()

        assertEquals("Refrén 2", sections.last().header)
    }

    @Test
    fun `a chorus recall that opens with a comment is headed and folded by the chorus label`() {
        val sections = prepareSongLyrics(
            song = ChordProParser.parse("{soc: Refrain}\n{c: x}\nla\n{eoc}\n\n{chorus}"),
            shouldShowChords = true,
            labels = labels,
        ).sections.filterIsInstance<RenderSection.Lines>()

        assertEquals(listOf("Refrain", "Refrain"), sections.map { it.header })
        assertTrue(sections.last().foldKey.startsWith("Refrain#"))
    }

    @Test
    fun `lyrics-only mode keeps the heading of chord rows with repeat marks and shows none of their lines`() {
        val text = "{sov: Intro}\n[G] [C] [D] x4\n[Am] | [F] | x2\n{eov}"

        assertEquals(listOf("Intro: lines"), shape(text))
        assertEquals(listOf("Intro: "), shape(text, shouldShowChords = false))
    }

    @Test
    fun `lyrics-only mode keeps a line that holds only a picture and counts it for a stroke`() {
        val text = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 40 12 -3\" down=\"3\" drop=\"900\"}\nAbove\n[G]\n[G]<img src=a.png/>\nUnder\n\n<img src=a.png/>"
        val sections = prepareSongLyrics(
            song = ChordProParser.parse(text),
            shouldShowChords = false,
            labels = labels,
            imageSizes = mapOf("a.png" to SongImageSize.Known(24, 24)),
        ).sections.filterIsInstance<RenderSection.Lines>()

        val lines = sections.map { section -> section.lines.filterIsInstance<ChordProLine.Lyrics>() }
        assertEquals(listOf(listOf(0, 1, 0), listOf(1)), lines.map { section -> section.map { it.pictures.size } })
        assertEquals(2, lines.first().first().marks.single().fall?.lines)
    }

    @Test
    fun `lyrics-only mode keeps the heading of a section that is only a tab or a grid`() {
        val text = "{sot: Solo}\ne|-0-|\n{eot}\n\n{start_of_grid: Bridge}\n| G . . . |\n{end_of_grid}\n\n{sov}\nla\n{eov}"

        assertEquals(listOf("Solo: ", "Bridge: ", "Versszak: lines"), shape(text, shouldShowChords = false))
    }

    @Test
    fun `lyrics-only mode hides the comments written in a tab or a grid with it`() {
        val text = "{sov: Solo}\nla\n{sot}\n{c: in tab}\ne|-0-|\n{eot}\n{c: after tab}\nla\n{eov}\n\n" +
            "{sot: Riff}\ne|-0-|\n{c: in riff}\n{eot}\n{c: after riff}"

        assertEquals(
            listOf("Solo: lines, in tab, lines, after tab, lines", "Riff: lines, in riff", "comment after riff"),
            shape(text),
        )
        assertEquals(
            listOf("Solo: lines, after tab, lines", "Riff: ", "comment after riff"),
            shape(text, shouldShowChords = false),
        )
    }

    @Test
    fun `an abc and a LilyPond or an SVG block is headed by its kind unless labelled and dropped whole in lyrics-only mode`() {
        val text = "{sov}\n[G]la\n{eov}\n\n{start_of_abc}\nX:1\nK:G\n|:GABc:|\n{end_of_abc}\n\n{start_of_ly: Melody}\nc4 d e\n{end_of_ly}\n\n" +
            "{start_of_svg}\n<svg/>\n{end_of_svg}\n\n{start_of_textblock}\nwords\n{end_of_textblock}"

        assertEquals(listOf("Versszak: lines", "ABC-kotta: lines", "Melody: lines", "SVG: lines", "Textblock: lines"), shape(text))
        assertEquals(listOf("Versszak: lines", "Textblock: lines"), shape(text, shouldShowChords = false))
    }

    @Test
    fun `a run carries the key change it stands after`() {
        val text = "{start_of_abc}\nX:1\nK:G\nGAB|\n{end_of_abc}\n{transpose: 1}\n{start_of_abc}\nX:2\nK:A\nABc|\n{end_of_abc}"

        assertEquals(listOf("X:1\nK:G\nGAB|" to 0, "X:2\nK:A\nABc|" to 1), abcRunsOf(text).map { it.text to it.offset })
    }

    @Test
    fun `a key change inside a recalled chorus moves no tune after the recall`() {
        val text = "{soc}\n[C]la\n{transpose: 2}\n[D]lo\n{eoc}\n{transpose: 0}\n{chorus}\n{start_of_abc}\nX:1\nK:G\nGAB|\n{end_of_abc}"

        val runs = abcRunsOf(text)
        assertEquals(listOf(0), runs.map { it.offset })
        // The screen finds a run's staff by the tune the renderings were made for, so the two walks must agree.
        assertTrue(abcTunesOf(ChordProParser.parse(text).blocks).containsAll(runs))
    }

    @Test
    fun `a single unnamed row of a grid among a section’s lines has no fold toggle of its own`() {
        val text = "{start_of_grid}\n| C . . . |\n{end_of_grid}\nI follow the Moskva\n" +
            "{start_of_grid}\n| Dm . . . |\n| G . . . |\n{end_of_grid}\nDown to Gorky Park\n" +
            "{start_of_grid: label=\"Turnaround\"}\n| C . . . |\n{end_of_grid}\nListening to the wind of change\n" +
            "{start_of_tab}\ne|--0--|\n{end_of_tab}\nAn August summer night"

        val runs = prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = true)
            .sections
            .filterIsInstance<RenderSection.Lines>()
            .flatMap { it.sectionItems }
            .filterIsInstance<SectionItem.RunSlot>()
            .distinctBy { it.runFoldKey }

        assertEquals(listOf(false, true, true, true), runs.map { it.isFoldable })
    }

    /** The ABC runs of the song [text], each as the tune its key change makes it. */
    @Test
    fun `a change of tempo laid out without its line is still in force from the section after it`() {
        val text = "{tempo: 120}\n{time: 4/4}\n{start_of_verse}\nOne\n{tempo: 60}\nTwo\n{end_of_verse}\n\n{time: 3/4}\n{start_of_chorus}\nThree\n{end_of_chorus}\n\n{tempo: 90}\n"
        val hidden = prepareSongLyrics(ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = false)
        val chorus = hidden.sections.indexOfLast { it is RenderSection.Lines }
        // The change inside the verse cuts no line of it, so it waits for the chorus, where the later one replaces it; the
        // last has no section to change.
        assertEquals(listOf(chorus to "60 4/4", chorus to "60 3/4"), hidden.joinedTimings.map { it.section to "${it.timing.tempo} ${it.timing.time}" })
        assertEquals(emptyList(), prepareSongLyrics(ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = true).joinedTimings)
    }

    private fun abcRunsOf(text: String) = prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = true)
        .sections
        .filterIsInstance<RenderSection.Lines>()
        .flatMap { it.sectionItems }
        .filterIsInstance<SectionItem.RunSlot>()
        .mapNotNull { it.tune }
        .distinct()

    private fun runSlotsOf(text: String) = prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = true, labels = labels, showsTiming = true)
        .sections
        .filterIsInstance<RenderSection.Lines>()
        .flatMap { it.sectionItems }
        .filterIsInstance<SectionItem.RunSlot>()

    @Test
    fun `every slot of a long tune carries the one tune it was built with`() {
        val notes = List(60) { "GABc dedc|" }.joinToString("\n")
        val slots = runSlotsOf("[C]la\n{transpose: 2}\n{start_of_abc}\nX:1\nK:G\n$notes\n{end_of_abc}")

        assertTrue(slots.size > 60)
        val tune = assertNotNull(slots.first().tune)
        slots.forEach { assertSame(tune, it.tune) }
        assertEquals(AbcTune(assertNotNull(slots.first().run.abcTune()), 2), tune)
    }

    @Test
    fun `the slots of a run that is no tune carry none`() {
        val slots = runSlotsOf("{start_of_tab}\ne|--0--|\nB|--1--|\n{end_of_tab}\n{start_of_grid}\n| C . . . |\n{end_of_grid}")

        assertTrue(slots.isNotEmpty())
        assertTrue(slots.all { it.tune == null })
    }

    @Test
    fun `a section the file leaves unnamed is still headed - a paragraph by its fold toggle alone`() {
        assertEquals(
            listOf("Versszak: lines", ": lines", "Tab: lines", "Refrén: lines"),
            shape("{sov}\nla\n{eov}\n\nloose\n\n{sot}\ne|-0-|\n{eot}\n\n{soc}\nla\n{eoc}"),
        )
    }

    @Test
    fun `the kinds of section the editor writes are headed in the app’s language and any other kind as the file names it`() {
        assertEquals(
            listOf("Bevezető: lines", "Pre-refrén: lines", "Szóló: lines", "Levezetés: lines", "Interlude: lines", "Szóló 2: lines"),
            shape("{start_of_intro}\nla\n{end_of_intro}\n{start_of_pre-chorus}\nla\n{end_of_pre-chorus}\n{start_of_solo}\nla\n{end_of_solo}\n" +
                "{start_of_outro}\nla\n{end_of_outro}\n{start_of_interlude}\nla\n{end_of_interlude}\n{start_of_solo: Szóló 2}\nla\n{end_of_solo}"),
        )
    }

    @Test
    fun `a pre-chorus written without its hyphen is headed in the app’s language too`() {
        assertEquals(
            listOf("Pre-refrén: lines", "Pre-refrén: lines"),
            shape("{start_of_prechorus}\nla\n{end_of_prechorus}\n{start_of_pre_chorus}\nla\n{end_of_pre_chorus}"),
        )
    }

    /** The shape of [text] as a song with every chord shown lays it out, and the section each of its changes is in force from. */
    private fun timings(text: String): Pair<List<String>, List<Int>> {
        val sections = prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = true, labels = labels).sections
        return sections.map { it::class.simpleName.orEmpty() } to timingSectionsOf(sections)
    }

    @Test
    fun `a change written before the first line is in force from the start`() {
        val (shape, timingSections) = timings("{tempo: 120}\n{c: Slowly}\n{tempo: 60}\n{sov}\n[G]la\n{eov}\n{tempo: 90}\n{sov}\n[G]la\n{eov}")
        assertEquals(listOf("Comment", "Timing", "Lines", "Timing", "Lines"), shape)
        assertEquals(listOf(0, 3), timingSections)
    }

    @Test
    fun `a change at the start of the first section is in force from the start`() {
        val (shape, timingSections) = timings("{tempo: 120}\n{sov}\n{tempo: 60}\n[G]la\n{eov}")
        assertEquals(listOf("Timing", "Lines"), shape)
        assertEquals(listOf(0), timingSections)
    }

    @Test
    fun `a change after a line of the song is in force from its own section`() {
        val (shape, timingSections) = timings("{tempo: 120}\n{sov}\n[G]la\n{tempo: 90}\n[G]la\n{eov}")
        assertEquals(listOf("Timing", "Lines", "Timing", "Lines"), shape)
        assertEquals(listOf(2), timingSections)
    }

    @Test
    fun `a song that changes nothing has no change in force`() {
        val (_, timingSections) = timings("{tempo: 120}\n{sov}\n[G]la\n{eov}")
        assertEquals(emptyList(), timingSections)
    }

    @Test
    fun `a song with a later change shows its opening as a line above its first line`() {
        val text = "{tempo: 120}\n{time: 3/4}\n{c: Gently}\n{sov}\n[G]la\n{eov}\n{time: 4/4}\n{sov}\n[G]la\n{eov}"
        val sections = prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = true, labels = labels).sections
        assertEquals(listOf("Comment", "Timing", "Lines", "Timing", "Lines"), sections.map { it::class.simpleName })
        assertEquals(RenderSection.Timing(tempo = "120", time = "3/4", isOpening = true), sections[1])
        assertEquals(RenderSection.Timing(tempo = "120", time = "4/4"), sections[3])
    }

    @Test
    fun `the opening has no line of its own where nothing changes later or the timings are not shown`() {
        val unchanged = prepareSongLyrics(song = ChordProParser.parse("{tempo: 120}\n{sov}\n[G]la\n{eov}"), shouldShowChords = true, labels = labels)
        assertTrue(unchanged.sections.none { it is RenderSection.Timing })
        val hidden = prepareSongLyrics(
            song = ChordProParser.parse("{tempo: 120}\n{sov}\n[G]la\n{eov}\n{tempo: 90}\n{sov}\n[G]la\n{eov}"),
            shouldShowChords = true,
            labels = labels,
            showsTiming = false,
        )
        assertTrue(hidden.sections.none { it is RenderSection.Timing })
    }

    private fun firstLyric(text: String) = prepareSongLyrics(
        song = ChordProParser.parse(text),
        shouldShowChords = true,
        labels = labels,
    ).sections.filterIsInstance<RenderSection.Lines>().single().firstLyric

    @Test
    fun `an unnamed section is named by its first sung line without its chords`() {
        assertEquals("There is a house", firstLyric("[Am]There is a [C]house"))
    }

    @Test
    fun `a line of nothing but chords does not name a section`() {
        assertEquals("Sung", firstLyric("[Am] [C]\nSung"))
        assertNull(firstLyric("[Am] [C]\n[G]"))
    }

    @Test
    fun `a long first line is cut to forty characters and an ellipsis`() {
        assertEquals("a".repeat(40) + "…", shortenedForDescription("a".repeat(60)))
    }

    @Test
    fun `the cut never leaves half of a character behind`() {
        val shortened = shortenedForDescription("a".repeat(39) + "\uD83C\uDFB8" + "a".repeat(20))
        assertFalse(shortened.removeSuffix("…").last().isHighSurrogate())
    }

    @Test
    fun `searching the shapes a first model left out keeps its sections`() {
        val model = prepareSongLyrics(
            song = ChordProParser.parse("[Abmaj9#11/Eb]la\n\n[G]la"),
            shouldShowChords = true,
            labels = labels,
            chordTuning = ChordTuning.GUITAR,
            searchesShapes = false,
        )
        assertTrue(model.hasPendingShapes)
        val searched = model.withSearchedShapes()
        assertFalse(searched.hasPendingShapes)
        assertSame(model.sections, searched.sections)
    }

    @Test
    fun `every item of a section is worked out with the section`() {
        val tab = listOf(ChordProLine.Tab("e|---0---|"), ChordProLine.Tab("B|---1---|", continuesEnvironment = true))
        val grid = List(3) { ChordProLine.Grid(listOf(GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|")), label = "Rhythm") }
        val secondTab = listOf(ChordProLine.Tab("e|---3---|"))
        val section = RenderSection.Lines(
            header = "Intro",
            foldKey = "intro#1",
            parts = listOf(
                SectionPart.Lines(listOf(ChordProLine.Lyrics(text = "Sung", chords = emptyList()))),
                RenderSection.Comment(text = "Slower", style = CommentStyle.ITALIC),
                SectionPart.Lines(tab + ChordProLine.Blank + grid + secondTab),
            ),
            isOnCard = false,
        )
        val items = section.sectionItems
        assertEquals(section.itemKinds.size, items.size)
        section.itemKinds.zip(items).forEach { (kind, item) ->
            when (kind) {
                SectionItemKind.COMMENT -> assertTrue(item is SectionItem.Inline)
                SectionItemKind.RUN -> assertTrue(item is SectionItem.RunSlot)
                SectionItemKind.BLANK -> assertEquals(SectionItem.Line(ChordProLine.Blank), item)
                SectionItemKind.CONTENT -> assertTrue(item is SectionItem.Line)
            }
        }
        val slots = items.filterIsInstance<SectionItem.RunSlot>()
        assertEquals(listOf("intro#1/tab#1", "intro#1/Rhythm#1", "intro#1/tab#2"), slots.map { it.runFoldKey }.distinct())
        val gridSlots = slots.filter { it.kind == FoldableKind.GRID }
        assertEquals(listOf(0, 1, 2), gridSlots.map { it.slot })
        assertTrue(gridSlots.all { it.slotCount == 3 })
        assertEquals(tab.runSlotCount(FoldableKind.TAB), slots.count { it.runFoldKey == "intro#1/tab#1" })
        assertEquals(secondTab.runSlotCount(FoldableKind.TAB), slots.count { it.runFoldKey == "intro#1/tab#2" })
    }

    @Test
    fun `whether a song has chords does not depend on the tuning they are collected for`() {
        val withChords = ChordProParser.parse("{sov}\n[G]la [C]la\n{eov}")
        assertTrue(prepareSongLyrics(withChords, shouldShowChords = true, labels = labels, chordTuning = ChordTuning.GUITAR).hasChords)
        assertTrue(prepareSongLyrics(withChords, shouldShowChords = true, labels = labels, chordTuning = null).hasChords)
        val withoutChords = ChordProParser.parse("{sov}\nla la\n{eov}")
        assertFalse(prepareSongLyrics(withoutChords, shouldShowChords = true, labels = labels, chordTuning = ChordTuning.GUITAR).hasChords)
        assertFalse(prepareSongLyrics(withoutChords, shouldShowChords = true, labels = labels, chordTuning = null).hasChords)
    }

    @Test
    fun `a song without chords or read without them has none`() {
        val model = prepareSongLyrics(ChordProParser.parse("{sov}\nla la\n{eov}"), shouldShowChords = true, labels = labels)
        assertFalse(model.hasChords)
        val lyricsOnly = prepareSongLyrics(ChordProParser.parse("{sov}\n[G]la\n{eov}"), shouldShowChords = false, labels = labels)
        assertFalse(lyricsOnly.hasChords)
    }

    @Test
    fun `a songbook has no scales section`() {
        fun groupsOf(sectionCount: Int) = prepareSongLyrics(
            ChordProParser.parse((1..sectionCount).joinToString("\n\n") { "{sov}\n[G]la [C]la [D]la\n{eov}" }),
            shouldShowChords = true,
            labels = labels,
            suggestsScales = true,
        ).scaleGroups
        assertEquals(1, groupsOf(MAX_CUT_SECTION_COUNT).size)
        assertTrue(groupsOf(MAX_CUT_SECTION_COUNT + 1).isEmpty())
    }

    @Test
    fun `a hidden grid is not drawn - and a section of nothing else goes with its heading`() {
        val text = "{start_of_intro}\n{start_of_grid}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}\n{end_of_intro}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Intro}\n[C]One [G]two\n{end_of_verse}\n\n" +
            "{start_of_bridge}\n[Am]Three\n{start_of_grid}\n{x_campfire_hidden}\n| Am |\n{end_of_grid}\n{end_of_bridge}"
        listOf(true, false).forEach { shouldShowChords ->
            assertEquals(listOf("Versszak: lines", "Átkötés: lines"), shape(text, shouldShowChords = shouldShowChords))
            assertTrue(linesOf(text, shouldShowChords).flatMap { it.lines }.none { it is ChordProLine.Grid })
        }
    }

    @Test
    fun `the lines of a section sung over a grid are named by their place in it - through its pieces and in a recall`() {
        val text = "{tempo: 120}\n{start_of_grid: label=\"Intro\"}\n| C | G |\n{end_of_grid}\n\n" +
            "{start_of_chorus}\n{x_campfire_over: Intro}\n[C]One\n\n[G]Two\n{tempo: 90}\n[C]Three\n{end_of_chorus}\n\n{chorus}"
        listOf(true, false).forEach { showsTiming ->
            val sung = linesOf(text, showsTiming = showsTiming).map { section ->
                section.sectionItems.mapNotNull { (it as? SectionItem.Line)?.sung?.line }
            }
            val expected = if (showsTiming) listOf(emptyList(), listOf(0, 1, 2), listOf(3), listOf(0, 1, 2, 3)) else listOf(emptyList(), listOf(0, 1, 2, 3), listOf(0, 1, 2, 3))
            assertEquals(expected, sung)
        }
        val chorus = linesOf(text, showsTiming = true)
        assertEquals(listOf(null, 0, null, 0), chorus.map { it.sung })
        assertEquals(listOf(0, 0, 0, 1), chorus.map { it.sungOccurrence })
    }
}
