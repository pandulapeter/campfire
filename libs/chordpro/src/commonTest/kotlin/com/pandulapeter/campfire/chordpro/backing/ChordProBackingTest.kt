/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hold
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Note
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Sustain
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Unknown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProBackingTest {

    private val song = """
        {title: Song}
        {x_campfire_groove: Driving rock}
        {x_campfire_start_of_groove: label="Driving rock" time="4/4"}
        {x_campfire_track: kick:          x . . . x . x .}
        {x_campfire_track: # the bass walks}
        {x_campfire_track: bass:          R . . R 5 . R .}
        {x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}
        {x_campfire_track: pad:           ~}
        {x_campfire_end_of_groove}

        [G]Words
    """.trimIndent()

    private fun steps(vararg bars: List<BackingStep>) = BackingPattern.Steps(bars.toList())

    private fun track(value: String) = ChordProBacking.stylesIn("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: $value}").single().tracks.single()

    @Test
    fun `a style line and the track lines after it are read as a style of a track a line`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        assertEquals(listOf("kick", "bass", "guitar", "pad"), style.tracks.map { it.instrument })
        assertEquals(listOf(null, null, "rhythm", null), style.tracks.map { it.name })
        assertEquals(steps(listOf(Hit(false), Rest, Rest, Rest, Hit(false), Rest, Hit(false), Rest)), style.tracks[0].pattern)
        assertEquals(steps(listOf(Sustain)), style.tracks[3].pattern)
        assertEquals(4 to 4, style.beats to style.unit)
    }

    @Test
    fun `tracks belong to the style line above them wherever they stand and to none before every style line`() {
        val text = "{x_campfire_track: kick: x}\n{x_campfire_start_of_groove: label=\"A\"}\nWords\n{x_campfire_track: bass: R}\n" +
            "{x_campfire_start_of_groove: B}\n{x_campfire_track: pad: ~}"
        val styles = ChordProBacking.stylesIn(text)
        assertEquals(listOf("A", "B"), styles.map { it.name })
        assertEquals(listOf(listOf("bass"), listOf("pad")), styles.map { style -> style.tracks.map { it.instrument } })
    }

    @Test
    fun `styles read once by name are found as each is looked up by itself and the first of a name wins`() {
        val text = "{x_campfire_start_of_groove: label=\"Rock [live]\" time=\"3/4\"}\n{x_campfire_track: kick: x}\n" +
            "{x_campfire_start_of_groove: label=\"Rock live\"}\n{x_campfire_track: bass: R}\n{x_campfire_start_of_groove: label=\"Pop\"}"
        val styles = ChordProBacking.stylesByNameIn(text)
        listOf("Rock [live]", "Rock live", " Pop ", "Pop", "Jazz").forEach { name ->
            assertEquals(ChordProBacking.styleIn(text, name), ChordProBacking.styleNamed(styles, name), name)
        }
        assertEquals(3 to 4, ChordProBacking.styleNamed(styles, "Rock live")?.let { it.beats to it.unit })
        assertEquals(null, ChordProBacking.styleNamed(styles, "Jazz"))
    }

    @Test
    fun `the time attribute is the meter the style is written for and 4 4 where it has none or no readable one`() {
        val styles = ChordProBacking.stylesIn("{x_campfire_start_of_groove: label=\"A\" time=\"3/4\"}\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_start_of_groove: label=\"C\" time=\"x\"}")
        assertEquals(listOf(3 to 4, 4 to 4, 4 to 4), styles.map { it.beats to it.unit })
    }

    @Test
    fun `a style line’s attributes are read with bare values and stray words between them`() {
        listOf("label=Rock time=3/4", "label=\"Rock\" time=3/4", "label=\"Rock\", time=\"3/4\"").forEach { value ->
            val style = ChordProBacking.styleIn("{x_campfire_start_of_groove: $value}\n{x_campfire_track: kick: x}", "Rock")
            assertEquals(3 to 4, style?.let { it.beats to it.unit }, value)
        }
    }

    @Test
    fun `a style line read before bare values reads the same`() {
        val quoted = ChordProBacking.styleIn("{x_campfire_start_of_groove: label = \"Rock\" time = \"3/4\"}\n{x_campfire_track: kick: x}", "Rock")
        assertEquals(3 to 4, quoted?.let { it.beats to it.unit })
        listOf("6=8 feel", "Rock = Pop", "Driving rock", "time=3/4").forEach { name ->
            val text = "{x_campfire_groove: $name}\n{x_campfire_start_of_groove: $name}\n{x_campfire_track: kick: x}"
            val style = ChordProBacking.styleIn(text, ChordProBacking.styleNameOf(ChordProParser.parse(text))!!)
            assertEquals(name to (4 to 4), style?.let { it.name to (it.beats to it.unit) }, name)
        }
    }

    @Test
    fun `every token is read as its step`() {
        assertEquals(
            steps(
                listOf(
                    Rest, Hit(isAccent = false), Hit(isAccent = true), Note(BackingRole.ROOT), Note(BackingRole.ROOT), Note(BackingRole.THIRD),
                    Note(BackingRole.FIFTH), Note(BackingRole.SEVENTH), Note(BackingRole.OCTAVE), Hold, Sustain,
                ),
            ),
            track("bass: . x X R r 3 5 7 8 - ~").pattern,
        )
    }

    @Test
    fun `a token that cannot be read is kept as written`() {
        assertEquals(steps(listOf(Unknown("?"), Hit(false), Unknown("9"))), track("snare: ? x 9").pattern)
    }

    @Test
    fun `a track holding an unknown token keeps it through a meter change and an edit of its own`() {
        val text = "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\"}\n{x_campfire_track: kick: x f . o}"
        val style = ChordProBacking.styleIn(text, "A")!!
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\" time=\"3/4\"}\n{x_campfire_track: kick: x f .}",
            ChordProBacking.withStyle(text, style.refitted(beats = 3, unit = 4)),
        )
        val accented = style.copy(tracks = listOf(style.tracks.single().copy(pattern = steps(listOf(Hit(true), Unknown("f"), Rest, Unknown("o"))))))
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\"}\n{x_campfire_track: kick: X f . o}",
            ChordProBacking.withStyle(text, accented),
        )
    }

    @Test
    fun `a closing brace among a track’s steps is kept as written`() {
        val text = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x } .}"
        val style = ChordProBacking.styleIn(text, "A")!!
        assertEquals(steps(listOf(Hit(false), Unknown("}"), Rest)), style.tracks.single().pattern)
        assertEquals(text, ChordProBacking.withStyle(text, style))
    }

    @Test
    fun `bars are split at a bar line with or without spaces and an empty bar is none`() {
        assertEquals(steps(listOf(Hit(false), Rest), listOf(Rest, Hit(true))), track("hat: | x .|. X | |").pattern)
    }

    @Test
    fun `strum follows the grid’s strum row`() {
        assertEquals(BackingPattern.Strum, track("guitar: Strum").pattern)
    }

    @Test
    fun `an unknown instrument is a muted track that is kept`() {
        val track = track("theremin: x . x .")
        assertNull(track.kind)
        assertEquals(BackingInstrument.HAT, track("Hat: x").kind)
        assertTrue(BackingInstrument.KICK.isDrum && !BackingInstrument.PAD.isDrum)
    }

    @Test
    fun `the toms and cymbals and hand percussion are drums written and read back by their ids`() {
        val ids = listOf("lowtom", "midtom", "hightom", "crash", "ride", "shaker", "tambourine", "cowbell")
        val tracks = ids.map { BackingTrack(null, it, steps(listOf(Hit(false), Rest, Hit(true), Rest))) } +
            BackingTrack("fill", "lowtom", steps(listOf(Rest, Hit(false))))
        val text = ChordProBacking.withStyle("{title: A}", BackingStyle("A", tracks))
        val read = ChordProBacking.styleIn(text, "A")!!
        assertEquals(tracks, read.tracks)
        assertEquals(ids, read.tracks.dropLast(1).map { it.kind!!.id })
        assertTrue(read.tracks.all { it.kind!!.isDrum })
        assertEquals(text, ChordProBacking.withStyle(text, read))
        assertEquals(BackingInstrument.TAMBOURINE, track("Tambourine: x").kind)
    }

    @Test
    fun `keys and an organ are melodic instruments written and read back by their ids`() {
        val style = BackingStyle("A", listOf(BackingTrack(null, "keys", steps(listOf(Hit(false), Rest))), BackingTrack("swell", "organ", steps(listOf(Sustain)))))
        val read = ChordProBacking.styleIn(ChordProBacking.withStyle("{title: A}", style), "A")!!
        assertEquals(style, read)
        assertEquals(listOf(BackingInstrument.KEYS, BackingInstrument.ORGAN), read.tracks.map { it.kind })
        assertEquals(listOf(false, false), read.tracks.map { it.kind!!.isDrum })
        assertEquals(BackingInstrument.ORGAN, track("Organ: ~").kind)
    }

    @Test
    fun `a vibraphone and a marimba are melodic instruments written and read back by their ids`() {
        val tracks = listOf("vibraphone", "marimba").map { BackingTrack(null, it, steps(listOf(Sustain, Hit(true)))) }
        val read = ChordProBacking.styleIn(ChordProBacking.withStyle("{title: A}", BackingStyle("A", tracks)), "A")!!
        assertEquals(tracks, read.tracks)
        assertEquals(listOf(BackingInstrument.VIBRAPHONE, BackingInstrument.MARIMBA), read.tracks.map { it.kind })
        assertTrue(read.tracks.none { it.kind!!.isDrum })
    }

    @Test
    fun `ukulele and mandolin and banjo tracks are melodic and written and read back by their ids`() {
        val tracks = listOf("ukulele", "mandolin", "banjo").map { BackingTrack(null, it, steps(listOf(Hit(false), Note(BackingRole.ROOT)))) }
        val read = ChordProBacking.styleIn(ChordProBacking.withStyle("{title: A}", BackingStyle("A", tracks)), "A")!!
        assertEquals(tracks, read.tracks)
        assertEquals(listOf(BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO), read.tracks.map { it.kind })
        assertTrue(read.tracks.none { it.kind!!.isDrum })
    }

    @Test
    fun `values with no header are no tracks and a style with no name or no track is still read`() {
        val styles = ChordProBacking.stylesIn("{x_campfire_start_of_groove: Plain}\n{x_campfire_track: : x}\n{x_campfire_track: no colon}\n{x_campfire_start_of_groove}\n{x_campfire_track: kick: x}")
        assertEquals(listOf("Plain", ""), styles.map { it.name })
        assertEquals(listOf(emptyList(), listOf("kick")), styles.map { style -> style.tracks.map { it.instrument } })
    }

    @Test
    fun `an unchanged style is written back byte for byte`() {
        val crlf = song.replace("\n", "\r\n") + "\r\n"
        listOf(song, song + "\n", crlf).forEach { text ->
            ChordProBacking.stylesIn(text).forEach { assertEquals(text, ChordProBacking.withStyle(text, it)) }
        }
    }

    @Test
    fun `a changed track rewrites its own line only in its column`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val changed = style.copy(tracks = style.tracks.mapIndexed { index, track -> if (index == 1) track.copy(pattern = steps(listOf(Note(BackingRole.ROOT), Hold, Note(BackingRole.FIFTH), Rest))) else track })
        val written = ChordProBacking.withStyle(song, changed)
        assertEquals(song.replace("bass:          R . . R 5 . R .", "bass:          R - 5 ."), written)
        assertEquals(changed, ChordProBacking.styleIn(written, "Driving rock"))
    }

    @Test
    fun `removing the first of four tracks takes out its line alone`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val written = ChordProBacking.withStyle(song, style.copy(tracks = style.tracks.drop(1)))
        assertEquals(song.replace("{x_campfire_track: kick:          x . . . x . x .}\n", ""), written)
    }

    @Test
    fun `a track removed from the middle leaves the lines of the others as written`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val written = ChordProBacking.withStyle(song, style.copy(tracks = style.tracks.filterIndexed { index, _ -> index != 2 }))
        assertEquals(song.replace("{x_campfire_track: rhythm guitar: . . X . . . X . | . . X . X - X .}\n", ""), written)
    }

    @Test
    fun `a track whose header changed is rewritten in place by its position`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val renamed = style.copy(tracks = style.tracks.mapIndexed { index, track -> if (index == 0) track.copy(instrument = "snare") else track })
        assertEquals(song.replace("kick:          x", "snare:         x"), ChordProBacking.withStyle(song, renamed))
    }

    @Test
    fun `tracks added go after the last track line in its column`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val added = style.copy(tracks = style.tracks + BackingTrack(null, "snare", steps(listOf(Rest, Hit(true)))))
        assertEquals(
            song.replace("pad:           ~}", "pad:           ~}\n{x_campfire_track: snare:         . X}"),
            ChordProBacking.withStyle(song, added),
        )
    }

    @Test
    fun `a changed meter rewrites the style line and keeps its other attributes`() {
        val text = "{x_campfire_start_of_groove: label=\"A\" part='chorus'}\n{x_campfire_track: kick: x}"
        val style = ChordProBacking.styleIn(text, "A")!!
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\" time=\"3/4\" part='chorus'}\n{x_campfire_track: kick: x}",
            ChordProBacking.withStyle(text, style.copy(beats = 3)),
        )
    }

    @Test
    fun `a new style is one block of aligned lines`() {
        val style = BackingStyle(
            name = "Boom \"chuck\"",
            tracks = listOf(BackingTrack(null, "bass", steps(listOf(Note(BackingRole.ROOT), Rest), listOf(Note(BackingRole.FIFTH), Rest))), BackingTrack("lead", "guitar", BackingPattern.Strum)),
            beats = 3,
        )
        assertEquals(
            listOf(
                "{x_campfire_start_of_groove: label='Boom \"chuck\"' time=\"3/4\"}",
                "{x_campfire_track: bass:        R . | 5 .}",
                "{x_campfire_track: lead guitar: strum}",
                "{x_campfire_end_of_groove}",
            ),
            ChordProBacking.linesOf(style),
        )
    }

    @Test
    fun `a new style goes after every directive the song opens with and the line naming it among them`() {
        val style = BackingStyle("Waltz", listOf(BackingTrack(null, "kick", steps(listOf(Hit(false), Rest, Rest)))), beats = 3)
        val text = "{title: A}\n{x_campfire_groove: Waltz}\n{artist: B}\n\n[G]Words\n"
        assertEquals(
            "{title: A}\n{x_campfire_groove: Waltz}\n{artist: B}\n${ChordProBacking.linesOf(style).joinToString("\n")}\n\n[G]Words\n",
            ChordProBacking.withStyle(text, style),
        )
    }

    @Test
    fun `a new style goes at the end of the directives the song opens with and never after the lyrics`() {
        val style = BackingStyle("A", listOf(BackingTrack(null, "pad", steps(listOf(Sustain)))))
        val lines = ChordProBacking.linesOf(style).joinToString("\n")
        assertEquals("{title: A}\n$lines\n\n[G]Words", ChordProBacking.withStyle("{title: A}\n\n[G]Words", style))
        assertEquals("$lines\n[G]Words", ChordProBacking.withStyle("[G]Words", style))
        assertEquals(lines, ChordProBacking.withStyle("", style))
    }

    @Test
    fun `a new style never takes the tracks of another`() {
        val style = BackingStyle("B", listOf(BackingTrack(null, "pad", steps(listOf(Sustain)))))
        val text = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_groove: A}\n{x_campfire_track: kick: x}\n[G]Words"
        val written = ChordProBacking.withStyle(text, style)
        assertEquals(listOf(listOf("kick"), listOf("pad")), listOf("A", "B").map { name -> ChordProBacking.styleIn(written, name)!!.tracks.map { it.instrument } })
        val orphan = "{title: A}\n\n[G]Words\n{x_campfire_track: kick: x}"
        assertEquals(emptyList(), ChordProBacking.stylesIn(orphan))
        assertEquals(listOf("pad"), ChordProBacking.styleIn(ChordProBacking.withStyle(orphan, style), "B")!!.tracks.map { it.instrument })
    }

    @Test
    fun `whatever a style holds it is read back as written normalized and a second write changes nothing`() {
        val names = listOf("A}B", "both \" and '", " leading space", "new\nline", "a:b", "#x", "[Am] groove", "", "only \"double\"")
        names.forEach { name ->
            val style = BackingStyle(
                name = name,
                tracks = listOf(
                    BackingTrack(name, "kick", steps(listOf(Hit(false)), emptyList())),
                    BackingTrack(null, name.ifEmpty { "x" }, BackingPattern.Strum),
                    BackingTrack("{#$name", "two words", steps(listOf(Rest, Sustain))),
                ),
                beats = 7,
                unit = 3,
            )
            listOf("", "{title: Song}\n\n[G]Words\n", "{title: Song}\n{x_campfire_start_of_groove: label=\"${style.normalized().name}\"}\n{x_campfire_track: hat: x}\n").forEach { text ->
                val written = ChordProBacking.withStyle(text, style)
                assertTrue(style.normalized() in ChordProBacking.stylesIn(written), "$name in $written")
                assertEquals(written, ChordProBacking.withStyle(written, style))
                assertEquals(style.normalized(), style.normalized().normalized())
            }
        }
    }

    @Test
    fun `normalizing drops what a line could not hold`() {
        val style = BackingStyle(
            name = " [A] \"b\" 'c' {d}\n",
            tracks = listOf(BackingTrack("# my:\tname", "{kick}", steps(emptyList(), listOf(Rest))), BackingTrack(null, "  ", BackingPattern.Strum)),
            beats = 5,
            unit = 5,
        ).normalized()
        assertEquals(BackingStyle("A b 'c' d", listOf(BackingTrack("my name", "kick", steps(listOf(Rest))))), style)
    }

    @Test
    fun `the style is found by its normalized name`() {
        assertEquals("A b", ChordProBacking.styleIn("{x_campfire_start_of_groove: label=\"A b\"}", " [A] b")?.name)
    }
}
