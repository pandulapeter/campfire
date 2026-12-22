/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.domain.api.importing.pageTextLinesOf
import com.pandulapeter.campfire.pageSong.PageSong
import kotlinx.coroutines.CancellationException

/** A page's text cropped to its song by a [PageCropper], before the chord sheet converter reads it. */
internal object PageTextCrop {

    /**
     * A page's song as the crop found it: [text], the kept lines with the lines naming the title and artist, and [body],
     * the same without the ones heading the song, which name its [title] and [artist]. Null [body] where no line heads it.
     * [droppedHead] is what the crop leaves out where that is no more than the page's first one or two printed lines, the
     * ones straight over its first kept line (trimmed); null where it leaves out anything else, a line that can only be the
     * page's own among them ([PageSongLines.clutterLines], [isMenuRow]). [cutAfterLines] is the
     * lines read, [PageSong.MAX_LINES], where lines past them were left out unread ([PageSongLines.isCut]); null where
     * nothing was cut.
     */
    data class CroppedPage(
        val text: String,
        val body: String?,
        val title: String?,
        val artist: String?,
        val droppedHead: List<String>?,
        val cutAfterLines: Int?,
    )

    /**
     * The lines [CroppedPage] is made of, as indices into the page's lines: [withHeader] for its text, [body] for its body,
     * and [heading], the lines heading the song that the body leaves out.
     */
    data class CroppedLines(
        val withHeader: List<Int>,
        val body: List<Int>?,
        val heading: Set<Int>,
    )

    /** What a cropped page converts to: its songs, and the title and artist its header lines name where the songs declare none. */
    data class ConvertedPage(
        val songs: List<String>,
        val title: String?,
        val artist: String?,
    )

    /**
     * [text] with only the lines [cropper] keeps, or null where it is to be converted whole: the cropper keeps every line,
     * finds no song, answers nothing usable, or fails, which [logger] hears. A blank line between two kept lines stays
     * even where the model did not keep it, since the converter tells a song's verses apart by the blank lines between
     * them, and a run of clutter taken out from between two parts still leaves the parts apart.
     *
     * The title and artist lines are kept with the song, except that a body is also made without the ones that head it
     * ([com.pandulapeter.campfire.domain.api.importing.PageSongLines.headerLines]): any other stays in both, since it may
     * be a line of the song the model misjudged, and a misjudged song line must never be lost.
     *
     * [marks] are the structure marks of the page's lines where the app read it itself, read only where they are those
     * of [text]'s lines (`pageTextLinesOf`); [logger] hears whether there were any and how many lines took them.
     */
    suspend fun cropped(text: String, marks: List<PageLineMarks?>?, cropper: PageCropper, logger: Logger): CroppedPage? {
        val pageLines = pageTextLinesOf(text, marks)
        val lines = pageLines.map { it.text }
        if (marks == null) {
            logger.log("Page crop: ${lines.size} lines, no structure marks")
        } else {
            logger.log("Page crop: ${lines.size} lines, structure marks for ${marks.size}, ${pageLines.count { it.marks != null }} aligned")
        }
        val found = try {
            cropper.songLinesOf(pageLines)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not crop the page: ${exception.message}")
            null
        } ?: return null
        val cropped = croppedLines(lines, found) ?: return null
        val title = found.titleLine?.takeIf { it in cropped.heading }?.let { PageTitle.of(lines[it]) }
        if (found.isCut) logger.log("Page crop: cut after ${PageSong.MAX_LINES} of ${lines.size} lines")
        return CroppedPage(
            text = cropped.withHeader.joinToString("\n") { lines[it] },
            body = cropped.body?.joinToString("\n") { lines[it] },
            title = title?.title,
            artist = title?.artist ?: found.artistLine?.takeIf { it in cropped.heading }?.let { PageTitle.artistOf(lines[it]) },
            droppedHead = droppedHeadOf(lines, cropped.withHeader, found.clutterLines),
            cutAfterLines = PageSong.MAX_LINES.takeIf { found.isCut },
        )
    }

    /**
     * The trimmed printed lines of [lines] that [kept] leaves out, where they are at most two, all before its first, and
     * none of them [clutter] or a menu.
     */
    private fun droppedHeadOf(lines: List<String>, kept: List<Int>, clutter: Set<Int>): List<String>? {
        val first = kept.firstOrNull() ?: return null
        val dropped = lines.indices.filter { it !in kept && lines[it].isNotBlank() }
        return dropped.takeIf { it.size in 1..MAX_DROPPED_HEAD && it.all { index -> index < first && index !in clutter && !isMenuRow(lines[index]) } }
            ?.map { lines[it].trim() }
    }

