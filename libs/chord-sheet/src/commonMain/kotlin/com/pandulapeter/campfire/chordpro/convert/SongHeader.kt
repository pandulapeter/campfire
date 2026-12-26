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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.ascii
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isChordLine
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isHeading
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.CAPO_SHAPES
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.CAPO_SOUNDING
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.CREDIT
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.NO_CAPO
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.TRANSPOSITION
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.WRITERS
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.capo
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.metadata
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.shapesKeyOf
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.timingNames
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headerValue
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import kotlin.math.abs

/** What a song's first lines and its metadata lines say of it, taken out of its body into its header. */
internal object SongHeader {

    /**
     * The header the metadata lines make: [entries] in the order the lines name them, the lines at [omitted], the
     * [changes] of tempo, time, and key by the line they stand at, and the capo of a sheet whose chords are named as they
     * sound over it ([CAPO_SOUNDING]), 0 for any other.
     */
    data class HeaderFields(val entries: List<String>, val omitted: Set<Int>, val changes: Map<Int, List<String>>, val soundingCapo: Int)

    /**
     * The header the title makes: [leading] goes before every other entry (the title, an artist split off it, a
     * subtitle), [trailing] after the metadata's (a credit).
     */
    data class TitleLines(val leading: List<String>, val trailing: List<String>, val omitted: Set<Int>) {
        fun withoutCredit() = if (trailing.isEmpty()) this else TitleLines(leading, emptyList(), omitted - omitted.max())
    }

    /** No title: a song whose caller knows its title from elsewhere, or whose first lines name none. */
    val noTitle = TitleLines(emptyList(), emptyList(), emptySet())

    /**
     * Whether [line] of [lines] is a title by its type: a heading's, larger than the document's body ([profile]), or bold
     * in a song with chord rows.
     */
    fun isTitle(line: Rendered, lines: List<Rendered>, profile: ChordSheetProfile): Boolean {
        if (line.text.isBlank() || line.isMarginLabel || isHeading(line.text) || metadata(line.text) != null || chordTokens(line) != null) return false
        return line.isSongTitle || line.source.isHeading || line.source.spans.any { profile.isLarger(it.size) } ||
            line.source.spans.filter { it.text.isNotBlank() }.let { spans -> spans.isNotEmpty() && spans.all { it.isBold } } && lines.any { chordTokens(it) != null }
    }

    /**
     * Whether [line] is set in the type of a [title] that is larger than the body text, which is how a wrapped title
     * continues; a title told apart only by being bold has no such type to recognize its continuation by. The number a book
     * counts its songs by, and a sign after it, may be set in another type than the words behind them.
     */
    private fun isTitleContinuation(line: Rendered, title: Rendered, profile: ChordSheetProfile): Boolean {
        val printed = title.source.spans.filter { it.text.isNotBlank() }
        val number = title.text.trimStart().takeWhile { !it.isWhitespace() }.takeIf { it.any(Char::isDigit) }?.length ?: 0
        var length = 0
        val titleSpans = printed.dropWhile { span -> (length < number || span.text.none(Char::isLetter)).also { length += span.text.count { !it.isWhitespace() } } }.ifEmpty { printed }
        val titleSize = titleSpans.maxOfOrNull { it.size } ?: return false
        val spans = line.source.spans.filter { it.text.isNotBlank() }
        return profile.isLarger(titleSize) && spans.isNotEmpty() &&
            spans.all { ChordSheetProfile.isSameSize(it.size, titleSize) && it.isBold == titleSpans.first().isBold }
    }

