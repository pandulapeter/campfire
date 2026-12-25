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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLetter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isLatinChordBeyondNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.parentheses
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.metadata
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.clean
import com.pandulapeter.campfire.chordpro.edit.ChordProLiteralText
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.pageSong.PageLineScores
import kotlin.math.roundToInt

/** Deterministic, conservative conversion of positioned chord sheets to ordinary ChordPro. */
public object ChordSheetConverter {
    /** Single-chord cells are unambiguous in alternating rows of a Word chord grid. */
    public fun isChordLine(text: String): Boolean = ChordSheetChordWords.rowTokens(text).let { words ->
        words.any { chord(it.text) } && words.all { chord(it.text) || furniture(it.text) }
    }
    /**
     * Returns one text per conservatively detected song. Existing ChordPro is returned untouched, including
     * [ChordSheet.originalText] where supplied. Other prose is escaped so it cannot become ChordPro markup.
     * The caller supplies Unicode NFC normalization; this dependency-free module has no platform normalizer.
     *
     * @param guessesTitle false for a caller that knows the song's title from elsewhere (another app's field): the first
     * lines are then read as the song's lines, the title and the credit under it included.
     * @param pageScores the page model's scores of the document's lines ([ChordSheetPageLines]), by which each song is
     * cropped to its lines before it is converted ([ChordSheetSongCrop]); null converts every line.
     * @param knownTitle the title and artist a caller read from elsewhere (a page's header), which a line before the song
     * restating them is left out by, as one restating the title the sheet's own first lines name is.
     * @param knownArtist who performs the song where the caller knows it, so that a credit of anyone else for writing it is only that.
     * @param detailLines the lines, by their index among all the sheet's, a caller knows to be about the song ([ChordSheetDetailLines]).
     * @param isPage the text is a web page's, read by the app: a site printing chords in brackets among the words may
     * write its labels, tabs, and chord rows as any other does ([isMixed]). Those are converted then, and the chords in
     * brackets stay where they are ([Rendered.hasInlineChords]).
     */
    public fun convert(
        sheet: ChordSheet,
        normalize: (String) -> String = { it },
        guessesTitle: Boolean = true,
        pageScores: List<PageLineScores>? = null,
        knownTitle: PageTitle? = null,
        detailLines: Set<Int> = emptySet(),
        knownArtist: String? = null,
        isPage: Boolean = false,
    ): List<String> {
        fun isKept(text: String) = isWritten(text) && !(isPage && isMixed(text.lines()))
        sheet.originalText?.takeIf(::isKept)?.let { return listOf(it) }
        val hasInlineChords = isPage && sheet.originalText?.let { isWritten(it) || holdsInlineChords(it) } == true
        val firstLines = sheet.pages.runningFold(0) { count, page -> count + page.lines.size }
        val pages = sheet.pages.mapIndexed { pageIndex, page ->
            ChordSheetMarginLabels.split(ChordSheetHeaderParts.split(page.lines)).map { placed ->
                val origin = firstLines[pageIndex] + placed.origin
                render(placed.line, normalize).copy(isMarginLabel = placed.isMarginLabel, isHeaderPart = placed.isHeaderPart, origin = origin, isDetail = origin in detailLines, hasInlineChords = hasInlineChords)
            }
        }
        val all = pages.flatten()
        if (sheet.originalText == null && isPrintedChordPro(all)) return listOf(all.joinToString("\n") { it.text })
        val isWrittenInline = sheet.originalText == null && ChordSheetInlineBrackets.areWrittenIn(all)
        val profile = ChordSheetProfile.of(all.map { it.source })
        val spelling = ChordSheetSpellings.of(all)
        val cuts = ChordSheetSongSplit.cuts(pages.map { splitLines(it, profile, spelling) }, profile)
        val groups = mutableListOf<MutableList<Rendered>>()
        pages.forEachIndexed { pageIndex, page ->
            page.forEachIndexed { lineIndex, line ->
                val place = ChordSheetSongSplit.Place(pageIndex, lineIndex)
                if (groups.isEmpty() || place in cuts.opens) groups += mutableListOf<Rendered>()
                if (place in cuts.dropped) return@forEachIndexed
                val parts = if (place in cuts.titles) ChordSheetHeaderParts.titleParts(line.source) else emptyList()
                val title = if (parts.size > 1) line.renderedAs(parts.first().line, normalize) else line
                groups.last() += (cuts.numbers[place]?.let { length -> withoutNumber(title, length) } ?: title).copy(isSongTitle = place in cuts.titles)
                parts.drop(1).mapTo(groups.last()) { line.renderedAs(it.line, normalize).copy(isFromLabel = !it.isHeaderPart, isHeaderPart = it.isHeaderPart) }
            }
        }
        // The model learned to see one song on a page: in a book it reads most of the others as clutter, verses and titles alike.
        // A web page cut at its own headings is no book, and there it finds the song.
        val isBook = cuts.titles.isNotEmpty()
        val songs = groups.map { if (isBook) it else ChordSheetSongCrop.cropped(it, pageScores) }
        val kept = ChordSheetContents.songs(songs, firstLines, profile.bodySize)
        // A short song may not show how its chords are written, which the others of its book do.
        val writing = if (kept.size > 1) ChordSheetWriting.of(kept) else null
        return kept
            .map { song ->
                val lines = ChordSheetStaves.hyphenated(song)
                val read = if (sheet.originalText == null) ChordSheetInlineBrackets.read(lines, isWrittenInline) else ChordSheetBracketedRows.unbracketed(lines)
                val rows = ChordSheetChordsBehind.split(read, isBook = writing?.isBehindWords == true, opensWithTitle = guessesTitle && (!isBook || read.any { it.isSongTitle })).let { rows -> if (writing == null) rows else rows.map { it.copy(writing = writing) } }
                val tidied = ChordSheetLooseRows.tidied(ChordSheetRomanChords.named(rows), writing)
                val details = ChordSheetDetailLines.settled(ChordSheetSiteDetails.withValuesJoined(tidied))
                normalize(details.withNotes(convertSong(expandLabels(withoutInjections(singleSpaced(details.lines))), guessesTitle, profile, knownTitle, knownArtist)))
            }.filter { it.isNotBlank() }
    }

