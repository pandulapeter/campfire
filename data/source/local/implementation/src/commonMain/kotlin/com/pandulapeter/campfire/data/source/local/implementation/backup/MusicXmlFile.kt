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

import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.abc.AbcToChordPro
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlReader
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlToAbc
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * Reads a MusicXML score into one ChordPro song: the score as ABC in a `{start_of_abc}` block, which is the source from
 * then on, under its verses with their chords, or under a chord grid where nothing is sung, as an `.abc` file gets.
 */
internal object MusicXmlFile {

    /** Whether [text] is a score, told without parsing it. */
    fun isScore(text: String) = MusicXmlReader.isScore(text)

    /**
     * The score [text] holds as a `.cho` named by its title, or by [fallbackTitle] (the file's name), which then titles the
     * song too; null where it cannot be read, or has nothing sung and is too long to be drawn, which would leave a title alone.
     * One that is sung is then its verses without the score.
     */
    fun read(text: String, fallbackTitle: String, usedNames: BatchNames = BatchNames()): ImportedFile? {
        val score = MusicXmlReader.read(text) ?: return null
        val tune = MusicXmlToAbc.write(score)
        val verses = MusicXmlVerses.of(score)
        val song = when {
            verses.isNotEmpty() -> sungSong(score, verses, tune?.abc, fallbackTitle)
            tune != null -> AbcToChordPro.convert(tune.abc, fallbackTitle = fallbackTitle).text
            else -> return null
        }
        return ImportedFile(
            name = ForeignSongHeader.uniqueName(base = score.title ?: fallbackTitle, extension = LibraryFiles.SONG_EXTENSION, usedNames = usedNames),
            bytes = song.encodeToByteArray(),
            leftOutPartCount = tune?.leftOutPartCount ?: score.parts.size,
        )
    }

    private fun sungSong(score: MusicXmlScore, verses: List<List<String>>, abc: String?, fallbackTitle: String): String {
        val sections = verses.map { "{start_of_verse}\n${it.joinToString("\n")}\n{end_of_verse}" } + listOfNotNull(abc?.let { "{start_of_abc}\n$it\n{end_of_abc}" })
        val time = score.meter?.let(::time)
        return ForeignSongHeader.songText("\n" + sections.joinToString("\n\n")) {
            directive("title", score.title ?: fallbackTitle)
            directive("artist", score.composer)
            directive("lyricist", score.lyricist)
            directive("key", score.concertKey?.name)
            directive("tempo", score.tempo?.let { ChordProTempo.inBeatsOf(time, it.perMinute, beat = it.beat.toDouble() / MusicXmlScore.TICKS_PER_WHOLE_NOTE) })
            directive("time", time)
        }
    }

    /** The meter as `{time}` has it, a sum (`3+2/8`) as its total, since a metronome counts the bar's beats. */
    private fun time(meter: String): String? {
        val (beats, unit) = meter.split('/').takeIf { it.size == 2 } ?: return meter.takeIf { ChordProTime.parse(it) != null }
        return "${beats.split('+').sumOf { it.toIntOrNull() ?: 0 }}/$unit".takeIf { ChordProTime.parse(it) != null }
    }
}
