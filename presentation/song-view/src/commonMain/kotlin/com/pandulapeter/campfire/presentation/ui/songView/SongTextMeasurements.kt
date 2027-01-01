/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.TextUnit
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.svg.SvgPicture
import com.pandulapeter.campfire.presentation.ui.songLayout.GridBarLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.GridMetrics
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.gridBarLinesOf
import com.pandulapeter.campfire.presentation.ui.svg.SvgPaint
import com.pandulapeter.campfire.presentation.ui.svg.SvgPainter

/**
 * What the chorded lines of the song pages have had measured, shared between them because they keep asking for the
 * same things: a song has a handful of chord names and hundreds of lines carrying them, a repeated verse or a
 * recalled chorus is the same fragments again, and the height of a line and the width of the padding are the
 * same for all of them.
 *
 * It lives for as long as the measurer and the three styles do - which is everything a width depends on: the
 * styles carry the text size, the measurer is built with the density, the layout direction, the locales, and the font
 * resolver - and deliberately not for as long as the song, or even the page, does: [SongTextMeasurementsHolder] keeps
 * it app-wide by those, so every song opened at one text size shares it. A transposition renames the chords and leaves
 * the lyrics alone, so the fragment widths it measured before are the ones it needs after.
 *
 * The runs of tablature and grids are kept here too: a run is drawn as several chunks the section may be cut
 * between, and every chunk of a run shares its one set of rows (and its one alignment of bars) rather than wrapping and
 * measuring the whole run again for itself.
 *
 * None of this is state: it is filled in by whoever asks first, and the answers never change.
 */