    private fun singleSpaced(lines: List<Rendered>) = ChordSheetStaves.closedUp(ChordSheetLineSpacing.singleSpaced(lines, chordCandidates(lines)))

    /**
     * The lines a lyrics site puts into a copy of its page, Genius's "You might also like" and the "12Embed" its
     * share count ends one with, glued to the last lyric where the copy lost the line break, and a chord site's chrome
     * around the song ([ChordSheetSiteDetails.withoutChrome]) with the list of the chords it plays ([ChordSheetChordList]).
     * Only a song is read for them: a poem may well end in "Embed".
     */
    private fun withoutInjections(lines: List<Rendered>): List<Rendered> {
        if (!LineKinds.hasStructure(lines, chordCandidates(lines))) return lines
        val kept = ChordSheetChordList.withoutList(ChordSheetSiteDetails.withoutChrome(lines))
        val last = kept.indexOfLast { it.text.isNotBlank() }
        return kept.mapIndexedNotNull { index, line ->
            when {
                line.text.trim().equals("You might also like", ignoreCase = true) -> null
                index != last -> line
                embed.matches(line.text.trim()) -> null
                else -> gluedEmbedStart(line.text)?.let { end ->
                    line.copy(text = line.text.substring(0, end), positions = line.positions.copyOf(end))
                } ?: line
            }
        }
    }

