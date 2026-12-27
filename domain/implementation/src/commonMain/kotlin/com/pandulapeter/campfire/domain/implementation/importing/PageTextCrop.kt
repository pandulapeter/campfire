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
import com.pandulapeter.campfire.chordpro.convert.PageTextRepair
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.chordpro.convert.PageTitleLines
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.data.model.importing.StatedSong
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.domain.api.importing.pageLineDirectionsOf
import com.pandulapeter.campfire.domain.api.importing.pageTextLinesOf
import com.pandulapeter.campfire.pageSong.PageLine
import com.pandulapeter.campfire.pageSong.PageSong
import kotlinx.coroutines.CancellationException

/** A page's text cropped to its song by a [PageCropper], before the chord sheet converter reads it. */
internal object PageTextCrop {

    /**
     * A page's song as the crop found it: [text], the kept lines with the lines naming the title and artist, and [body],
     * the same without the ones heading the song, which name its [title] and [artist]. Null [body] where no line heads it.
     * [titledText] is [text] without only the line heading the song that names its artist, and [creditedText]
     * is [text] with the line left out right under its first one, where that may be its artist ([droppedCreditOf]); null for none.
     * [droppedHead] is what the crop leaves out where that is no more than one or both of the page's first two printed
     * lines (trimmed); null where it leaves out anything else, a line that can only be the page's own among them
     * ([PageSongLines.clutterLines], [isMenuRow]). [headClutterChance] is the model's chance of the page's first printed line
     * being the page's own where it is left out, 0 where it is kept. [cutAfterLines] is the
     * lines read, [PageSong.MAX_LINES], where lines past them were left out unread ([PageSongLines.isCut]); null where
     * nothing was cut. [isChordPro] is a page that read as ChordPro before the crop, [isPage] one the app read itself, its
     * structure marks with it, [tempo] the one the page draws the song's strumming at ([PageStrumming]), if any, and [names]
     * the page's lines that may name the song's title or artist: those left out, and those kept under a label.
     * [details] are, by each of the texts above, which of its lines are about the song rather than in it
     * ([PageSongLines.detailLines]), [direction] is the side the page counts the song's columns from, where its marks say
     * ([PageDirection]), [pageTitle] is the page's own title, where it came with one, and [isOfH] is whether the
     * page's own scale, which the crop leaves out, calls the natural B `H` ([ChordSheetConverter.namesH]). [headed] is the
     * same page under the lines its own title names, null where it names none. [stated] is the song the page's data for search
     * engines states and its own title names too, null for none.
     */
    data class CroppedPage(
        val text: String,
        val body: String?,
        val titledText: String,
        val creditedText: String?,
        val title: String?,
        val artist: String?,
        val droppedHead: List<String>?,
        val headClutterChance: Float,
        val cutAfterLines: Int?,
        val isChordPro: Boolean,
        val isPage: Boolean,
        val tempo: Int?,
        val names: List<String>,
        val details: Map<String, Set<Int>>,
        val direction: WritingDirection?,
        val pageTitle: String?,
        val isOfH: Boolean,
        val headed: HeadedPage? = null,
        val stated: PageTitle? = null,
    )