    /**
     * The metadata lines of the song taken into its header. A capo naming its shapes' key ([CAPO_SHAPES]) makes that key
     * the song's, in place of the sounding one the row names beside it: the chords under it are those shapes.
     */
    fun fields(
        lines: List<Rendered>,
        features: List<LineFeatures>,
        kinds: List<LineKind>,
    ): HeaderFields {
        val header = mutableListOf<String>()
        val omitted = mutableSetOf<Int>()
        // The first tempo and time signature are the song's; a later one is a change from where it stands, which is
        // written there, as Campfire's own PDF prints one. A second key row stays in the header, more likely a
        // repetition or a second notation than a change.
        val changes = mutableMapOf<Int, List<String>>()
        val current = mutableMapOf<String, String>()
        var soundingCapo = 0
        var shapesKey: String? = null
        kinds.forEachIndexed { index, kind -> if (kind == LineKind.METADATA) {
            (features[index].headerRow ?: listOf(features[index].metadata!!)).forEach { (name, value) ->
                when {
                    value.isBlank() || name == TRANSPOSITION || name == NO_CAPO || name == ChordSheetSiteDetails.DETAIL -> Unit
                    // The standard tuning goes without saying; another is kept in the file, where the app has no field for it.
                    name == ChordSheetSiteDetails.TUNING -> if (!ChordSheetSiteDetails.isStandardTuning(value)) header += "{meta: $name ${headerValue(value)}}"
                    name == ChordSheetSiteDetails.CCLI -> header += "{meta: $name ${headerValue(value)}}"
                    name in timingNames && current[name] == value -> Unit
                    // A page's second tempo or key around the song is another version's, no change at the line it stands by.
                    lines[index].isDetail && (name in current || name == ChordProVocabulary.KEY && header.any { it.startsWith("{${ChordProVocabulary.KEY}: ") }) -> Unit
                    name in timingNames && current.put(name, value) != null -> changes[index] = changes[index].orEmpty() + "{$name: ${headerValue(value)}}"
                    name == CREDIT || name == WRITERS || name == "artist" -> {
                        val field = if (name == WRITERS) WRITERS else "artist"
                        // An artist's name may end in a number (`The 1975`), so only a comma sets a year off it.
                        val split = (if (name == "artist") commaYear else creditYear).matchEntire(value)
                        if (split == null) {
                            header += "{$field: ${headerValue(value)}}"
                        } else {
                            split.destructured.let { (artist, year) ->
                                header += "{$field: ${headerValue(artist)}}"
                                header += "{year: $year}"
                            }
                        }
                    }
                    name == CAPO_SHAPES -> {
                        header += "{capo: ${capo(value)}}"
                        shapesKey = headerValue(ascii(shapesKeyOf(value)!!))
                    }
                    name == CAPO_SOUNDING -> {
                        header += "{capo: $value}"
                        // A run of digits too long for a fret is no capo chart to move the chords of.
                        soundingCapo = value.toIntOrNull() ?: 0
                    }
                    // A sheet may print a key's accidentals as signs, and a file keeps them as `#` and `b`.
                    name == ChordProVocabulary.KEY -> header += "{$name: ${headerValue(ascii(value.trim().removeSurrounding("[", "]")))}}"
                    else -> header += "{$name: ${headerValue(value)}}"
                }
            }
            omitted += index
        } }
        shapesKey?.let { key ->
            val keyEntry = header.indexOfFirst { it.startsWith("{${ChordProVocabulary.KEY}: ") }
            if (keyEntry >= 0) {
                header[keyEntry] = "{${ChordProVocabulary.KEY}: $key}"
            } else {
                header.add(header.indexOfFirst { it.startsWith("{capo: ") }.coerceAtLeast(0), "{${ChordProVocabulary.KEY}: $key}")
            }
        }
        return HeaderFields(header, omitted, changes, soundingCapo)
    }

