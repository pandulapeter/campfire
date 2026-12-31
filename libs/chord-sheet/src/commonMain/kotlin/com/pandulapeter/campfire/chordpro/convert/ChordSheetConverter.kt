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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLetter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isLatinChordBeyondNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.parentheses
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.metadata
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.clean
import com.pandulapeter.campfire.chordpro.edit.ChordProLiteralText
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
     * write its labels, tabs, and chord rows as any other does ([ChordSheetWritten.isMixed]). Those are converted then, and
     * the chords in brackets stay where they are ([Rendered.hasInlineChords]). So is a chord sheet with no more than its
     * header or its page breaks in directives ([ChordSheetWritten.sheetOf]).
     * @param isPageOfH whether the page the sheet was cut from calls the natural B `H` ([namesH]), so that the song's `B` is flat.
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
        isPageOfH: Boolean = false,
    ): List<String> = withoutPauses {
        convertInSteps(sheet, normalize, guessesTitle, { pageScores }, knownTitle, detailLines, knownArtist, isPage, isPageOfH, pause = {})
    }

    /**
     * [convert] for a caller whose thread has other work to go on with, as a web page's only one has: a book of hundreds of
     * songs takes seconds, so [pause] is called between the pages, the songs, and the parts of each, and may suspend or throw.
     *
     * @param pageScores [convert]'s, asked for only once a song is to be cropped by them, and at most once: the model takes
     * seconds too, and a book's songs are never cropped.
     * @throws ChordSheetTooLargeException where a document is longer than [ChordSheetLimits] allows.
     */
    public suspend fun convertInSteps(
        sheet: ChordSheet,
        normalize: (String) -> String = { it },
        guessesTitle: Boolean = true,
        pageScores: suspend () -> List<PageLineScores>? = { null },
        knownTitle: PageTitle? = null,
        detailLines: Set<Int> = emptySet(),
        knownArtist: String? = null,
        isPage: Boolean = false,
        isPageOfH: Boolean = false,
        pause: suspend () -> Unit,
    ): List<String> {
        sheet.originalText?.takeIf(::isWritten)?.let { text ->
            val within = if (isPage) ChordSheetWritten.sheetOf(text) else null
            // A page of several songs has no one song its directives would head.
            val song = if (within == null) null else convertInSteps(
                sheet = ChordSheet.ofPlainText(within.text, sheet.direction),
                normalize = normalize,
                guessesTitle = guessesTitle && within.title == null,
                pageScores = pageScores,
                knownTitle = within.title ?: knownTitle,
                detailLines = detailLines,
                knownArtist = knownArtist,
                isPage = true,
                isPageOfH = isPageOfH,
                pause = pause,
            ).singleOrNull()
            if (within != null && song != null) return listOf(normalize(within.headed(song)))
            if (!isPage || !ChordSheetWritten.isMixed(text.lines())) return listOf(text)
        }
        if (sheet.originalText == null) ChordSheetLimits.requireFits(sheet)
        val hasInlineChords = isPage && sheet.originalText?.let { isWritten(it) || ChordSheetWritten.holdsInlineChords(it) } == true
        val firstLines = sheet.pages.runningFold(0) { count, page -> count + page.lines.size }
        val pages = sheet.pages.mapIndexed { pageIndex, page ->
            pause()
            ChordSheetMarginLabels.split(ChordSheetHeaderParts.split(page.lines)).map { placed ->
                val origin = firstLines[pageIndex] + placed.origin
                render(placed.line, normalize).copy(isMarginLabel = placed.isMarginLabel, isHeaderPart = placed.isHeaderPart, origin = origin, isDetail = origin in detailLines, hasInlineChords = hasInlineChords)
            }.also(ChordSheetSpellings::prepare)
        }
        val all = pages.flatten()
        if (sheet.originalText == null && ChordSheetWritten.isPrinted(all)) return listOf(all.joinToString("\n") { it.text })
        val isWrittenInline = sheet.originalText == null && ChordSheetInlineBrackets.areWrittenIn(all)
        val profile = ChordSheetProfile.of(all.map { it.source })
        val spelling = ChordSheetWriting.spellingOfPages(pages)
        val cuts = ChordSheetSongSplit.cuts(
            pages = pages.map { page ->
                pause()
                splitLines(page, profile, spelling)
            },
            profile = profile,
        )
        pause()
        val groups = mutableListOf<MutableList<Rendered>>()
        pages.forEachIndexed { pageIndex, page ->
            page.forEachIndexed { lineIndex, line ->
                val place = ChordSheetSongSplit.Place(pageIndex, lineIndex)
                if (groups.isEmpty() || place in cuts.opens) groups += mutableListOf<Rendered>()
                if (place in cuts.dropped) return@forEachIndexed
                val parts = if (place in cuts.titles) ChordSheetHeaderParts.titleParts(line.source) else emptyList()
                val title = if (parts.size > 1) line.renderedAs(parts.first().line, normalize) else line
                groups.last() += (cuts.numbers[place]?.let { length -> withoutNumber(title, length) } ?: title).let { if (place in cuts.titles) it.copy(isSongTitle = true) else it }
                parts.drop(1).mapTo(groups.last()) { line.renderedAs(it.line, normalize).copy(isFromLabel = !it.isHeaderPart, isHeaderPart = it.isHeaderPart) }
            }
        }
        // The model learned to see one song on a page: in a book it reads most of the others as clutter, verses and titles alike.
        // A web page cut at its own headings is no book, and there it finds the song.
        val isBook = cuts.titles.isNotEmpty()
        val scores = if (isBook) null else pageScores()
        val songs = groups.map { ChordSheetSongCrop.cropped(it, scores) }
        val kept = ChordSheetContents.songs(songs, firstLines, profile.bodySize, pause)
        // A short song may not show how its chords are written, which the others of its book do.
        val writing = if (kept.size > 1) ChordSheetWriting.of(kept, pause) else null
        return kept
            .map { song ->
                pause()
                val lines = ChordSheetStaves.read(song)
                val read = if (sheet.originalText == null) ChordSheetInlineBrackets.read(lines, isWrittenInline) else ChordSheetBracketedRows.unbracketed(lines)
                val rows = ChordSheetChordsBehind.split(read, isBook = writing?.isBehindWords == true, opensWithTitle = guessesTitle && (!isBook || read.any { it.isSongTitle })).let { rows -> if (writing == null) rows else rows.map { it.copy(writing = writing) } }
                val named = ChordSheetRomanChords.named(rows)
                pause()
                val spelled = ChordSheetLooseRows.spellingOf(named, writing, isPageOfH)
                val tidied = ChordSheetLooseRows.tidied(named, writing, spelled)
                val details = ChordSheetDetailLines.settled(ChordSheetSiteDetails.withValuesJoined(tidied))
                pause()
                val expanded = titled(ChordSheetLabelledRows.expanded(withoutInjections(singleSpaced(details.lines)), spelled), guessesTitle, profile)
                pause()
                normalize(details.withNotes(convertSong(expanded, guessesTitle, profile, knownTitle, knownArtist, isTyped = sheet.originalText != null, pause)))
            }.filter { it.isNotBlank() }
    }

    /** The song in [lines] with its first one marked as the title, where that says a detail but is set in a title's type. */
    private fun titled(lines: List<Rendered>, guessesTitle: Boolean, profile: ChordSheetProfile): List<Rendered> {
        val first = lines.firstOrNull { it.text.isNotBlank() }?.takeIf { guessesTitle && !it.isDetail && it.metadata != null && SongHeader.isTitle(it, lines, profile) } ?: return lines
        return lines.map { if (it === first) it.copy(isSongTitle = true) else it }
    }

    private fun singleSpaced(lines: List<Rendered>) = ChordSheetLineSpacing.singleSpaced(lines, chordCandidates(lines))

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
                else -> gluedEmbedStart(line.text)?.let { end -> line.slice(0, end) } ?: line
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
     * ChordPro would read as a chord), which is when there is nothing to convert. Where [readsHeadingsAlone], a heading
     * naming a sung part is reason enough too, one that may as well be sung left a lyric ([ChordSheetNamedLyrics]).
     */
    public fun convertFragment(text: String, normalize: (String) -> String = { it }, readsHeadingsAlone: Boolean = false): String? {
        if (isChordPro(text)) return null
        val rows = ChordSheetChordsBehind.split(ChordSheetBracketedRows.unbracketed(ChordSheetStaves.read(ChordSheet.ofPlainText(text).pages.single().lines.map { render(it, normalize) })), opensWithTitle = false)
        val spelling = ChordSheetLooseRows.spellingOf(rows)
        val lines = ChordSheetLabelledRows.expanded(ChordSheetLooseRows.tidied(rows, spelling = spelling), spelling)
        val candidates = chordCandidates(lines)
        val features = LineFeatures.of(lines)
        val read = LineKinds.of(lines, features, candidates).map { if (it == LineKind.METADATA) LineKind.LYRIC else it }
        val isChorded = LineKind.CHORD in read
        val kinds = if (readsHeadingsAlone && !isChorded) ChordSheetNamedLyrics.kindsOf(lines, read) else read
        // A bracketed heading pasted as it is would read as a chord, so it is reason enough to convert lyrics with no chords.
        if (!isChorded && !ChordSheetNamedLyrics.isAnyBracketed(lines, kinds) && !(readsHeadingsAlone && ChordSheetNamedLyrics.isAnyPartNamed(lines, kinds))) return null
        // The line breaks the paste ends with are kept after the section it opened rather than inside it, so that what
        // follows the paste in the song is not pulled into the section, nor the section given an empty last line.
        val trailingBlanks = kinds.takeLastWhile { it == LineKind.BLANK }.size
        val body = lines.size - trailingBlanks
        val stacks = ChordSheetStacks.of(ChordSheetRowColumns.withLostSetApart(lines, kinds, candidates), kinds, candidates, omitted = emptySet())
        return (
            SongWriter.write(
                SongStructure.of(
                    lines = stacks.lines.take(body),
                    features = features.take(body),
                    kinds = kinds.take(body),
                    candidates = stacks.candidates.take(body),
                    omitted = stacks.omitted,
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
        val candidates = lines.map { it.row?.tokens }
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
        // Kept beside the text: on the web every read of a StringBuilder being written copies all of it, once a word here.
        var last = ' '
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
                if ((gap > maxOf(width * 0.3, span.size * 0.15) || span.start == before.start && chord(value) && chord(before.text)) && last != ' ' && value.first() != ' ') {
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
            last = value.last()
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
    public fun isChordPro(text: String): Boolean = ChordSheetWritten.isChordPro(text, countOverLyrics = { 0 })

    /** Whether [text] is ChordPro [convert] hands back as it is, a web page aside: [isChordPro], and no sheet of bracketed chord rows. */
    public fun isWritten(text: String): Boolean = ChordSheetWritten.isChordPro(text, ChordSheetBracketedRows::countOverLyrics)

    /**
     * ChordPro [text] that names its song in plain lines on top rather than in directives, with those lines written as its
     * header ([ChordProPlainHeader]), and any other text as it is.
     */
    public fun withPlainHeader(text: String): String = if (isChordPro(text)) ChordProPlainHeader.written(text) ?: text else text

    internal fun showsInlineChords(line: Rendered) = line.hasInlineChords && ChordSheetInlineBrackets.holdsChord(line.text)

    /** Whether [text] is a row of chords, the notes a songbook prints among them included. */
    internal fun isChordRow(text: String) = chordRow(text) != null

    /** Whether [text] is what a song is made of besides its words: a row of chords, a section's heading, or a field with its value. */
    public fun isSongPart(text: String): Boolean = isChordRow(text) || isHeading(text) || metadata(text) != null

    /**
     * Whether [text], whose number counts the pages, may name a song all the same: one word that says nothing of a page with
     * the number right behind it (`Psalm 7`). More words are as likely the name of the document or of a song over its pages.
     */
    public fun isCountedTitle(text: String): Boolean = countedTitle.matchEntire(text.trim())?.let { !ChordSheetSongSplit.isPageWord(it.groupValues[1]) } == true

    /** Whether [text] is what a song may end in besides its words: a row of chords, or a call for its chorus. */
    public fun isSongEnd(text: String): Boolean = isChordRow(text) || ChordSheetHeadings.parse(text)?.let { it.isRepeat || it.type == "chorus" } == true

    /** Whether [lines], a whole page's, call the natural B `H`, by the page's own scale or tuning, which [convert] is told of a song cut from it. */
    public fun namesH(lines: List<String>): Boolean = ChordSheetFlatB.namesH(lines)

    /** A heading that is one without the lines around it to tell, which is what a single line can be judged by. */
    internal fun isHeading(text: String) = ChordSheetHeadings.parse(text)?.isAmbiguous == false

    /** The [part] of this line as a line of its own at its place. */
    private fun Rendered.renderedAs(part: ChordSheet.Line, normalize: (String) -> String) = render(part, normalize).copy(origin = origin, isDetail = isDetail, hasInlineChords = hasInlineChords)

    /** The [line] without the [length] characters after its leading blanks that number its song in a songbook. */
    private fun withoutNumber(line: Rendered, length: Int): Rendered {
        val start = line.text.indexOfFirst { !it.isWhitespace() }
        return line.without { it in start until start + length }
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
            val isChordRow = line.row != null || (
                spelling != null && ChordSheetLooseRows.isReadable(line) && ChordSheetLooseRows.read(line.text, spelling = spelling)?.let { row -> row.chords > 1 && row.words.distinctBy { it.text }.size > 1 } == true)
            // What a book prints far behind a title says nothing of it.
            val title = ChordSheetHeaderParts.titleAndTail(line.source).first().takeIf { !isChordRow && PlacedLine.text(it.spans).count(Char::isLetter) > 1 } ?: line.source
            val text = if (title === line.source) line.text else clean(PlacedLine.text(title.spans))
            val isTitleShaped = text.isNotBlank() && !isChordRow && !line.isMarginLabel && !isHeading(text) && !isLabelOrChords(text) && !ChordSheetMetadata.isDetailInAnyType(text)
            ChordSheetSongSplit.Line(text.trim(), title, isChordRow, isTitleShaped, isTitleShaped && index == lead && SongHeader.isTitle(line, page, profile))
        }
    }

    /** [isTyped] is whether the [lines] are a plain text's, whose spaces place its chords, and no document's printed at a position. */
    private suspend fun convertSong(lines: List<Rendered>, guessesTitle: Boolean, profile: ChordSheetProfile, knownTitle: PageTitle?, knownArtist: String?, isTyped: Boolean, pause: suspend () -> Unit): String {
        val candidates = chordCandidates(lines)
        val convertParentheses = convertsParentheses(lines)
        val features = LineFeatures.of(lines)
        pause()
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
        val definitions = ChordSheetDefinitions.definitions(lines.map { it.text }, kinds, omitted)
        val dropped = omitted + definitions.dropped
        val stacks = if (isTyped) ChordSheetStacks.of(ChordSheetRowColumns.withLostSetApart(lines, kinds, candidates), kinds, candidates, dropped) else ChordSheetStacks(lines, candidates, dropped)
        val song = SongStructure.Song(
            // A credit printed both under the title and as a labelled line names the song once.
            header = (header + definitions.entries).distinct(),
            parts = SongStructure.of(stacks.lines, features, kinds, stacks.candidates, stacks.omitted, fields.changes, convertParentheses),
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
        val rows = lines.map { it.row?.tokens }
        // A row of bare capitals typed one space apart is as likely a lettered list ("A B C D"); a chord beyond a bare
        // letter elsewhere, or a heading, says the sheet is a song. Measured rows (a PDF's, a Word document's) are
        // spaced by their glyphs' positions rather than their text, so the guard reads character columns only.
        val hasRicherChords = rows.any { row -> row?.any { rowChord(it.text) && !isBareLetter(it.text) } == true }
        val hasHeading = lines.any { it.heading != null }
        val isSheet = ChordSheetLoneChords.isSheet(lines, rows)
        return rows.mapIndexed { index, row ->
            if (lines[index].isBehindWords) return@mapIndexed row
            row?.takeUnless { it.isNotEmpty() && !hasLatinChords && !isPositioned(it) && it.filter { word -> rowChord(word.text) }.all { word -> isBareLatinNote(word.text) } }
                ?.takeUnless {
                    !hasRicherChords && !hasHeading && !isSheet && it.size >= 2 && isCharacterColumns(lines[index]) && !isPositioned(it) &&
                        it.all { word -> isBareLetter(word.text) }
                }
                ?.takeUnless { it.any { word -> word.end > word.index + word.text.length } && index > 0 && isLabelOnly(lines[index - 1]) }
        }
    }

    private fun isLabelOnly(line: Rendered) = line.text.trimEnd().endsWith(':') && line.heading == null

    /** The value of the first of [header]'s entries naming [name]. */
    private fun headerEntry(header: List<String>, name: String) = header.firstOrNull { it.startsWith("{$name: ") }?.removePrefix("{$name: ")?.removeSuffix("}")

    /** Chords written in parentheses inside the lyrics, `(Am)`, are taken for chords only where most parentheses hold one. */
    private fun convertsParentheses(lines: List<Rendered>): Boolean {
        val parenthesized = lines.filter { it.row == null }.flatMap { parentheses.findAllInOnePass(it.text).toList() }
        return parenthesized.isNotEmpty() && parenthesized.count { chord(it.groupValues[1]) } * 2 > parenthesized.size
    }

    private fun collapse(lines: List<String>): String {
        val result = mutableListOf<String>()
        for (line in lines) if (line.isNotBlank() || result.lastOrNull()?.isNotBlank() == true) result += line.trimEnd()
        return result.joinToString("\n").trim() + "\n"
    }

    private val embed = Regex("^[0-9]*Embed$")
    private val countedTitle = Regex("(\\p{L}[\\p{L}\\p{M}'\u2019-]*)\\s+[0-9]+")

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
}