    /**
     * Lines of plain [text] pasted into a song that already has its header, read the way [convert] reads a sheet: chord
     * rows set into the lyric rows under them (a chord row with no lyrics under it bracketed on a line of its own),
     * headings such as "Verse 1:" made sections, tablature put in its environment, and the rest escaped so it cannot
     * become markup. What only a whole song has is left out: no title or credit is guessed from the first lines, and a
     * line naming a capo, a key or a tempo stays a line of text rather than becoming the song's header in its middle.
     * Null where [text] is ChordPro already or has neither a chord row to set nor a bracketed heading (`[Verse]`, which
     * ChordPro would read as a chord), which is when there is nothing to convert.
     */
    public fun convertFragment(text: String, normalize: (String) -> String = { it }): String? {
        if (isChordPro(text)) return null
        val lines = expandLabels(ChordSheetLooseRows.tidied(ChordSheetChordsBehind.split(ChordSheetBracketedRows.unbracketed(ChordSheetStaves.hyphenated(ChordSheet.ofPlainText(text).pages.single().lines.map { render(it, normalize) })), opensWithTitle = false)))
        val candidates = chordCandidates(lines)
        val features = LineFeatures.of(lines)
        val kinds = LineKinds.of(lines, features, candidates).map { if (it == LineKind.METADATA) LineKind.LYRIC else it }
        // A bracketed heading pasted as it is would read as a chord, so it is reason enough to convert lyrics with no chords.
        if (LineKind.CHORD !in kinds && kinds.indices.none { kinds[it] == LineKind.SECTION && lines[it].text.trimStart().startsWith('[') }) return null
        // The line breaks the paste ends with are kept after the section it opened rather than inside it, so that what
        // follows the paste in the song is not pulled into the section, nor the section given an empty last line.
        val trailingBlanks = kinds.takeLastWhile { it == LineKind.BLANK }.size
        val body = lines.size - trailingBlanks
        return (
            SongWriter.write(
                SongStructure.of(
                    lines = lines.take(body),
                    features = features.take(body),
                    kinds = kinds.take(body),
                    candidates = candidates.take(body),
                    omitted = emptySet(),
                    changes = emptyMap(),
                    convertParentheses = convertsParentheses(lines),
                ),
            ) + List(trailingBlanks) { "" }
            ).joinToString("\n")
    }

    /**
     * Lines of plain [text] a format marks itself (OpenSong's `.` rows), with the rows at [chordRows] (line indexes) set
     * into the lyric line under each the way [convertFragment] sets a chord row, or bracketed on a line of their own
     * where no lyric follows. Nothing is guessed: no other line is taken for chords, a heading, metadata, or tablature.
     * A word among a marked row's chords is a note over the lyric, and a marked row of more words than chords stays a
     * line of text ([ChordSheetMarkedRows]). Every line that is not set is escaped, as [ChordSheetLyrics.escaped] does.
     */
    public fun setChordRows(text: String, chordRows: Set<Int>, normalize: (String) -> String = { it }): String {
        val lines = ChordSheet.ofPlainText(text).pages.single().lines.mapIndexed { index, line ->
            render(if (index in chordRows) ChordSheetMarkedRows.withNotes(line) else line, normalize)
        }
        val candidates = lines.map(::chordTokens)
        val kinds = lines.indices.map { index ->
            when {
                lines[index].text.isBlank() -> LineKind.BLANK
                index in chordRows && candidates[index] != null -> LineKind.CHORD
                else -> LineKind.LYRIC
            }
        }
        val parts = SongStructure.of(lines, LineFeatures.of(lines), kinds, candidates, omitted = emptySet(), changes = emptyMap(), convertParentheses = false)
        return SongWriter.write(parts).joinToString("\n")
    }

    /** Primitive storage keeps an allowed large text file from allocating one boxed Double per character. */
    private class Positions(capacity: Int) {
        private var values = DoubleArray(capacity.coerceAtLeast(16))
        private var size = 0
        fun add(value: Double) {
            if (size == values.size) values = values.copyOf(values.size + values.size / 2)
            values[size++] = value
        }
        fun take(count: Int) = if (count == values.size) values else values.copyOf(count)
    }