    /**
     * The song's header entries in their order: the ones [title] makes around the metadata's [fields]. Who wrote both words
     * and music ([WRITERS]) is the song's artist where the sheet names no other, as many name only them, and its composer and
     * lyricist beside another ([knownArtist] where the caller knows one, themselves too then) or where it is nobody's (`Traditional`). A
     * [PageCategory] is nobody's name and is left out, and so is an artist named twice, `Someone, The` after `The Someone` too.
     */
    fun entries(title: TitleLines, fields: List<String>, knownArtist: String? = null): List<String> {
        // A labelled artist is surer than the half of a heading that may as well be the film or the album.
        val isLabelled = fields.any { it.startsWith(ARTIST_ENTRY) }
        val entries = (title.leading.filterNot { leading -> isLabelled && leading.startsWith(ARTIST_ENTRY) && fields.none { it.startsWith(ARTIST_ENTRY) && wordsOf(it) == wordsOf(leading) } } + fields + title.trailing).mapNotNull { entry ->
            val name = nameEntries.firstOrNull(entry::startsWith) ?: return@mapNotNull entry
            PageCategory.withoutCategory(entry.removePrefix(name).removeSuffix("}"))?.let { "$name$it}" }
        }.distinctBy { entry -> if (nameEntries.any(entry::startsWith)) wordsOf(entry) else entry }
        val artists = entries.filter { it.startsWith(ARTIST_ENTRY) }.map { it.removePrefix(ARTIST_ENTRY) }
        return entries.flatMap { entry ->
            val writers = if (entry.startsWith(WRITERS_ENTRY)) entry.removePrefix(WRITERS_ENTRY) else return@flatMap listOf(entry)
            val both = listOf("{composer: $writers", "{lyricist: $writers")
            when {
                PageCategory.isTraditional(writers.removeSuffix("}")) -> both
                // The artist was read off this very credit, or off one saying no more, unless the caller knows the name from elsewhere.
                artists.any { wordsOf(it) == wordsOf(writers) } -> if (knownArtist == null) emptyList() else both
                artists.isNotEmpty() -> both
                knownArtist == null -> listOf(ARTIST_ENTRY + writers)
                wordsOf(knownArtist) == wordsOf(writers) -> listOf(ARTIST_ENTRY + writers) + both
                else -> both
            }
        }
    }

    /** The words of [name], whichever of a person's two stands first. */
    private fun wordsOf(name: String) = name.lowercase().split(nameGap).filter { it.isNotEmpty() }.toSet()

    /** The title the song opens with, and the credit under it. */
    fun title(
        lines: List<Rendered>,
        kinds: List<LineKind>,
        profile: ChordSheetProfile,
    ): TitleLines {
        val leading = mutableListOf<String>()
        val trailing = mutableListOf<String>()
        val omitted = mutableSetOf<Int>()
        val first = kinds.indexOfFirst { it != LineKind.BLANK && it != LineKind.RULE }
        if (first < 0 || kinds[first] != LineKind.LYRIC) return noTitle
        if (isChordLine(lines[first].text)) return noTitle
        if (!isTitle(lines[first], lines, profile)) return plainTitle(lines, kinds, first)
        // A title too long for its column is wrapped onto the lines under it, in the same type, which no line of the
        // song is set in: those lines are the rest of the title rather than its credit or its first lyrics.
        var last = first
        while (kinds.getOrNull(last + 1) == LineKind.LYRIC && !lines[last + 1].isHeaderPart && isTitleContinuation(lines[last + 1], lines[first], profile)) last++
        val title = ((first + 1)..last).fold(lines[first].text.trim()) { text, index ->
            text + (if (isCutWord(lines[index - 1], lines, first..last)) "" else " ") + lines[index].text.trim()
        }
        val (name, named) = ChordSheetTitles.split(title)
        addTitle(leading, name, named)
        omitted += first..last
        // A "by Someone" a blank line below the title is the credit of a page whose paragraphs stand apart.
        val artist = (if (named == null) creditApart(lines, kinds, last + 1) else null) ?: (last + 1)
        // Straight under the title, "by Someone" or "Someone (1788)" is the credit it reads as, which it is not as a line of lyrics.
        val credit = dashedName(lines, artist) ?: creditOf(lines, kinds, artist)
        // A line between the title and the row of the song's key, tempo, or time, where no lyric ever stands, names the artist,
        // so there a name longer than the title is the artist all the same.
        val isOverMetadata = kinds.getOrNull(artist + 1) == LineKind.METADATA
        val isSung = credit == null && lines.getOrNull(artist)?.let { creditName(it.text.trim()) } != null
        if (credit == null && kinds.getOrNull(artist) == LineKind.LYRIC && namesNobody(lines[artist].text.trim())) return TitleLines(leading, trailing, omitted)
        if (named == null && kinds.getOrNull(artist) == LineKind.LYRIC && (credit != null || isOverMetadata || !isSung && !ChordSheetConverter.showsInlineChords(lines[artist]) && (lines[artist].text.length < title.length || isNameApart(lines[artist], profile)) &&
                lines[artist].source.spans.maxOfOrNull { it.size }?.let { it < (lines[first].source.spans.maxOfOrNull { span -> span.size } ?: 1.0) } == true)) {
            trailing += "{artist: ${headerValue(credit ?: nameOf(lines[artist].text))}}"
            omitted += artist
        } else if (kinds.getOrNull(artist) == LineKind.LYRIC && (lines[artist].isHeaderPart && !ChordSheetTitles.isPageHeading(title) || isCenteredUnder(lines[artist], lines[first], marginOf(lines)) && !isSungOn(artist, lines[first], lines, kinds))) {
            // The part printed beside the title, or the line centred under a centred one, is the subtitle the ChordPro
            // app sets there.
            leading += "{subtitle: ${headerValue(lines[artist].text.trim())}}"
            omitted += artist
        }
        return TitleLines(leading, trailing, omitted)
    }