    /** A page's links in a row (`Home | Chords | Tabs`): three or more between bars, where a title sets off one part at most. */
    private fun isMenuRow(line: String) = line.split('|').count(String::isNotBlank) >= MIN_MENU_LINKS

    /**
     * Whether [whole], the page converted uncropped, is to stand rather than the crop [page] converted to [converted]: the
     * crop leaves out only the header [whole] reads its title from ([CroppedPage.droppedHead], each line the title, the
     * artist, the subtitle, or the title and artist as one line), and finds no title of its own [whole] does not read.
     * The model may score a lone title line under its threshold, which the converter would have read; but a clutter line
     * the converter titles the song by is left out all the same, as the song the crop keeps names its own title then.
     */
    fun isOnlyTheHeaderDropped(whole: List<String>, page: CroppedPage, converted: ConvertedPage): Boolean {
        val dropped = page.droppedHead ?: return false
        if (page.title != null) return false
        val header = whole.flatMap(ChordProSplitter::split).singleOrNull()?.let(ChordProParser::parseMetadata) ?: return false
        val title = header.title?.takeIf { it.isNotBlank() } ?: return false
        val artist = header.artist
        val values = setOfNotNull(title, artist, header.subtitle, artist?.let { "$title - $it" }, artist?.let { "$it - $title" })
        if (dropped.any { it !in values }) return false
        val cropped = converted.songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return false
        return ChordProParser.parseMetadata(cropped).title.let { it.isNullOrBlank() || it in values }
    }

    /**
     * The indices of [lines] that [cropped] keeps of what [found] answers, by the same rules; null where it converts the
     * page whole.
     */
    fun croppedLines(lines: List<String>, found: PageSongLines): CroppedLines? {
        val namedLines = listOfNotNull(found.titleLine, found.artistLine).filter { it in lines.indices }
        val songLines = (found.keptLines.filter { it in lines.indices } + namedLines).toSet()
        val heading = found.headerLines.filter { it in namedLines }.toSet()
        val withHeader = keptText(lines, songLines) ?: return null
        if (withHeader.size == lines.size) return null
        return CroppedLines(
            withHeader = withHeader,
            body = if (heading.isEmpty()) null else keptText(lines, songLines - heading),
            heading = heading,
        )
    }

    /**
     * [page] converted as the import converts a chord sheet. Its header lines are left in where the converter reads the
     * song's title from them (or from any other line) itself, since the text's own header wins: only a page converted
     * into one song with no title is converted again without them, its [CroppedPage.title] and [CroppedPage.artist]
     * then suggested in their place. That second conversion guesses no title, which with the header gone could only be
     * the song's first lyric, but a line before the song restating that title and artist is left out by them. Null where
     * the crop holds nothing the converter finds a song in.
     */
    fun converted(page: CroppedPage): ConvertedPage? {
        val songs = convert(page.text, guessesTitle = true) ?: return null
        val asItIs = ConvertedPage(songs = songs, title = null, artist = null)
        val body = page.body ?: return asItIs
        val song = songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return asItIs
        if (!ChordProParser.parseMetadata(song).title.isNullOrBlank()) return asItIs
        val bodySongs = convert(body, guessesTitle = false, knownTitle = page.title?.let { PageTitle(it, page.artist) }) ?: return asItIs
        return ConvertedPage(songs = bodySongs, title = page.title, artist = page.artist)
    }

    /** The indices of [lines] in [kept], with the blank lines between the first and the last; null for none. */
    private fun keptText(lines: List<String>, kept: Set<Int>): List<Int>? {
        if (kept.isEmpty()) return null
        val first = kept.min()
        val last = kept.max()
        return lines.indices.filter { index -> index in kept || (lines[index].isBlank() && index in first..last) }
    }

    private const val MIN_MENU_LINKS = 3

    /** The most lines over a song a crop may leave out and still be found to leave out only the header ([CroppedPage.droppedHead]). */
    private const val MAX_DROPPED_HEAD = 2

    private fun convert(text: String, guessesTitle: Boolean, knownTitle: PageTitle? = null) =
        ChordSheetConverter.convert(ChordSheet.ofPlainText(text), String::normalizedToNfc, guessesTitle = guessesTitle, knownTitle = knownTitle)
            .takeIf { it.any(String::isNotBlank) }
}