    /** The text of [line], spaced by where its words stand. */
    internal fun render(line: ChordSheet.Line, normalize: (String) -> String): Rendered {
        val text = StringBuilder()
        val positions = Positions(line.spans.sumOf { it.text.length })
        val bidi = if (line.spans.any { it.pieces.isNotEmpty() }) ChordSheetBidiAnchors.Builder() else null
        var previous: ChordSheet.Span? = null
        for (span in line.spans) {
            val value = normalize(clean(span.text))
            if (value.isEmpty()) continue
            // A span is as wide as the columns its clusters take, a mark none and a wide character two, so a lyric whose
            // syllables are several characters each has every character drawn where its syllable starts.
            val columns = ChordSheetColumns.offsetsOf(value)
            val width = ((span.end - span.start) / columns[value.length].coerceAtLeast(1)).coerceAtLeast(0.01)
            previous?.let { before ->
                val gap = span.start - before.end
                // The font size keeps letter spacing out of it: a PDF positions every glyph on its own, and a narrow
                // one's own advance is less than the extra space a document may put between all of its letters.
                if ((gap > maxOf(width * 0.3, span.size * 0.15) || span.start == before.start && chord(value) && chord(before.text)) && text.lastOrNull() != ' ' && value.first() != ' ') {
                    val count = if (span.isMonospace) (gap / width).roundToInt().coerceIn(1, 1000) else 1
                    repeat(count) { index ->
                        text.append(' ')
                        positions.add(before.end + index * width)
                        bidi?.gap()
                    }
                }
            }
            // A span written in reading order over glyphs drawn otherwise has its characters where its glyphs are.
            val drawn = ChordSheetBidiAnchors.starts(span, value)
            value.forEachIndexed { index, c -> text.append(c); positions.add(drawn?.get(index) ?: (span.start + columns[index] * width)) }
            bidi?.span(span, { c, before, after -> clean(c, before, after) }, value, ((span.end - span.start) / value.length).coerceAtLeast(0.01))
            previous = span
        }
        val result = text.toString().trimEnd()
        return Rendered(result, positions.take(result.length), line, bidi = bidi?.build())
    }

    /**
     * A file that holds a single directive ChordPro defines, or a chord in brackets written against the syllable it is
     * sung on (`[G]Hello`), is ChordPro: neither occurs in a chord-over-lyrics sheet or in prose, and treating such a
     * file as prose would escape every chord in it. Brackets that stand apart from the words only count in a majority
     * of the lines, since a `[C]` in prose is as likely a footnote or an annotation. The ChordPro program's own text
     * export ([ChordProTextExport]) holds a directive and is no ChordPro. Pasted text is judged by it too, so that a
     * ChordPro paste keeps its chords where a chord sheet would be converted.
     *
     * Rows of bracketed chords spaced over the lyrics are ChordPro here, since the editor asks before it moves them
     * into the lyrics; [convert], which nobody is asked by, reads a text of them as the chord sheet it is.
     */
    public fun isChordPro(text: String): Boolean = isChordPro(text, countOverLyrics = { 0 })

    /** Whether [text] is ChordPro [convert] hands back as it is, a web page aside: [isChordPro], and no sheet of bracketed chord rows. */
    public fun isWritten(text: String): Boolean = isChordPro(text, ChordSheetBracketedRows::countOverLyrics)

    /**
     * Whether a document of [lines] is a ChordPro file's own text printed out: one that names its song in a directive, or
     * writes many. A book of songs may hold a line in braces (`{c}`), and one of chords in brackets among the words is laid
     * out as any other ([ChordSheetInlineBrackets]).
     */
    private fun isPrintedChordPro(lines: List<Rendered>): Boolean {
        val directives = lines.map { it.text.trim() }.filter(ChordProDirectives::isKnownDirective)
        if (directives.isEmpty()) return false
        return (directives.any(titleDirective::containsMatchIn) || directives.size * MOST_LINES_PER_DIRECTIVE >= lines.count { it.text.isNotBlank() }) &&
            !ChordProTextExport.isExport(lines.joinToString("\n") { it.text })
    }