    /**
     * The title of a text with no type to tell it by: a first line that the song's structure follows closely, after
     * its credit and the metadata lines the page heads the song with, either straight away or after a blank line. Two
     * lines are read title first, since nothing in them tells the order.
     *
     * A line longer than the title is its credit only where its capitals show a name ([ChordSheetArtistLine.isName]),
     * unless a metadata line follows it, where no lyric ever stands: any other is as likely the song's first lyrics. A
     * shorter one straight over a section heading counts only where it may be a name ([isNameShaped]): a PDF sets no
     * blank line under a header, and the first two lines of an untagged stanza run into a heading the same way.
     * A line opening with "by" that says no name after it is a lyric whatever its length, and one a blank line below the
     * title is its credit only as [creditApart] tells.
     * A line that opens with markup, a summary of the chords used or a chord's shape, a bare "Chords", or a label ending
     * in a colon (an album's name over its songs, `Various Positions:`) is the page's furniture instead.
     */
    private fun plainTitle(
        lines: List<Rendered>,
        kinds: List<LineKind>,
        first: Int,
    ): TitleLines {
        val leading = mutableListOf<String>()
        val trailing = mutableListOf<String>()
        val omitted = mutableSetOf<Int>()
        val text = lines[first].text.trim()
        if (ChordSheetConverter.showsInlineChords(lines[first]) || text.startsWith('[') || text.startsWith('{') || text.endsWith(':') || isAboutChords(text) || text.lowercase() in pageWords) return noTitle
        val (name, named) = ChordSheetTitles.split(text)
        val under = lines.getOrNull(first + 1)?.text?.trim().orEmpty()
        val apart = if (named == null) creditApart(lines, kinds, first + 1) else null
        val credit = creditOf(lines, kinds, apart ?: (first + 1))
        val isSung = credit == null && creditName(under) != null
        val isFurniture = kinds.getOrNull(first + 1) == LineKind.LYRIC && (ChordSheetConverter.showsInlineChords(lines[first + 1]) || namesNobody(under))
        val creditAt = apart ?: (first + 1).takeIf {
            named == null && kinds.getOrNull(it) == LineKind.LYRIC && !isFurniture && !isSung && (credit != null || when (kinds.getOrNull(it + 1)) {
                LineKind.METADATA -> true
                LineKind.BLANK, LineKind.RULE -> under.length < text.length || ChordSheetArtistLine.isName(under)
                LineKind.SECTION -> under.length < text.length && under.isNameShaped() || ChordSheetArtistLine.isName(under)
                else -> false
            })
        }
        // A line that can be no name says nothing against the title over it, and stays in the song.
        var next = (if (isFurniture) first + 1 else creditAt ?: first) + 1
        while (kinds.getOrNull(next) == LineKind.METADATA) next++
        val structure = kinds.indexOfFirst { it.isSongStructure }
        // A credit apart from the title is part of the header, so the song follows closely after the credit.
        if (kinds.getOrNull(next) !in listOf(LineKind.BLANK, LineKind.RULE, LineKind.CHORD, LineKind.SECTION) || structure !in (first + 1)..((apart ?: first) + 5)) return noTitle
        addTitle(leading, name, named)
        omitted += first
        if (creditAt != null) {
            trailing += "{artist: ${headerValue(credit ?: nameOf(under))}}"
            omitted += creditAt
        }
        return TitleLines(leading, trailing, omitted)
    }

