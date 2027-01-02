/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.svg.SvgPicture
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.presentation.ui.drawing.StrokePiece
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.notation.NotationDrawing
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.chords.ChordDiagramGeometry
import com.pandulapeter.campfire.presentation.ui.chords.chordDiagramGeometryOf
import com.pandulapeter.campfire.presentation.ui.chords.emptyChordDiagramGeometryOf
import com.pandulapeter.campfire.presentation.ui.chords.selectShape
import com.pandulapeter.campfire.presentation.ui.chords.model.namedAsShapes
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import com.pandulapeter.campfire.presentation.ui.chords.model.groupedByKey
import com.pandulapeter.campfire.presentation.ui.chords.model.withDegrees
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.SongScaleAnalysis
import com.pandulapeter.campfire.presentation.ui.songView.model.SongScaleGroup
import com.pandulapeter.campfire.presentation.ui.songView.model.chordKeysOf
import com.pandulapeter.campfire.presentation.ui.songView.model.placedChordsOf
import com.pandulapeter.campfire.presentation.ui.songView.model.songScaleAnalysisOf
import com.pandulapeter.campfire.presentation.ui.songView.model.songScaleGroupsOf
import com.pandulapeter.campfire.presentation.ui.playing.SongAsPlayed
import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT

/**
 * What a PDF is made of, read once when the export screen opens: a snapshot, so that the preview and the file agree even
 * if the library changes underneath the screen. [date] is already formatted in the app's language. [instrument] is that
 * of the player it is for, whose part of a score of several the PDF engraves alone, as the screen does (`abcPartFor`).
 * [extras] is what the songs' own files can be exported without; [filedExtras] is which of them name files of the library
 * that make the one song of a [Kind.SONG] a zip of itself and them rather than its file (`IsExportedWithPicturesUseCase`). [areDrawingsShown] is whether the strokes drawn on the
 * songs may be printed, as the Drawings switch shows them; [PrintSettings.showDrawings] can still leave them out.
 * Until [isAnalysed], the songs are their texts and how they are played alone, which is all but the pages need: no
 * [PrintSong.song] has been read yet, and nothing may be laid out.
 */
data class PrintSource(
    val title: String,
    val description: String = "",
    val date: String? = null,
    val kind: Kind = Kind.SONG,
    val songs: List<PrintSong>,
    /** A setlist's breaks after its last song, the rest being their songs' [PrintSong.breaks]. */
    val closingBreaks: List<Setlist.Break> = emptyList(),
    val instrument: Instrument? = null,
    val extras: Set<ChordProExtra> = emptySet(),
    val filedExtras: Set<ChordProExtra> = emptySet(),
    val areDrawingsShown: Boolean = true,
    val isAnalysed: Boolean = true,
) {
    /** What is being exported: one song, a setlist, or several songs ticked in the songs screen's selection mode. */
    enum class Kind { SONG, SETLIST, SONGS }

    /** Whether the one song is exported as a zip of itself and the library's files it names. */
    val isSongWithPictures get() = filedExtras.isNotEmpty()

    /** Whether the songs are in an order of somebody's making, which is what a running order and a manifest are of. */
    val hasRunningOrder get() = kind == Kind.SETLIST

    /** Whether the songs can be put on pages of their own and zipped together. */
    val hasSeveralSongs get() = kind != Kind.SONG

    /** What is written of it as the library's own files once [leftOut] is left out of them. */
    fun without(leftOut: Set<ChordProExtra>) = if (leftOut.isEmpty()) this else copy(filedExtras = filedExtras - leftOut)
}

/**
 * One song of a [PrintSource], [index] being its one-based slot in a setlist, kept when songs are left out, and
 * [transposition] the semitones the reader moves it by, printed beside its key; [song] is already rendered in the chords
 * the screen names, what sounds (`SongPlayback.soundingTransposition`) or the shapes fingered above the capo, its key the
 * one it sounds in either way, and [shapesKey] the key of those shapes, printed after the capo; null where the chords
 * are named as they sound, which [areChordsSounding] says, so that the capo printed over them says it too.
 */