internal class SongTextMeasurements(
    val textMeasurer: TextMeasurer,
    private val lyricsStyle: TextStyle,
    private val chordStyle: TextStyle,
    private val annotationStyle: TextStyle,
) {

    /** The height of one line of lyrics, which a chorded line is taller than by the height of its chords. */
    val lyricsLineHeight by lazy(LazyThreadSafetyMode.NONE) {
        textMeasurer.measure(AnnotatedString(LINE_HEIGHT_SAMPLE), lyricsStyle).size.height
    }

    /** The height of the text of one line of lyrics, without the leading its style's line height adds around it. */
    val lyricsTextHeight by lazy(LazyThreadSafetyMode.NONE) {
        textMeasurer.measure(AnnotatedString(LINE_HEIGHT_SAMPLE), lyricsStyle.copy(lineHeight = TextUnit.Unspecified)).size.height
    }

    /**
     * The width of one [PADDING] character, which the lyrics under a chord wider than they are get filled up with, and which
     * the room for a picture is made of. Taken from a run of them: a layout is a whole number of pixels wide, and one
     * character rounded up is so much too wide on a screen of one pixel to the dp that a picture's room fell short of it.
     */
    val paddingWidth by lazy(LazyThreadSafetyMode.NONE) { measureFragment(PADDING.toString().repeat(PADDING_SAMPLE)) / PADDING_SAMPLE }

    /** How far over its baseline a line of lyrics reaches, without the leading its style's line height adds. */
    val lyricsAscent by lazy(LazyThreadSafetyMode.NONE) {
        textMeasurer.measure(AnnotatedString(LINE_HEIGHT_SAMPLE), lyricsStyle.copy(lineHeight = TextUnit.Unspecified)).firstBaseline
    }

    /** The room of a line of lyrics around words standing on [baseline], the room its style's line height adds shared out evenly. */
    fun lyricsRowAround(baseline: Float): ClosedFloatingPointRange<Float> {
        val top = baseline - lyricsAscent - (lyricsLineHeight - lyricsTextHeight) / 2f
        return top..top + lyricsLineHeight
    }

    private val svgPainter by lazy(LazyThreadSafetyMode.NONE) { SvgPainter(textMeasurer, lyricsStyle.fontFamily) }
    private val svgPaints = HashMap<SvgPicture, SvgPaint>()
    private val chordLayouts = HashMap<String, TextLayoutResult>()
    private val annotationLayouts = HashMap<String, TextLayoutResult>()
    private val markLayouts = HashMap<String, TextLayoutResult>()
    private val markStyle by lazy(LazyThreadSafetyMode.NONE) { annotationStyle.copy(fontStyle = FontStyle.Normal) }
    private val fragmentWidths = HashMap<String, Float>()
    private val tabRows = HashMap<TabRunKey, TabRows>()
    private val gridLayouts = HashMap<Pair<List<ChordProLine>, RunStyles>, GridBarLayout>()
    private val gridTexts = HashMap<Pair<String, TextStyle>, TextLayoutResult>()

    /**
     * The laid out name of [chord], which is drawn as it is: the colour is given where it is drawn. A chord row's mark is
     * an annotation set upright, since a slanted bar line reads as a slash (`|: Am G :|` as "/: Am G :/").
     */
    fun chordLayout(chord: ChordProLine.Lyrics.Chord) = when {
        chord.isMark -> markLayouts.bounded().getOrPut(chord.name) { textMeasurer.measure(AnnotatedString(chord.name), markStyle) }
        chord.isAnnotation -> annotationLayouts.bounded().getOrPut(chord.name) {
            textMeasurer.measure(AnnotatedString(chord.name), annotationStyle)
        }
        else -> chordLayouts.bounded().getOrPut(chord.name) { textMeasurer.measure(AnnotatedString(chord.name), chordStyle) }
    }

    /** [picture] ready to draw, once for all the places it is repeated at. */
    fun svgPaint(picture: SvgPicture) = svgPaints.boundedTo(MAX_SVG_PAINTS).getOrPut(picture) { svgPainter.paint(picture) }

    /** The width of a piece of lyrics. Only the number is kept, since nothing is ever drawn from this layout. */
    fun fragmentWidth(fragment: String) = fragmentWidths.bounded().getOrPut(fragment) { measureFragment(fragment) }

    /**
     * The rows of the tab run of [lines] in [styles], its chord names in [notation], one for every chunk the run is drawn
     * as, wrapped as preformatted text whatever its lines look like where [isPreformatted] (see [TabRows]).
     */
    fun tabRows(lines: List<String>, styles: RunStyles, notation: ChordNotation, isPreformatted: Boolean = false) =
        tabRows.boundedTo(MAX_TAB_RUNS).getOrPut(TabRunKey(lines, styles, notation, isPreformatted)) {
            TabRows(lines, styles, textMeasurer, notation, isPreformatted)
        }

    /**
     * The bars of the grid run [run] in [styles], their columns measured once for every chunk the run is drawn as, so that
     * its lines stay in columns and break after the same bar; its [GridBarLayout.width] is what a right-to-left song
     * moves the run to its line end by ([atLineEnd]).
     */
    fun gridLayout(run: List<ChordProLine>, styles: RunStyles) = gridLayouts.boundedTo(MAX_TAB_RUNS).getOrPut(run to styles) {
        val sample = gridText(LINE_HEIGHT_SAMPLE, styles.chord)
        GridBarLayout(
            lines = gridBarLinesOf(run.filterIsInstance<ChordProLine.Grid>().map { it.tokens }),
            metrics = GridMetrics(em = gridText(EM_SAMPLE, styles.chord).size.width.toFloat(), textHeight = sample.size.height.toFloat()),
            labelWidth = { gridText(it, styles.chord).size.width.toFloat() },
            textWidth = { gridText(it, styles.text).size.width.toFloat() },
        )
    }

    /** A chord name, a sign, or a label of a drawn grid laid out in [style], which it is drawn from as it is measured. */
    fun gridText(text: String, style: TextStyle) = gridTexts.boundedTo(MAX_MEASURED_TEXTS).getOrPut(text to style) {
        textMeasurer.measure(AnnotatedString(text), style)
    }

    private fun measureFragment(fragment: String) = textMeasurer.measure(AnnotatedString(fragment), lyricsStyle).size.width.toFloat()

    /**
     * The editor's Visual pane draws for as long as the editor is open and sees every fragment that is ever typed, so a
     * map that only grew would grow for the whole session. Starting over costs one measurement of whatever is
     * still on screen, which is what opening the page cost.
     */
    private fun <T> HashMap<String, T>.bounded() = boundedTo(MAX_MEASURED_TEXTS)

    private fun <K, V> HashMap<K, V>.boundedTo(max: Int) = also { if (size >= max) clear() }

    /** The styles are part of the key, since the ones a run is drawn in are none of the three this is keyed by. */
    private data class TabRunKey(val lines: List<String>, val styles: RunStyles, val notation: ChordNotation, val isPreformatted: Boolean)
}

internal const val LINE_HEIGHT_SAMPLE = "X"

private const val EM_SAMPLE = "M"

/** How many characters [SongTextMeasurements.paddingWidth] is taken from: more than any picture's room holds in a column of a phone. */
private const val PADDING_SAMPLE = 100

private const val MAX_MEASURED_TEXTS = 4096

private const val MAX_SVG_PAINTS = 32

/** A song has a handful of runs; the bound is for the editor's Visual pane, which makes a new run on every keystroke typed into one. */
internal const val MAX_TAB_RUNS = 64