    /**
     * The name the line at [index] credits ([creditName]), null where its "by" goes on as a lyric's does ("By the rivers of
     * Babylon") and no metadata line under it says that nothing is sung there. One word need not be capitalized ("by
     * deadmau5") where the line [startsUnlikeLyrics].
     */
    private fun creditOf(lines: List<Rendered>, kinds: List<LineKind>, index: Int): String? {
        val text = lines.getOrNull(index)?.text?.trim() ?: return null
        val name = creditName(text) ?: return null
        val isName = ChordSheetArtistLine.isCredited(name) || name.none(Char::isWhitespace) && startsUnlikeLyrics(lines, kinds, index)
        return name.takeIf { isName || ':' in text || kinds.getOrNull(index + 1) == LineKind.METADATA }
    }

    /** The name printed beside the title behind a dash (`Riverlight – The Invented Band`), the two told apart by their weight. */
    private fun dashedName(lines: List<Rendered>, index: Int): String? {
        val part = lines.getOrNull(index)?.takeIf { it.isHeaderPart }?.text?.trim() ?: return null
        val name = part.trimStart('-', '\u2013', '\u2014').trimStart()
        return if (name.length == part.length || name.none(Char::isLetter)) null else creditName(name) ?: name
    }

    /**
     * The index of the credit that stands as a paragraph of its own below the title, the blank lines at [from] between the
     * two, or null. Such a line is as likely the first one sung, whose capitals may name a place ("By Galway Bay"), so it
     * is the credit only where metadata follows it or where it starts lowercase ("by John Smith") while the song's lines
     * do not.
     */
    private fun creditApart(lines: List<Rendered>, kinds: List<LineKind>, from: Int): Int? {
        if (kinds.getOrNull(from) != LineKind.BLANK) return null
        val index = (from..kinds.lastIndex).firstOrNull { kinds[it] != LineKind.BLANK }?.takeIf { kinds[it] == LineKind.LYRIC } ?: return null
        val text = lines[index].text.trim()
        val name = creditName(text) ?: return null
        if (!ChordSheetArtistLine.isCredited(name) || ChordSheetArtistLine.isFurniture(name)) return null
        val isCredit = when (kinds.getOrNull(index + 1)) {
            LineKind.METADATA -> true
            LineKind.LYRIC, LineKind.COMMENT, null -> false
            else -> startsUnlikeLyrics(lines, kinds, index)
        }
        return index.takeIf { isCredit }
    }

    /** Whether the line at [index] starts lowercase while most of the lyrics under it, if there are any, do not. */
    private fun startsUnlikeLyrics(lines: List<Rendered>, kinds: List<LineKind>, index: Int): Boolean {
        val sung = (index + 1..kinds.lastIndex).filter { kinds[it] == LineKind.LYRIC }.mapNotNull { lines[it].text.firstOrNull(Char::isLetter) }
        return lines[index].text.trim().first().isLowerCase() && (sung.isEmpty() || sung.count(Char::isLowerCase) * 2 < sung.size)
    }