    private fun isChordPro(text: String, countOverLyrics: (List<String>) -> Int): Boolean {
        if (ChordProTextExport.isExport(text)) return false
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.any { line ->
                ChordProDirectives.isKnownDirective(line.trim()) || ChordProDirectives.brackets(line).any {
                    it.content.none(Char::isWhitespace) && isChordOrLatinName(it.content) &&
                        line.getOrNull(it.range.last + 1)?.let { next ->
                            next in 'A'..'Z' || next in 'a'..'z' || next in '\u00c0'..'\u024f' || next in '\u0370'..'\u04ff'
                        } == true
                }
            }) return true
        val inline = lines.count { line -> ChordProDirectives.brackets(line).any { chord(it.content) } }
        if (inline == 0 || inline * 2 < lines.size) return false
        return (inline - countOverLyrics(text.lines())) * 2 >= lines.size
    }

    /**
     * ChordPro [text] that names its song in plain lines on top rather than in directives, with those lines written as its
     * header ([ChordProPlainHeader]), and any other text as it is.
     */
    public fun withPlainHeader(text: String): String = if (isChordPro(text)) ChordProPlainHeader.written(text) ?: text else text

    /**
     * Whether [text], a page's or cut from one, holds a song with its chords in brackets among the words, two lines of it
     * at least and no fewer than its chord rows.
     */
    private fun holdsInlineChords(text: String): Boolean {
        val lines = text.lines()
        val inline = lines.count { line -> ChordProDirectives.brackets(line).let { found -> found.any { chord(it.content) } && line.length > found.sumOf { it.range.count() + 1 } } }
        return inline >= 2 && inline >= lines.count(::isChordLine)
    }

    /**
     * Whether [lines], a page's with chords in brackets among its words, hold parts of a chord sheet beside them: a chord
     * row, a tab, or a heading no sung line would be. One with a directive is somebody's ChordPro all the same.
     */
    private fun isMixed(lines: List<String>) = lines.none { ChordProDirectives.isKnownDirective(it.trim()) } &&
        (lines.any { it.isNotBlank() && (isChordLine(it) || ChordSheetHeadings.parse(it)?.isAmbiguous == false) } || ChordSheetStaves.tabStrings(lines).any { it })

    internal fun showsInlineChords(line: Rendered) = line.hasInlineChords && ChordProDirectives.brackets(line.text).any { chord(it.content) }

    /** Whether [text] is a row of chords, the notes a songbook prints among them included. */
    internal fun isChordRow(text: String) = chordRow(text) != null

    /** Whether [text] is what a song is made of besides its words: a row of chords, a section's heading, or a field with its value. */
    public fun isSongPart(text: String): Boolean = isChordRow(text) || isHeading(text) || metadata(text) != null

    /** A heading that is one without the lines around it to tell, which is what a single line can be judged by. */
    internal fun isHeading(text: String) = ChordSheetHeadings.parse(text)?.isAmbiguous == false

    /**
     * Splits a heading's label from the chord row written after it on its line, `Verse 1: G D Em C` or
     * `[Intro] G D Em C`, a known heading with no colon too before two chords or more (`Intro Em D G`), and any short label in
     * square brackets that is no chord. The row is the section's progression, so it stays a line of its own rather than
     * being set by its columns into the lyric under it.
     */
    private fun expandLabels(lines: List<Rendered>): List<Rendered> = lines.flatMapIndexed { index, line ->
        val colon = line.text.indexOf(':')
        val bracket = line.text.indexOf(']').takeIf { line.text.trimStart().startsWith('[') && line.text.getOrNull(it + 1) == ' ' } ?: -1
        val group = line.text.indexOf(')').takeIf { line.text.trimStart().startsWith('(') } ?: -1
        // The colon is passed with the label, since a word that is also sung, "Hook: C G", is a heading by it.
        val end = when {
            colon > 0 && '|' !in line.text.substring(0, colon) && isHeading(line.text.substring(0, colon + 1)) -> colon
            group > 0 && isHeading(line.text.substring(0, group + 1)) -> group + 1
            bracket > 0 && LineKinds.isBracketedHeading(line.text.substring(0, bracket + 1)) -> bracket + 1
            else -> bareLabelEnd(line)?.takeUnless { isOverStaff(lines, index) } ?: return@flatMapIndexed listOf(line)
        }
        val after = if (end == colon) colon + 1 else end
        val rest = line.copy(text = line.text.substring(after), positions = line.positions.copyOfRange(after, line.positions.size), isFromLabel = true, bidi = null)
        if (chordTokens(rest) != null) listOf(line.copy(text = line.text.substring(0, end), positions = line.positions.copyOf(end)), rest) else listOf(line)
    }

    /** Whether the next line written under [index] is a tab's string. */
    private fun isOverStaff(lines: List<Rendered>, index: Int) = (index + 1..lines.lastIndex).firstOrNull { lines[it].text.isNotBlank() }?.let { "--" in lines[it].text } == true

    /** Where a heading written straight before a row of two chords or more ends on its [line], or null where there is none; a row over a staff names its bars. */
    private fun bareLabelEnd(line: Rendered): Int? {
        val words = tokens(line.text)
        val end = words.drop(1).take(MAX_LABEL_WORDS).firstOrNull { rowChord(it.text) || furniture(it.text) }?.takeIf { rowChord(it.text) }?.index ?: return null
        if (chordRow(line.text.substring(end))?.tokens?.let { row -> row.count { rowChord(it.text) } >= 2 } != true) return null
        return end.takeIf { isHeading(line.text.substring(0, end)) }
    }

    /** The [part] of this line as a line of its own at its place. */
    private fun Rendered.renderedAs(part: ChordSheet.Line, normalize: (String) -> String) = render(part, normalize).copy(origin = origin, isDetail = isDetail, hasInlineChords = hasInlineChords)

    /** The [line] without the [length] characters after its leading blanks that number its song in a songbook. */
    private fun withoutNumber(line: Rendered, length: Int): Rendered {
        val start = line.text.indexOfFirst { !it.isWhitespace() }
        // A title cut off its chords (`12)    G  D`) ends before the blanks counted behind its number do.
        val end = minOf(start + length, line.text.length)
        return line.copy(text = line.text.substring(0, start) + line.text.substring(end), positions = line.positions.copyOf(start) + line.positions.copyOfRange(end, line.positions.size), bidi = null)
    }

    /**
     * Whether [text] names what follows it and says its chords (`Interlude: G D`) or is mostly chords, some of them run together (`D A D GD`).
     */
    private fun isLabelOrChords(text: String): Boolean {
        val words = tokens(text.substringAfterLast(':'))
        val chords = words.count { rowChord(it.text) }
        return chords > 0 && if (':' in text) chords * 2 >= words.size else chords > 2 && chords * 3 >= words.size * 2 && !words.all { isBareLatinNote(it.text) }
    }

    /** The [page]'s lines for [ChordSheetSongSplit], which asks whether a line is a title by its type only of the page's first. */
    private fun splitLines(page: List<Rendered>, profile: ChordSheetProfile, spelling: ChordSheetSpelling?): List<ChordSheetSongSplit.Line> {
        val lead = page.indexOfFirst { it.text.isNotBlank() }
        return page.mapIndexed { index, line ->
            val isChordRow = line.text.isNotBlank() && (chordTokens(line) != null ||
                spelling != null && ChordSheetLooseRows.isReadable(line) && ChordSheetLooseRows.read(line.text, spelling = spelling)?.let { row -> row.chords > 1 && row.words.distinctBy { it.text }.size > 1 } == true)
            // What a book prints far behind a title says nothing of it.
            val title = ChordSheetHeaderParts.titleAndTail(line.source).first().takeIf { !isChordRow && PlacedLine.text(it.spans).count(Char::isLetter) > 1 } ?: line.source
            val text = if (title === line.source) line.text else clean(PlacedLine.text(title.spans))
            val isTitleShaped = text.isNotBlank() && !isChordRow && !line.isMarginLabel && !isHeading(text) && !isLabelOrChords(text) && metadata(text) == null
            ChordSheetSongSplit.Line(text.trim(), title, isChordRow, isTitleShaped, isTitleShaped && index == lead && SongHeader.isTitle(line, page, profile))
        }
    }

    private fun convertSong(lines: List<Rendered>, guessesTitle: Boolean, profile: ChordSheetProfile, knownTitle: PageTitle?, knownArtist: String?): String {
        val candidates = chordCandidates(lines)
        val convertParentheses = convertsParentheses(lines)
        val features = LineFeatures.of(lines)
        val kinds = LineKinds.of(lines, features, candidates)
        val styled = lines.any { line -> !isChordLine(line.text) && line.source.spans.any { (it.isBold || it.isRaised) && chord(it.text.trim()) } }
        if (kinds.none { it.isSongStructure } && !convertParentheses && !styled && lines.none(::showsInlineChords)) {
            // With no chord or heading to tell the song by, a line is read as a detail only where the caller says it is one.
            val details = SongHeader.fields(lines, features, kinds.mapIndexed { index, kind -> if (lines[index].isDetail) kind else LineKind.LYRIC })
            // A book's own title needs no chords to be one. What stands under it may as well be sung as its credit.
            val title = if (guessesTitle && lines.any { it.isSongTitle }) SongHeader.title(lines, kinds, profile).withoutCredit() else SongHeader.noTitle
            val text = lines.filterIndexed { index, _ -> index !in details.omitted && index !in title.omitted }.map { ChordProLiteralText.escape(it.text) }
            return collapse(SongHeader.entries(title, details.entries, knownArtist).distinct().let { if (it.isEmpty()) text else it + "" + text })
        }
        val fields = SongHeader.fields(lines, features, kinds)
        val title = if (guessesTitle) SongHeader.title(lines, kinds, profile) else SongHeader.noTitle
        val header = SongHeader.entries(title, fields.entries, knownArtist)
        val named = knownTitle ?: PageTitle(headerEntry(header, "title") ?: "", headerEntry(header, "artist"))
        val restated = if (named.title.isBlank()) emptySet() else ChordSheetTitles.restated(lines, kinds, named.title, named.artist, title.omitted)
        val omitted = fields.omitted + title.omitted + restated
        val definitions = ChordSheetDefinitions.definitions(
            lines = lines.map { it.text },
            // A shape in parentheses after its chord reads as a chord row with a note, `D7 (x-x-0-2-1-2)`.
            candidates = kinds.indices.filter { (kinds[it] == LineKind.LYRIC || kinds[it] == LineKind.CHORD) && it !in omitted },
        )
        val song = SongStructure.Song(
            // A credit printed both under the title and as a labelled line names the song once.
            header = (header + definitions.defines.values).distinct(),
            parts = SongStructure.of(lines, features, kinds, candidates, omitted + definitions.defines.keys + definitions.dropped, fields.changes, convertParentheses),
        )
        val output = SongWriter.write(song)
        // The key lines after the header and the blank line under it are the key changes the body writes.
        val keyChanges = output.drop(if (song.header.isEmpty()) 0 else song.header.size + 1).count { it.startsWith("{${ChordProVocabulary.KEY}: ") }
        return asCapoChart(collapse(output), fields.soundingCapo, keyChanges)
    }

    /**
     * The rows that may be chords. A row of bare note words is as likely a sung "La la la" as a row of major chords, so
     * it counts as chords only in a sheet whose other rows show it is written in Latin, or where its words stand apart
     * the way chords are set over the syllables they fall on, which a sung line never is. Names parted by commas right
     * under a label that is no heading (`Key:` over `C, Am`) are its value.
     */
    internal fun chordCandidates(lines: List<Rendered>): List<List<Token>?> {
        val hasLatinChords = lines.any { line -> line.writing?.isLatin == true || tokens(line.text).any { isLatinChordBeyondNote(it.text) } }
        val rows = lines.map(::chordTokens)
        // A row of bare capitals typed one space apart is as likely a lettered list ("A B C D"); a chord beyond a bare
        // letter elsewhere, or a heading, says the sheet is a song. Measured rows (a PDF's, a Word document's) are
        // spaced by their glyphs' positions rather than their text, so the guard reads character columns only.
        val hasRicherChords = rows.any { row -> row?.any { rowChord(it.text) && !isBareLetter(it.text) } == true }
        val hasHeading = lines.any { ChordSheetHeadings.parse(it.text) != null }
        return rows.mapIndexed { index, row ->
            if (lines[index].isBehindWords) return@mapIndexed row
            row?.takeUnless { it.isNotEmpty() && !hasLatinChords && !isPositioned(it) && it.filter { word -> rowChord(word.text) }.all { word -> isBareLatinNote(word.text) } }
                ?.takeUnless {
                    !hasRicherChords && !hasHeading && it.size >= 2 && isCharacterColumns(lines[index]) && !isPositioned(it) &&
                        it.all { word -> isBareLetter(word.text) }
                }
                ?.takeUnless { it.any { word -> word.end > word.index + word.text.length } && index > 0 && isLabelOnly(lines[index - 1].text) }
        }
    }

    private fun isLabelOnly(text: String) = text.trimEnd().endsWith(':') && ChordSheetHeadings.parse(text) == null

    /** The value of the first of [header]'s entries naming [name]. */
    private fun headerEntry(header: List<String>, name: String) = header.firstOrNull { it.startsWith("{$name: ") }?.removePrefix("{$name: ")?.removeSuffix("}")

    /** Chords written in parentheses inside the lyrics, `(Am)`, are taken for chords only where most parentheses hold one. */
    private fun convertsParentheses(lines: List<Rendered>): Boolean {
        val parenthesized = lines.filter { chordTokens(it) == null }.flatMap { parentheses.findAllInOnePass(it.text).toList() }
        return parenthesized.isNotEmpty() && parenthesized.count { chord(it.groupValues[1]) } * 2 > parenthesized.size
    }

    private fun collapse(lines: List<String>): String {
        val result = mutableListOf<String>()
        for (line in lines) if (line.isNotBlank() || result.lastOrNull()?.isNotBlank() == true) result += line.trimEnd()
        return result.joinToString("\n").trim() + "\n"
    }

    private val embed = Regex("^[0-9]*Embed$")

    /**
     * Where a share count glued to a lyric's last letter or punctuation starts, or null; a sung "we embed" keeps its space.
     * Walked by hand rather than found with a look-behind, which the regular expressions of Kotlin/Native and Kotlin/Wasm
     * match by scanning back over the line at every position the search tries, which made a long last line take minutes
     * on iOS and seconds in the browser.
     */
    private fun gluedEmbedStart(text: String): Int? {
        if (!text.endsWith(EMBED)) return null
        var start = text.length - EMBED.length
        while (start > 0 && text[start - 1] in '0'..'9') start--
        return start.takeIf { it > 0 && text[it - 1] !in REGEX_WHITESPACE }
    }

    private const val EMBED = "Embed"

    /** What a regular expression's `\s` matches, the characters that tell a sung "we embed" from a glued count. */
    private const val REGEX_WHITESPACE = " \t\n\u000B\u000C\r"

    private val titleDirective = Regex("^\\{\\s*(?:title|t)\\b", RegexOption.IGNORE_CASE)

    /** How many printed lines a ChordPro file naming no title has at most for each of its directives. */
    private const val MOST_LINES_PER_DIRECTIVE = 60

    /** The most words of a heading written straight before its chords. */
    private const val MAX_LABEL_WORDS = 3
}