data class PrintSong(
    val fileName: String,
    val title: String,
    val artist: String?,
    val index: Int? = null,
    /** What is written on the song's place in the setlist, and the setlist's breaks right before it, both for the running order. */
    val note: String = "",
    val breaks: List<Setlist.Break> = emptyList(),
    val transposition: Int = 0,
    val shapesKey: String? = null,
    val areChordsSounding: Boolean = false,
    /**
     * Null for an unreadable or missing file, whose place remains visible in the running order, and for every song of a
     * source not analysed yet, where a null [text] is what tells one ([PrintSource.isAnalysed]).
     */
    val song: ChordProSong?,
    /** The file as it is stored, which the library's own files are written from, and null when it could not be read. */
    val text: String? = null,
    /** How the file is rewritten to say how the song is played here, null where it already does, see [SongAsPlayed]. */
    val asPlayed: SongAsPlayed? = null,
    /**
     * Every chord the song plays, in the order it is first played, with the shape its Chords section draws it with in
     * the player's tuning, whether or not the export asks for them.
     */
    val chords: List<PrintChord> = emptyList(),
    /**
     * The scales the song's parts are played over, as its Scales section suggests them in the key it is printed in;
     * empty with the Scales switched off in the app, whatever the export asks for.
     */
    val scaleGroups: List<SongScaleGroup> = emptyList(),
    /** [scaleGroups] named by the sections' numbers, for [PrintSettings.showSectionNumbers]. */
    val numberedScaleGroups: List<SongScaleGroup> = emptyList(),
    /** [scaleGroups] in words, which the export screen puts them in only while they are to be printed. */
    val scales: List<PrintScaleRow> = emptyList(),
    /** How the chords over the lyrics are named, which an engraved ABC tune's staff and chord symbols follow. */
    val notationChords: NotationChordSpelling = NotationChordSpelling.AS_WRITTEN,
    /** The artist its file is named after, the first of [artist]'s. */
    val filedArtist: String? = artist,
)

/**
 * One line of a song's suggested scales: the parts it is for ([title], none for the home, which most of the song is
 * played over) and its scales, or what says no scale fits them.
 */
data class PrintScaleRow(
    val title: String?,
    val text: String,
)

/**
 * One chord diagram of a [PrintSong]: the chord as the page names it, its letters where the page counts it
 * ([SongChord.letterName]), else its step of the key ([SongChord.degree]), its shape, and the key its group is headed
 * with where the song's chords are in more than one key ([SongChord.keyName]). It is drawn again wherever a `{chord}`
 * asks for it, [places] counting those of the song.
 */
data class PrintChord(
    val name: String,
    val letterName: String? = null,
    val degree: String? = null,
    val geometry: ChordDiagramGeometry,
    val keyName: String? = null,
    val places: List<Int> = emptyList(),
)

/**
 * The chords of [song], transposed as it is printed and still in the standard notation, named in [notation] and drawn
 * the way the song details screen's Chords section draws them
 * in [tuning]: the song's own definition, the player's shape from [storedShapes], or the app's own, and an empty
 * frame for a chord with none, so that the page and the screen finger every chord alike, and grouped by the key they
 * are first played in as the screen groups them ([groupedByKey], [chordKeysOf], from [analysis]). With [showsDegrees],
 * each is labelled with its step of that key. Under a [capo] each is the shape fingered above it, drawn where it is
 * played with the capo across it, as on the screen. A numbering counts a song naming no key from [inferredKey], as the
 * page does. Where the page names the shapes fingered above the capo ([nameCapo]), the names are read from [namedSong],
 * counted from [namedInferredKey], as on the screen (`namedAsShapes`).
 */
fun printChordsOf(
    song: ChordProSong,
    notation: ChordNotation,
    tuning: ChordTuning,
    storedShapes: Map<String, String>,
    showsDegrees: Boolean = false,
    analysis: SongScaleAnalysis? = null,
    capo: Int = 0,
    inferredKey: String? = null,
    namedSong: ChordProSong = song,
    nameCapo: Int = 0,
    namedInferredKey: String? = inferredKey,
): List<PrintChord> {
    val collected = songChordsOf(song, notation, tuning, capo = capo, inferredKey = inferredKey)
    val keys = if (collected.isNotEmpty()) chordKeysOf(song, analysis, song.isSongbook) else null
    val chords = collected.groupedByKey(keys, notation, nameCapo)
        .let { grouped -> if (showsDegrees) grouped.withDegrees(keys, notation) else grouped }
        .namedAsShapes(namedSong, notation, nameCapo, namedInferredKey)
    val placed = placedChordsOf(song, chords)
    return chords.mapIndexed { index, chord ->
        PrintChord(
            name = chord.name,
            letterName = chord.letterName,
            degree = chord.degree,
            geometry = selectShape(chord, tuning, storedShapes).shape?.let { chordDiagramGeometryOf(it, tuning, chord.chord.root, chord.capo) }
                ?: emptyChordDiagramGeometryOf(tuning.instrument),
            keyName = chord.keyName,
            places = placed.indices.filter { placed[it] == index },
        )
    }
}