    /** A [page] whose title and artist lines are [names], which its own title tells, in place of the cropper's. */
    data class HeadedPage(
        val names: PageTitleLines,
        val page: CroppedPage,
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
     * [isChordPro] is a page whose song is written in ChordPro already, see [croppedLines].
     */
    suspend fun cropped(text: String, marks: List<PageLineMarks?>?, cropper: PageCropper, logger: Logger, isChordPro: Boolean = false, pageTitle: String? = null, statedSongs: List<StatedSong> = emptyList()): CroppedPage? {
        val pageLines = pageTextLinesOf(text, marks)
        if (marks == null) {
            logger.log("Page crop: ${pageLines.size} lines, no structure marks")
        } else {
            logger.log("Page crop: ${pageLines.size} lines, structure marks for ${marks.size}, ${pageLines.count { it.marks != null }} aligned")
        }
        val found = try {
            cropper.songLinesOf(pageLines)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not crop the page: ${exception.message}")
            null
        } ?: return null
        // The model reads the page as it came, which is what it learned from; ChordPro is its author's, whatever it holds.
        val lines = pageLines.map { it.text }.let { if (isChordPro) it else PageTextRepair.repaired(it) }
        val ownTitle = pageTitle?.let { PageTextRepair.repaired(listOf(it)).single() }
        if (found.isCut) logger.log("Page crop: cut after ${PageSong.MAX_LINES} of ${lines.size} lines")
        val direction = { kept: List<Int> -> pageLineDirectionsOf(text, marks).let { directions -> PageDirection.of(kept.map { lines[it] }, kept.map { directions[it] }) } }
        val page = croppedPage(lines, found, isChordPro, isPage = marks != null, ownTitle, direction)?.copy(stated = ownTitle?.let { own -> PageTitle.ofStated(statedSongs.map { PageTitle(it.title, it.artist) }, own) }) ?: return null
        val names = if (isChordPro || ownTitle == null) null else titleLinesOf(pageLines, lines, found, ownTitle)
        val headed = names?.let { croppedPage(lines, headedBy(it, found), isChordPro, isPage = marks != null, ownTitle, direction, isHeaded = true) }
        return if (names == null || headed?.title == null) page else page.copy(headed = HeadedPage(names, headed))
    }

    /** The lines of a page naming its song that its [ownTitle] names too, of its [lines] as [pageLines] marks them. */
    private fun titleLinesOf(pageLines: List<PageLine>, lines: List<String>, found: PageSongLines, ownTitle: String): PageTitleLines? {
        val kept = found.keptLines.toSet() - found.headerLines.toSet()
        return PageTitleLines.of(
            pageTitle = ownTitle,
            lines = lines.mapIndexed { index, line ->
                val marks = pageLines[index].marks
                PageTitleLines.Line(text = line, size = marks?.size, isHeading = marks?.isHeading == true, isKept = index in kept)
            },
        )
    }

    /** [found] with [names] for its title and artist lines, the line it took for the title left out where it headed the song. */
    private fun headedBy(names: PageTitleLines, found: PageSongLines): PageSongLines {
        val artistLine = names.artist ?: found.artistLine?.takeIf { it != names.title }
        return found.copy(
            keptLines = found.keptLines - found.headerLines.toSet(),
            titleLine = names.title,
            artistLine = artistLine,
            headerLines = listOfNotNull(names.title, artistLine?.takeIf { it == names.artist || it in found.headerLines }).sorted(),
        )
    }

    /**
     * The page of [lines] cropped to what [found] names; null where that is all of it. Where it [isHeaded] by lines chosen for
     * standing in its [ownTitle], that title is no witness of what a colon in them joins.
     */
    private fun croppedPage(lines: List<String>, found: PageSongLines, isChordPro: Boolean, isPage: Boolean, ownTitle: String?, direction: (List<Int>) -> WritingDirection?, isHeaded: Boolean = false): CroppedPage? {
        val cropped = croppedLines(lines, found, isChordPro) ?: return null
        val artist = found.artistLine?.takeIf { it in cropped.heading }?.let { PageTitle.artistOf(lines[it]) }
        val title = found.titleLine?.takeIf { it in cropped.heading }?.let { PageTitle.ofHeading(lines[it], isArtistKnown = artist != null, pageTitle = ownTitle.takeUnless { isHeaded }) }
        val isLabelled = artist != null && !artist.equals(title?.artist, ignoreCase = true) && found.artistLine?.let { ':' in lines[it] } == true && ':' !in artist
        // A shelf of songs where the artist stands is neither the artist nor sung.
        val withHeader = cropped.withHeader.filter { artist != null || it != found.artistLine || it !in cropped.heading }
        val kept = withHeader.toSet()
        // With no title line found, the first line may be the title however the model labels it.
        val detailLines = if (found.titleLine == null) found.detailLines - setOfNotNull(withHeader.firstOrNull()) else found.detailLines
        val details = mutableMapOf<String, Set<Int>>()
        fun textOf(indices: List<Int>) = indices.joinToString("\n") { lines[it] }.also { joined ->
            details[joined] = indices.indices.filterTo(mutableSetOf()) { indices[it] in detailLines }
        }
        return CroppedPage(
            text = textOf(withHeader),
            body = cropped.body?.let(::textOf),
            titledText = textOf(withHeader.filter { it != found.artistLine || it !in cropped.heading }),
            creditedText = droppedCreditOf(lines, cropped.withHeader, found)?.let { credit -> textOf((cropped.withHeader + credit).sorted()) },
            title = title?.title,
            // A label is surer than the half of a heading that may as well be the film or the album.
            artist = if (isLabelled) artist else title?.artist ?: artist,
            droppedHead = droppedHeadOf(lines, cropped.withHeader, found.clutterLines),
            headClutterChance = lines.indexOfFirst { it.isNotBlank() }.let { if (it in cropped.withHeader) 0f else found.clutterChances.getOrNull(it) ?: 0f },
            cutAfterLines = PageSong.MAX_LINES.takeIf { found.isCut },
            isChordPro = isChordPro,
            isPage = isPage,
            tempo = if (isChordPro) null else PageStrumming.of(lines).tempo,
            names = lines.filterIndexed { index, line -> line.isNotBlank() && (index !in kept || ':' in line) },
            details = details,
            direction = direction(withHeader),
            pageTitle = ownTitle,
            isOfH = ChordSheetConverter.namesH(lines),
        )
    }

    /**
     * The trimmed printed lines of [lines] that [kept] leaves out, where they are among the first two and none of them is
     * [clutter] or a menu.
     */
    private fun droppedHeadOf(lines: List<String>, kept: List<Int>, clutter: Set<Int>): List<String>? {
        val printed = lines.indices.filter { lines[it].isNotBlank() }
        val head = printed.take(MAX_DROPPED_HEAD)
        val dropped = printed - kept.toSet()
        return dropped.takeIf { it.isNotEmpty() && it.all { index -> index in head && index !in clutter && !isMenuRow(lines[index]) } }
            ?.map { lines[it].trim() }
    }

    /**
     * The line of [lines] standing alone with the first one [kept] under it, which is where a title has its artist, that
     * [kept] leaves out though the model hardly leans to it being clutter; null for none.
     */
    private fun droppedCreditOf(lines: List<String>, kept: List<Int>, found: PageSongLines): Int? {
        val credit = (kept.firstOrNull { lines[it].isNotBlank() } ?: return null) + 1
        val clutterChance = found.clutterChances.getOrNull(credit) ?: return null
        return credit.takeIf { it !in kept && clutterChance < UNSURE_CLUTTER && !isMenuRow(lines[it]) && lines[it].isNotBlank() && lines.getOrNull(it + 1).isNullOrBlank() }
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
        val header = whole.flatMap(ChordProSplitter::split).singleOrNull()?.let(ChordProParser::parseMetadata) ?: return false
        val title = header.title?.takeIf { it.isNotBlank() } ?: return false
        val artist = header.artist
        // Two lines read as a title and its artist are a page's links as readily as one line alone is, so of those the
        // model has to be less sure that the title is clutter; and where it takes the second for the title, a line of the
        // page over a title alone is far likelier than a header, so there it must hardly lean to clutter at all.
        val isTitleReadAsArtist = page.title != null && page.title == artist && page.title != title
        if (artist != null && page.headClutterChance >= if (isTitleReadAsArtist) UNSURE_CLUTTER else LIKELY_CLUTTER) return false
        val values = setOfNotNull(title, artist, header.subtitle, artist?.let { "$title - $it" }, artist?.let { "$it - $title" })
        if (dropped.any { it !in values } || page.title != null && page.title !in values) return false
        val cropped = converted.songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return false
        return ChordProParser.parseMetadata(cropped).title.let { it.isNullOrBlank() || it in values }
    }

    /**
     * The indices of [lines] that [cropped] keeps of what [found] answers, by the same rules; null where it converts the
     * page whole. Of an [isChordPro] page only what stands before and after its song is left out, and none of the
     * directives right beside it: the model learned chord sheets, and a directive it misjudged would change the song.
     */
    fun croppedLines(lines: List<String>, found: PageSongLines, isChordPro: Boolean = false): CroppedLines? {
        val namedLines = listOfNotNull(found.titleLine, found.artistLine).filter { it in lines.indices }
        val heading = found.headerLines.filter { it in namedLines }.toSet()
        val keptLines = found.keptLines.filter { it in lines.indices } - if (isChordPro) emptySet() else PageStrumming.of(lines).lines
        val songLines = ((if (isChordPro) withDirectives(lines, keptLines - heading) else keptLines) + namedLines).toSet()
        val withHeader = keptText(lines, songLines) ?: return null
        if (withHeader.size == lines.size) return null
        return CroppedLines(
            withHeader = withHeader,
            body = if (heading.isEmpty()) null else keptText(lines, songLines - heading),
            heading = heading,
        )
    }

    /**
     * [page] converted ([convertedAsRead]) under the names it states itself ([CroppedPage.stated]) where another title, or
     * no artist, was read. An artist printed beside the right title stays, as it is spelled with more care than the page's
     * data, which may name the writer; so do both where the page's own title names them and the stated one is another's of
     * which only words of the read title are, a song the page links to; and so does whatever ChordPro names itself.
     */
    fun converted(page: CroppedPage): ConvertedPage? {
        val converted = convertedAsRead(page) ?: return null
        val stated = page.stated?.takeUnless { page.isChordPro } ?: return converted
        val metadata = ChordProParser.parseMetadata(converted.songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return converted)
        val title = metadata.title?.ifBlank { null } ?: converted.title
        val artist = metadata.artist?.ifBlank { null } ?: converted.artist
        val isTitleRead = title != null && stated.isSameTitle(title)
        if (isTitleRead && (artist != null || stated.artist == null)) return converted
        val read = title?.let { PageTitle(it, artist) }
        val isReadNamed = read != null && page.pageTitle != null && read.isNamedBy(page.pageTitle)
        val isAnothers = artist != null && stated.artist?.let(PageTitle(artist, null)::isSameTitle) == false
        if (isReadNamed && isAnothers && PageTitle(stated.title, null).isNamedBy(title)) return converted
        // A title read as the artist was read the wrong way round, and what was read as the title is then the artist.
        val isSwapped = isReadNamed && artist?.let(stated::isSameTitle) == true && !PageTitle(stated.title, null).isNamedBy(title)
        val named = PageTitle(title = if (isTitleRead) title else stated.title, artist = stated.artist ?: if (isSwapped) title else artist?.takeUnless(stated::isSameTitle))
        // With no line known to head the song, the text still opens with the heading the title was read from, which only
        // the converter that read it leaves out.
        val songs = if (page.body == null && isReadNamed) converted.songs else convert(page, page.body ?: page.text, guessesTitle = false, knownTitle = named)
        val song = songs?.flatMap(ChordProSplitter::split)?.singleOrNull() ?: return converted
        val declared = ChordProParser.parseMetadata(song)
        val fields = buildMap {
            if (page.tempo != null && declared.tempo.isNullOrBlank()) put(ChordProMetadataFields.Field.TEMPO, page.tempo.toString())
            if (!declared.title.isNullOrBlank()) put(ChordProMetadataFields.Field.TITLE, named.title)
            if (!declared.artist.isNullOrBlank()) put(ChordProMetadataFields.Field.ARTIST, named.artist.orEmpty())
        }
        return ConvertedPage(songs = listOf(if (fields.isEmpty()) song else ChordProMetadataFields.set(song, fields)), title = named.title, artist = named.artist)
    }

    /**
     * [page] converted ([convertedSongs]). Where it is one song, its title and artist are checked against the page's own
     * title and the page's other names ([PageTitle.witnessed]), and it is told the [CroppedPage.tempo] if it names none.
     * The page is read under the lines its own title names where they tell the two better than what was read
     * ([PageTitleLines.isBetterThan]).
     */
    private fun convertedAsRead(page: CroppedPage): ConvertedPage? {
        val converted = settled(page, convertedSongs(page) ?: return null)
        val headed = page.headed ?: return converted
        val song = converted.songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return converted
        val metadata = ChordProParser.parseMetadata(song)
        if (!headed.names.isBetterThan(title = metadata.title?.ifBlank { null } ?: converted.title, artist = metadata.artist?.ifBlank { null } ?: converted.artist)) return converted
        return bodySongs(headed.page, headed.page.body ?: headed.page.text)?.let { settled(headed.page, it) } ?: converted
    }

    /** [converted], read from [page], with its title and artist settled. */
    private fun settled(page: CroppedPage, converted: ConvertedPage): ConvertedPage {
        val song = converted.songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return converted
        val metadata = ChordProParser.parseMetadata(song)
        val isNamed = !metadata.title.isNullOrBlank()
        val named = PageTitle(title = (if (isNamed) metadata.title else converted.title).orEmpty(), artist = metadata.artist?.ifBlank { null } ?: converted.artist)
        // The converter leaves two names joined by a colon as they are, which the line the cropper is sure of tells apart.
        val isColonSplit = named.artist == null && page.title != null && named.title.split(':', limit = 2).map(String::trim) == listOf(page.artist, page.title)
        // ChordPro that names its song in a directive does so as its author wrote it.
        val settled = if (page.isChordPro && !ChordProParser.parseMetadata(page.text).title.isNullOrBlank()) named else (if (isColonSplit) PageTitle(page.title, page.artist) else named).ordered(page.text, page.pageTitle, song).witnessed(page.pageTitle, page.names)
        val fields = buildMap {
            if (page.tempo != null && metadata.tempo.isNullOrBlank()) put(ChordProMetadataFields.Field.TEMPO, page.tempo.toString())
            if (isNamed && settled.title != named.title) put(ChordProMetadataFields.Field.TITLE, settled.title)
            // A title that was read as the artist leaves none where the other name is nobody's.
            val artist = settled.artist ?: "".takeIf { settled.title == named.artist }
            if (artist != null && !metadata.artist.isNullOrBlank() && artist != named.artist) put(ChordProMetadataFields.Field.ARTIST, artist)
        }
        return ConvertedPage(
            songs = if (fields.isEmpty()) converted.songs else listOf(ChordProMetadataFields.set(song, fields)),
            title = if (isNamed) converted.title else settled.title.ifEmpty { null },
            artist = if (metadata.artist.isNullOrBlank()) settled.artist else converted.artist,
        )
    }

    /**
     * [page] converted as the import converts a chord sheet. Its header lines are left in where the converter reads the
     * song's title from them (or from any other line) itself, since the text's own header wins. A page converted into one
     * song with no title is converted again without them, its [CroppedPage.title] and [CroppedPage.artist] then suggested
     * in their place; and so is one whose title, declared by no label, is what the cropper found to be the artist beside a
     * title of its own, since of two bare lines the converter can only guess which is which. That second conversion
     * guesses no title, which with the header gone could only be the song's first lyric, but a line before the song restating
     * that title and artist is left out by them.
     *
     * A title the two agree on, with no artist read beside it, stays as it is read, and only the artist is suggested
     * ([withCropperArtist]). Where the cropper found none either, the line it left out right under the title is read
     * again ([withDroppedCredit]). Null where the crop holds nothing the converter finds a song in.
     */
    private fun convertedSongs(page: CroppedPage): ConvertedPage? {
        val songs = convert(page, page.text, guessesTitle = true) ?: return null
        val asItIs = ConvertedPage(songs = songs, title = null, artist = null)
        val song = songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return asItIs
        val metadata = ChordProParser.parseMetadata(song)
        withDroppedCredit(page, metadata)?.let { return it }
        if (metadata.title.isNullOrBlank() && page.title == null) withPageTitle(page, metadata, song)?.let { return it }
        val body = page.body ?: return asItIs
        val title = metadata.title
        if (!title.isNullOrBlank() && title.equals(page.title, ignoreCase = true)) return if (metadata.artist.isNullOrBlank() || isArtistLeftIn(page, metadata, song)) withCropperArtist(page, asItIs, metadata) else asItIs
        val isWrongOrder = page.title != null && title.equals(page.artist, ignoreCase = true)
        if (!title.isNullOrBlank() && !(isWrongOrder && convert(page, page.text, guessesTitle = false).orEmpty().none(::hasTitle))) return asItIs
        return bodySongs(page, body) ?: asItIs
    }

    /** The [body] of [page] converted under the names of the lines heading it. */
    private fun bodySongs(page: CroppedPage, body: String): ConvertedPage? =
        convert(page, body, guessesTitle = false, knownTitle = page.title?.let { PageTitle(it, page.artist) })?.let { ConvertedPage(songs = it, title = page.title, artist = page.artist) }

    /**
     * [page], whose [song] neither a line heading it nor the converter titles, converted under the names its own title and
     * the lines over the song share ([PageTitle.ofParts]), which leaves those lines out; null where they share none.
     */
    private fun withPageTitle(page: CroppedPage, metadata: ChordProMetadata, song: String): ConvertedPage? {
        val named = PageTitle.ofParts(page.pageTitle ?: return null, metadata.artist?.ifBlank { null } ?: page.artist, page.text, song) ?: return null
        val songs = convert(page, page.body ?: page.text, guessesTitle = false, knownTitle = named) ?: return null
        return ConvertedPage(songs = songs, title = named.title, artist = named.artist)
    }

    /** Whether the artist's line heading [page] still stands in its [song], whose artist, the same one, is read from another line. */
    private fun isArtistLeftIn(page: CroppedPage, metadata: ChordProMetadata, song: String): Boolean {
        val artist = page.artist?.takeIf { it.equals(metadata.artist, ignoreCase = true) } ?: return false
        return song.lines().any { it.trim().equals(artist, ignoreCase = true) }
    }

    /**
     * [asItIs], titled as the cropper titles it and naming no artist (or the one the cropper found), with the one the
     * cropper found suggested and its line, which would otherwise stand in the song as a lyric, left out; unless without
     * that line the converter reads anything of [metadata] otherwise, as it then had a use for it. A page that names no
     * artist often prints its title twice, and the cropper then takes one of the two for the artist, so the title is no
     * artist here.
     */
    private fun withCropperArtist(page: CroppedPage, asItIs: ConvertedPage, metadata: ChordProMetadata): ConvertedPage {
        val artist = page.artist?.takeUnless { it.equals(page.title, ignoreCase = true) || it.none(Char::isLetterOrDigit) } ?: return asItIs
        val songs = convert(page, page.titledText, guessesTitle = true) ?: return asItIs
        val song = songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return asItIs
        return if (ChordProParser.parseMetadata(song) == metadata) ConvertedPage(songs = songs, title = null, artist = artist) else asItIs
    }

    /**
     * [page] converted with the line it left out right under its title, where the converter then reads that line as the
     * artist and everything else of [metadata] as without it; null where it does not, or an artist or another title is known.
     */
    private fun withDroppedCredit(page: CroppedPage, metadata: ChordProMetadata): ConvertedPage? {
        val isArtistMissing = !metadata.title.isNullOrBlank() && metadata.artist.isNullOrBlank() && page.artist == null
        if (!isArtistMissing || page.title != null && !page.title.equals(metadata.title, ignoreCase = true)) return null
        val songs = convert(page, page.creditedText ?: return null, guessesTitle = true) ?: return null
        val credited = ChordProParser.parseMetadata(songs.flatMap(ChordProSplitter::split).singleOrNull() ?: return null)
        return ConvertedPage(songs = songs, title = null, artist = null).takeIf { !credited.artist.isNullOrBlank() && credited.copy(artists = metadata.artists) == metadata }
    }

    private fun hasTitle(song: String) = !ChordProParser.parseMetadata(song).title.isNullOrBlank()

    /** Every one of [lines] from the first [kept] to the last, and the directives before and after them that at most blank lines part from them. */
    private fun withDirectives(lines: List<String>, kept: List<Int>): List<Int> {
        if (kept.isEmpty()) return kept
        fun isDirective(index: Int) = ChordProDirectives.isKnownDirective(lines[index].trim())
        fun edge(from: Int, beside: IntProgression) = beside.asSequence().takeWhile { lines[it].isBlank() || isDirective(it) }.lastOrNull(::isDirective) ?: from
        val first = kept.min()
        val last = kept.max()
        return (edge(first, first - 1 downTo 0)..edge(last, last + 1..lines.lastIndex)).toList()
    }

    /** The indices of [lines] in [kept], with the blank lines between the first and the last; null for none. */
    private fun keptText(lines: List<String>, kept: Set<Int>): List<Int>? {
        if (kept.isEmpty()) return null
        val first = kept.min()
        val last = kept.max()
        return lines.indices.filter { index -> index in kept || (lines[index].isBlank() && index in first..last) }
    }

    private const val MIN_MENU_LINKS = 3

    /**
     * The chance of being clutter from which a line read as the title of a header of two lines is taken for the page's. Of
     * the labelled pages' songs set under their title and artist alone, the model gave one title in sixteen more than
     * this, and two in three of the menu lines set there in their place.
     */
    private const val LIKELY_CLUTTER = 0.98f

    /**
     * The same where the model takes the second line for the title, and for a line left out under a title. Of the labelled pages' songs set under a menu line and
     * their title, one in seventy such menu lines was given less than this.
     */
    private const val UNSURE_CLUTTER = 0.6f

    /** How many of a page's first lines a crop may leave out and still be found to leave out only the header ([CroppedPage.droppedHead]). */
    private const val MAX_DROPPED_HEAD = 2

    /** The songs of [text], a part of [page], one that is ChordPro already as it is but for the plain lines naming it; null for none. */
    private fun convert(page: CroppedPage, text: String, guessesTitle: Boolean, knownTitle: PageTitle? = null): List<String>? {
        val sheet = ChordSheet.ofPlainText(text, page.direction)
        // The title repeated is no artist, though the cropper may take it for one.
        val named = page.artist?.takeUnless { it.equals(page.title, ignoreCase = true) }
        // Known from nothing but the credit itself (`Autor: Dana Levi`), the name says no more than that line does.
        val knownArtist = named?.takeUnless { name -> page.text.lines().filter { name in it }.let { it.isNotEmpty() && it.all(PageTitle::isWritersCredit) } } ?: PageTitle.of(page.pageTitle)?.artist
        val songs = ChordSheetConverter.convert(
            sheet = sheet,
            normalize = String::normalizedToNfc,
            guessesTitle = guessesTitle,
            knownTitle = knownTitle,
            detailLines = detailLinesIn(sheet, text, page.details[text].orEmpty()),
            knownArtist = knownArtist,
            isPage = page.isPage,
            isPageOfH = page.isOfH,
        )
        return (if (guessesTitle && songs == listOf(text)) listOf(ChordSheetConverter.withPlainHeader(text)) else songs).takeIf { it.any(String::isNotBlank) }
    }

    /**
     * [details], lines of [text], as lines of the [sheet] read from it, which has fewer where the pieces of a lyric with its
     * chords spoken out were joined. That is the song's own, and its details stand before and after it, so each of them
     * is as far from the start or from the end of the sheet as it is on the page.
     */
    private fun detailLinesIn(sheet: ChordSheet, text: String, details: Set<Int>): Set<Int> {
        val lines = text.lines()
        val read = sheet.pages.flatMap { it.lines }
        val joined = lines.size - read.size
        if (joined == 0) return details
        fun printed(line: String) = line.filterNot(Char::isWhitespace)
        return details.mapNotNullTo(mutableSetOf()) { index ->
            listOf(index, index - joined).firstOrNull { at -> read.getOrNull(at)?.let { line -> printed(line.spans.joinToString("") { it.text }) == printed(lines[index]) } == true }
        }
    }
}
