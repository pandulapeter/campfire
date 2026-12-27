/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The export screen's choices, independent of how a song is read on screen: the [format] the file is
 * written in, [exportsAsPlayed] for the library's own files, and the rest for how a PDF is laid out. Every
 * box of what is printed starts ticked, so that a new user's first PDF holds everything and what they untick is
 * remembered from then on; those of how it is drawn ([showChordsInline], [showChordBackgrounds], and the like) start as
 * song details' own do.
 */
data class PrintSettings(
    val format: Format = Format.LINK,
    val paper: Paper = Paper.A4,
    val isLandscape: Boolean = false,
    val fontSize: Int = 12,
    /** How far apart the lines of a song's sheet are set, in [LineSpacing]'s steps, apart from the reader's own. */
    val lineSpacing: Int = 0,
    /** How much further from their words the chords are printed, in [ChordDistance]'s steps, apart from the reader's own. */
    val chordDistance: Int = 0,
    val marginMm: Int = 15,
    val columns: Int = 1,
    /** The chords over the lyrics and the chord grids. */
    val showChords: Boolean = true,
    /** The chords written among the words in brackets rather than over them, only with [showChords]. */
    val showChordsInline: Boolean = false,
    /** Every chord on a rounded background, wherever it is printed, only with [showChords]. */
    val showChordBackgrounds: Boolean = false,
    /**
     * A line from beside each chord's name down through the words where it changes, as song details' Chord change lines
     * draw it, only with [showChords] and never with [showChordsInline]. Unticked at first, unlike the boxes of what is printed: it adds nothing to the
     * sheet, only marks it.
     */
    val showChordChangeLines: Boolean = false,
    /** The tablature, apart from [showChords]: somebody can play a riff from it with no chord sheet to print, or the other way around. */
    val showTabs: Boolean = true,
    /** Another program's notation (an ABC tune, engraved, or LilyPond and the like as text), apart from [showChords] like [showTabs]. */
    val showSheetMusic: Boolean = true,
    /** The diagram of every chord a song plays under its heading, apart from [showChords]: a player can learn the shapes without the sheet. */
    val showChordDiagrams: Boolean = true,
    /** The step of the key each chord stands on over its diagram, only with [showChordDiagrams]. */
    val showChordDegrees: Boolean = false,
    /**
     * The scales each part of a song is played over, as its Scales section suggests them, apart from [showChords] like the
     * diagrams. On at first, as everything printed is, until the user's own choice is stored.
     */
    val showScales: Boolean = true,
    /** The key, the transposition it is printed in and the capo, on a line of their own under a song's heading. */
    val showKey: Boolean = true,
    /** The tempo and the time signature, under a song's heading and where the song changes them. */
    val showTempo: Boolean = true,
    /** The number after the name of a section that has several of its kind ("Verse 2"). */
    val showSectionNumbers: Boolean = true,
    /** The lyrics in bold, for a sheet read from a distance. */
    val showLyricsBold: Boolean = false,
    val showComments: Boolean = true,
    /** What is drawn on the songs, while the Drawings feature shows it: a clean sheet can be printed for somebody else. */
    val showDrawings: Boolean = true,
    /**
     * A song's title over its sheet, left out only of one song's PDF: a sheet somebody wrote as a page of their own (a
     * handout of several songs' chords) names itself. A setlist's and several songs' sheets are told apart by theirs.
     */
    val showTitle: Boolean = true,
    val showMetadata: Boolean = true,
    val showPageNumbers: Boolean = true,
    val startSongsOnNewPage: Boolean = true,
    val includeSetlistOverview: Boolean = true,
    /**
     * A setlist's song sheets after its running order: off, the PDF is the running order alone, a page to hand round or
     * tape to the floor. Never off together with [includeSetlistOverview], and only a setlist leaves them out.
     */
    val includeSongSheets: Boolean = true,
    /** The columns of a setlist's running order page, apart from the song sheets' [columns]. */
    val overviewColumns: Int = 1,
    /** The setlist's date and description and its songs' artists on the running order page, apart from [showMetadata]. */
    val showOverviewDetails: Boolean = true,
    /**
     * Whether a song's ChordPro file, or a zip of songs, is written as the song is played where it is shared from - its
     * transposition, capo, and tempo written into it - rather than as it is stored. On at first, so that it says what the
     * PDF prints; a setlist's zip is always as stored, its manifest carrying how each song is played.
     */
    val exportsAsPlayed: Boolean = true,
) {
    fun normalized() = copy(
        fontSize = fontSize.coerceIn(FONT_SIZE_RANGE),
        lineSpacing = lineSpacing.coerceIn(LineSpacing.MIN, LineSpacing.MAX),
        chordDistance = chordDistance.coerceIn(ChordDistance.MIN, ChordDistance.MAX),
        marginMm = marginMm.coerceIn(MARGIN_MM_RANGE),
        columns = columns.coerceIn(1, MAX_COLUMNS),
        overviewColumns = overviewColumns.coerceIn(1, MAX_COLUMNS),
    )

    /**
     * [FILES] is what the library holds: a song's ChordPro file, or a setlist's zip of its manifest and its songs. [LINK]
     * shares a song or a setlist as a link from the connected sync account; a version that does not know it reads [PDF].
     */
    enum class Format(val id: String) {
        PDF("pdf"),
        FILES("files"),
        LINK("link"),
    }

    enum class Paper(val id: String, val width: Float, val height: Float) {
        A4("a4", 595.276f, 841.89f),
        LETTER("letter", 612f, 792f),
    }

    companion object {
        const val MAX_COLUMNS = 4
        val FONT_SIZE_RANGE = 8..20
        val MARGIN_MM_RANGE = 10..25
    }
}