/**
 * The scale walk of [song], transposed as it is printed and still in the standard notation, its sections numbered as
 * [labels] number them, that the scales and the degrees of the page share as the screen's do; none for a songbook,
 * which the screen never walks either.
 */
fun printScaleAnalysisOf(song: ChordProSong, labels: DefaultSectionLabels): SongScaleAnalysis? =
    if (song.isSongbook) null else songScaleAnalysisOf(song, labels)

/**
 * The scales [song], transposed as it is printed and still in the standard notation, is played over, as the song details
 * screen's Scales section suggests them from [analysis], its sections named by [labels] and its chords in [notation]
 * (a numbering counted from [inferredKey] where the file names no key, and by the shapes of [namedSong] where the page
 * names them, [nameCapo] below what sounds, as [songScaleGroupsOf] says); none for a songbook, for which the section
 * suggests none either.
 */
fun printScaleGroupsOf(
    song: ChordProSong,
    labels: DefaultSectionLabels,
    notation: ChordNotation,
    analysis: SongScaleAnalysis? = printScaleAnalysisOf(song, labels),
    inferredKey: String? = null,
    namedSong: ChordProSong = song,
    nameCapo: Int = 0,
    namedInferredKey: String? = inferredKey,
): List<SongScaleGroup> = analysis?.let {
    songScaleGroupsOf(song, labels, notation, it, inferredKey, namedSong = namedSong, nameCapo = nameCapo, namedInferredKey = namedInferredKey)
}.orEmpty()

private val ChordProSong.isSongbook get() = blocks.count { it is ChordProBlock.Section } > MAX_CUT_SECTION_COUNT

/**
 * How a text is set: [size] in PDF points, [monospace] for the grids and preformatted text whose characters have to
 * line up (everything else is in the app's text font, as in the viewer), [tabular] for the figures of engraved
 * tablature, and [gray] from 0 (black) to 255 (white). [direction] is the paragraph direction of a song's own texts, the
 * song's, which a right-to-left one is laid out in from the right edge of its place; null leaves it to the text's first
 * strong letter, as for the running order's lines, which belong to no one song.
 */
data class PrintStyle(
    val size: Float,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val monospace: Boolean = false,
    val tabular: Boolean = false,
    val gray: Int = 0,
    val direction: WritingDirection? = null,
) {
    val isRightToLeft get() = direction == WritingDirection.RIGHT_TO_LEFT
}

/**
 * Coordinates and sizes are PDF points (1/72 inch), independent of screen density and accessibility text size.
 *
 * @property isSelectable False for the names over the chord diagrams, which are left out of the file's selectable text:
 *   read back by an import, a row of them would be a line of chords above the song's first line.
 * @property formatting The ranges of a lyric's or a comment's markup and their styles, as offsets into [text].
 *   They are drawn as spans of the one text, laid out once, so that the bidirectional algorithm sees the whole line and a
 *   right-to-left one keeps its order; the selectable text is written in [style] alone, since the importer would read a
 *   bold word that is a chord name back as a chord.
 * @property isDrawn False for a text that is only in the selectable text: engraved tablature is drawn as figures and
 *   rules, and its lines reach the text layer as the file has them, under the drawing.
 * @property hidden Offsets into [text] of characters that are only in the selectable text, their room left empty: the
 *   brackets of a chord among the words that a background stands in for.
 */
data class PrintText(
    val text: String,
    val x: Float,
    val y: Float,
    val style: PrintStyle,
    val isSelectable: Boolean = true,
    val formatting: List<ChordProLine.Lyrics.Formatting> = emptyList(),
    val isDrawn: Boolean = true,
    val hidden: List<Int> = emptyList(),
)