    /**
     * Whether this line reads as a name rather than a lyric: no word of four letters or more starts lowercase ("Florence and
     * the Machine", "Kispál és a Borz", but not "That saved a wretch like me"). A script without case passes.
     */
    private fun String.isNameShaped() = split(' ').none { word -> word.count(Char::isLetter) >= 4 && word.first(Char::isLetter).isLowerCase() }

    /** The artist a line under the title names, without a label and the words for what a page holds; a [PageCategory] is left to [entries]. */
    private fun nameOf(line: String) = PageTitle.artistOf(line) ?: line.trim()

    /** Whether [line] is centred under a centred [title], which a lyric set against the left [margin] never is. */
    private fun isCenteredUnder(line: Rendered, title: Rendered, margin: Double): Boolean {
        fun ink(rendered: Rendered) = rendered.source.spans.filter { it.text.isNotBlank() }.takeIf { spans -> spans.isNotEmpty() && spans.none { it.isMonospace } }
        val titleInk = ink(title) ?: return false
        val lineInk = ink(line) ?: return false
        val size = titleInk.maxOf { it.size }
        return titleInk.first().start > margin + size * 2 && lineInk.first().start > margin + size * 2 &&
            abs((lineInk.first().start + lineInk.last().end) - (titleInk.first().start + titleInk.last().end)) / 2 <= size
    }

    /** Where the leftmost of [lines] starts. */
    private fun marginOf(lines: List<Rendered>) = lines.minOf { line -> line.source.spans.firstOrNull { it.text.isNotBlank() }?.start ?: Double.MAX_VALUE }

    /**
     * Whether the line at [index] is as likely the first of a song centred as a whole under its [title], which the lyric after it
     * and most of the others are too: a second credit line is centred alone.
     */
    private fun isSungOn(index: Int, title: Rendered, lines: List<Rendered>, kinds: List<LineKind>): Boolean {
        val next = (index + 1..lines.lastIndex).firstOrNull { kinds[it] != LineKind.BLANK } ?: return false
        val sung = (next..lines.lastIndex).filter { kinds[it] == LineKind.LYRIC }
        val margin = marginOf(lines)
        return next in sung && isCenteredUnder(lines[next], title, margin) && sung.count { isCenteredUnder(lines[it], title, margin) } * 2 > sung.size
    }