/** A filled rectangle, the way frames and bars are drawn; in PDF points like the texts, [gray] from 0 (black) to 255. */
data class PrintRule(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val gray: Int = 0,
)

/**
 * A rounded rectangle, the way a grid's bars and their repeat dots are drawn: filled in [fillGray] and outlined in
 * [strokeGray] [lineWidth] wide where either is given, in PDF points like the texts and grays from 0 (black) to 255.
 */
data class PrintBox(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val cornerRadius: Float = 0f,
    val fillGray: Int? = null,
    val strokeGray: Int? = null,
    val lineWidth: Float = 0f,
)

/** A chord diagram drawn into the [width] by [height] box at [x], [y], in PDF points like the texts. */
data class PrintDiagram(
    val geometry: ChordDiagramGeometry,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

/**
 * One staff system of an engraved ABC tune, the [system]-th of [drawing], its top left corner at [x], [y] and [scale]
 * points to its SVG unit, in PDF points like the texts, its chord symbols on backgrounds where it [hasChordBackgrounds].
 */
data class PrintNotation(
    val drawing: NotationDrawing,
    val system: Int,
    val x: Float,
    val y: Float,
    val scale: Float,
    val hasChordBackgrounds: Boolean = false,
)

/**
 * A picture drawn into the [width] by [height] box at [x], [y], in PDF points: the library's file [name], or a [drawing] the
 * song writes out itself, which has none.
 */
data class PrintImage(
    val name: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val drawing: SvgPicture? = null,
)

/**
 * What of a stroke drawn on a line of lyrics is on a row of it: through [points] in lyrics of [fontSize], seen from [left] to
 * [right] and from [top] to [bottom] alone, in PDF points like the texts.
 */
data class PrintMark(
    val tool: LyricMark.Tool,
    val color: LyricMark.Color,
    val points: List<Offset>,
    val fontSize: Float,
    val left: Float,
    val right: Float,
    val top: Float = Float.NEGATIVE_INFINITY,
    val bottom: Float = Float.POSITIVE_INFINITY,
) {
    fun movedBy(x: Float, y: Float) = copy(points = points.map { Offset(it.x + x, it.y + y) }, left = left + x, right = right + x, top = top + y, bottom = bottom + y)
}

/** What of [mark] is [piece], in lyrics of [fontSize]. */
internal fun PrintMark(mark: LyricMark, piece: StrokePiece, fontSize: Float) =
    PrintMark(mark.tool, mark.color, piece.points, fontSize, piece.left, piece.right, piece.top, piece.bottom)

/**
 * Everything on one page, in PDF points from its top left corner; the boxes are drawn first, then the rules, both under
 * the texts and the diagrams, and the pictures first of all; a highlighter's strokes under the texts, a pen's over them. A page
 * holding strokes is written in colour, one holding a picture in 256 grays, every other in sixteen ([PrintPixels]).
 */
data class PrintPage(
    val texts: List<PrintText>,
    val rules: List<PrintRule> = emptyList(),
    val boxes: List<PrintBox> = emptyList(),
    val diagrams: List<PrintDiagram> = emptyList(),
    val notations: List<PrintNotation> = emptyList(),
    val images: List<PrintImage> = emptyList(),
    val marks: List<PrintMark> = emptyList(),
)

/** The pages of one export, all of one size, which is the paper's in PDF points turned for the orientation. */
data class PrintDocument(
    val width: Float,
    val height: Float,
    val pages: List<PrintPage>,
)

/**
 * The words the layout prints, resolved by the export screen in the app's language, since the layout runs off the composition
 * where no string resource can be read.
 */
data class PrintLabels(
    val key: String,
    val transposition: String,
    val capo: String,
    val tempo: String,
    /** A tempo's value as the app writes it, [TEMPO_VALUE] standing for the number: "96 BPM". */
    val tempoValue: String,
    val time: String,
    val missing: String,
    /** The headings of the sections the file leaves unnamed, the viewer's own. */
    val sections: DefaultSectionLabels,
    /**
     * The line naming the instrument and the tuning the diagrams are drawn for ("Mandolin · Tuning: GDGD", "Tuning: Drop D"),
     * printed above every song's diagrams so that a sheet read by somebody who did not set it is not read for the wrong
     * strings: the instrument where it is not the guitar (the twelve-string is drawn as one) or the keyboard (whose
     * diagram says it), the tuning where it is not the standard one, and null where neither is named.
     */
    val chordTuning: String? = null,
    /** What a setlist's break nobody named is called in its running order. */
    val unnamedBreak: String = "",
    /** The heading over a song's suggested scales, the song details screen's own. */
    val scales: String? = null,
    /**
     * How a value is printed after its label ("Key: Am"), [LABELLED_LABEL] and [LABELLED_VALUE] standing for the two,
     * since where the colon goes and how it is spaced is the language's to say.
     */
    val labelledValue: String = "$LABELLED_LABEL: $LABELLED_VALUE",
    /**
     * A capo followed by the key of the shapes a song's chords are named by above it ("2 (Em shapes)"), [LABELLED_VALUE]
     * standing for the capo and [SHAPES_KEY] for the key: one value, so that an import reading the page back still finds
     * the capo in it.
     */
    val capoWithShapes: String = "$LABELLED_VALUE ($SHAPES_KEY shapes)",
    /**
     * A capo over chords named as they sound ("2 (chords as they sound)"), [LABELLED_VALUE] standing for the capo: one
     * value, so that an import reading the page back still finds the capo in it, and reads the chords as the shapes
     * played above it.
     */
    val capoSounding: String = "$LABELLED_VALUE (chords as they sound)",
    /** What a picture the library lacks prints as ("Image not found: photo.jpg"), [LABELLED_VALUE] standing for its name. */
    val imageNotFound: String = "Image not found: $LABELLED_VALUE",
    /** Whether the app's language, which these words are read in whatever the song's, is written from the right. */
    val isRightToLeft: Boolean = false,
) {
    /**
     * [value] after [label], as [labelledValue] puts it: set apart in a right-to-left language, since in a row set in a
     * left-to-right song's direction the colon would otherwise join the Latin value and the two would swap places.
     */
    fun labelled(label: String, value: String) = inAppDirection(labelledValue.replace(LABELLED_LABEL, label).replace(LABELLED_VALUE, value))

    /**
     * [text], in the app's words, set apart in a right-to-left language, and in any other among the lines of a right-to-left
     * song, so that the [songDirection] leaves its order alone.
     */
    fun inAppDirection(text: String, songDirection: WritingDirection? = null) = when {
        isRightToLeft -> "$RIGHT_TO_LEFT_ISOLATE$text$POP_ISOLATE"
        songDirection == WritingDirection.RIGHT_TO_LEFT -> "$LEFT_TO_RIGHT_ISOLATE$text$POP_ISOLATE"
        else -> text
    }

    /**
     * [line], of values from [labelled], as [inAppDirection] sets a text apart: in a right-to-left language each value is
     * already, and in any other the line is as one, since values set apart one by one would swap places in the song's direction.
     */
    fun labelledLine(line: String, songDirection: WritingDirection?) = if (isRightToLeft) line else inAppDirection(line, songDirection)

    /** [capo] followed by the key of the shapes played above it, as [capoWithShapes] puts it. */
    fun capoWithShapes(capo: String, key: String) = capoWithShapes.replace(LABELLED_VALUE, capo).replace(SHAPES_KEY, key)

    /** [capo] over chords named as they sound, as [capoSounding] puts it. */
    fun capoSounding(capo: String) = capoSounding.replace(LABELLED_VALUE, capo)

    /** The sentence a picture called [name] the library lacks prints as, see [imageNotFound]. */
    fun imageNotFound(name: String) = imageNotFound.replace(LABELLED_VALUE, name)
}

/** What [PrintLabels.tempoValue] holds in place of the number. */
const val TEMPO_VALUE = "\u0001"

/** What [PrintLabels.labelledValue] holds in place of the label. */
const val LABELLED_LABEL = "\u0002"

/** What [PrintLabels.labelledValue] holds in place of the value. */
const val LABELLED_VALUE = "\u0003"

/** What [PrintLabels.capoWithShapes] holds in place of the key of the shapes. */
const val SHAPES_KEY = "\u0004"