    /**
     * Whether [row] of the title at [rows] is one word cut where its column ends, which a word too long for the column is
     * (`CLEMENTINE-TH` over `E WHOLE STORY`): it has no space to have been wrapped at and reaches as far as any other line
     * of its column, so the row under it goes on with the same word. A title set on rows by hand breaks short of the edge.
     */
    private fun isCutWord(row: Rendered, lines: List<Rendered>, rows: IntRange): Boolean {
        val text = row.text.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() } || !text.last().isLetterOrDigit()) return false
        fun end(line: Rendered) = line.source.spans.filter { it.text.isNotBlank() }.maxOfOrNull { it.end }
        val reach = lines.filterIndexed { index, line -> index !in rows && line.source.column == row.source.column }.mapNotNull(::end).maxOrNull() ?: return false
        return (end(row) ?: return false) >= reach
    }

    private fun addTitle(header: MutableList<String>, title: String, artist: String?) {
        artist?.let { header.add(0, "{artist: ${headerValue(it)}}") }
        header.add(0, "{title: ${headerValue(title)}}")
    }

    /** Whether [line] is a name in a type of its own, which no lyric under a title is set in: the artist, however long its name. */
    private fun isNameApart(line: Rendered, profile: ChordSheetProfile) = ChordSheetArtistLine.isName(line.text.trim()) &&
        line.source.spans.filter { it.text.isNotBlank() }.let { spans -> spans.isNotEmpty() && spans.none { ChordSheetProfile.isSameSize(it.size, profile.bodySize) } }

    /** Whether [text], under a title, is neither its artist nor its subtitle: the song's chords, an address, a rule, a rhythm drawn in signs, which has no letter or digit, a numbered verse, or a labelled chorus. */
    private fun namesNobody(text: String) = isAboutChords(text) || ChordSheetArtistLine.isFurniture(text) || nameOf(text).none(Char::isLetterOrDigit) || numbered.matchesAt(text, 0) || ChordSheetChorusLabels.isLabelled(text) || isChordRow(text)

    /** Whether [text] is a row of chords with a player's count among them (`G D C 3 G`). */
    private fun isChordRow(text: String) = tokens(text).let { words -> words.size >= 4 && words.count { chord(it.text) } * 4 >= words.size * 3 }

    /**
     * `Chords used: G D Em C`: a label whose value is mostly chords lists them rather than naming the song or its artist,
     * and so does a chord with its shape (`Cm6: x375xx`, `C 0 0 0 3`).
     */
    private fun isAboutChords(text: String): Boolean {
        if (ChordSheetDefinitions.isShape(text)) return true
        val colon = text.indexOf(':').takeIf { it >= 0 } ?: return false
        if (chord(text.substring(0, colon).trim())) return true
        val words = tokens(text.substring(colon + 1))
        return words.isNotEmpty() && words.count { chord(it.text) } * 2 >= words.size
    }

    /**
     * The name a credit line gives: `by Someone`, or a name dated in parentheses, `Robert Burns (1788)` or
     * `John Newton (1725–1807)`. A date in parentheses after a name is when its author wrote or lived, not the song's
     * year, so it is left out; a subtitle is a phrase, its words not all capitalized like a name's, or a recording's
     * version, `Extended Mix (1984)`, capitalized like a name but naming one of [versionWords].
     */
    internal fun creditName(text: String) = credit.matchEntire(text)?.groupValues?.get(1)
        ?: datedName.matchEntire(text)?.groupValues?.get(1)?.takeIf { name -> name.lowercase().split(' ').none { it in versionWords } }

    /** The words a recording's version is named with, which no author's name is. */
    internal val versionWords = setOf(
        "mix", "remix", "version", "edit", "live", "remaster", "remastered", "demo", "acoustic", "single", "radio", "mono",
        "stereo", "session", "sessions", "unplugged", "instrumental",
    )

    private const val ARTIST_ENTRY = "{artist: "
    private const val WRITERS_ENTRY = "{$WRITERS: "
    private val nameEntries = listOf(ARTIST_ENTRY, WRITERS_ENTRY, "{composer: ", "{lyricist: ")
    private val numbered = Regex("[(\\[]?[0-9]{1,2}[.)\\]]\\s")
    private val nameGap = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val pageWords = setOf("chords", "tab", "lyrics")
    /** A credit naming its author, `by Someone`, `Words and music by Someone`, or `Words: Someone`. */
    private val credit = Regex("^(?:(?:words|lyrics|music)(?:\\s*(?:and|&)\\s*(?:words|lyrics|music))?(?:\\s*:\\s*|\\s+by\\s+)|by\\s+)(.+)$", RegexOption.IGNORE_CASE)
    /** A name of one to five capitalized words (with the particles names take) and a year or two in parentheses after it. */
    private val datedName = Regex(
        "^(\\p{Lu}[\\p{L}.'\u2019-]*(?:\\s+(?:\\p{Lu}[\\p{L}.'\u2019-]*|van|von|de|da|del|der|di|du|la|le)){0,4})\\s*" +
            "\\((?:c\\.\\s*)?(?:1[5-9]|20)[0-9]{2}(?:\\s*[-\u2013]\\s*(?:1[5-9]|20)[0-9]{2})?\\)$",
    )
    /** A credit ending in the year of the song, `Words & music by David Bowie 1972`. */
    private val creditYear = Regex("^(.+?),?\\s+((?:1[5-9]|20)[0-9]{2})$")
    /** An artist's name followed by the year of the song, which only a comma tells apart from a name: `David Bowie, 1972`. */
    private val commaYear = Regex("^(.+?),\\s+((?:1[5-9]|20)[0-9]{2})$")
}
