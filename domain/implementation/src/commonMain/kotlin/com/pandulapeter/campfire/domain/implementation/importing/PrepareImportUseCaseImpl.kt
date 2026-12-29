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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.chordpro.abc.AbcText
import com.pandulapeter.campfire.chordpro.abc.AbcToChordPro
import com.pandulapeter.campfire.chordpro.abc.AbcTunes
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLimits
import com.pandulapeter.campfire.chordpro.convert.ChordSheetStructure
import com.pandulapeter.campfire.chordpro.convert.ChordSheetTooLargeException
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.displayTitle
import com.pandulapeter.campfire.data.formats.zip.ArchiveLimitException
import com.pandulapeter.campfire.data.formats.zip.WrappedArchiveException
import com.pandulapeter.campfire.data.model.importing.DamagedDocumentException
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportProgress
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import com.pandulapeter.campfire.data.model.importing.SheetMusicException
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.isOutOfSpace
import com.pandulapeter.campfire.data.model.library.decodeImportedSongText
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.repository.api.ArchiveRepository
import com.pandulapeter.campfire.data.repository.api.DocumentRepository
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PrepareImportUseCase
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.koin.core.annotation.Factory

@Factory
internal class PrepareImportUseCaseImpl(
    private val archiveRepository: ArchiveRepository,
    private val songRepository: SongRepository,
    private val songContentRepository: SongContentRepository,
    private val setlistRepository: SetlistRepository,
    private val styleRepository: StyleRepository,
    private val documentRepository: DocumentRepository,
    private val imageRepository: ImageRepository,
    private val pictureLinks: IncomingPictureLinks,
    private val pageCropper: PageCropper,
    private val logger: Logger,
) : PrepareImportUseCase {

    /**
     * Planned on [Dispatchers.Default] rather than wherever it was asked for, which for the view model is the main
     * thread. Decoding, splitting collections, reading every song header and folding comparable texts is computation.
     */
    override suspend operator fun invoke(
        files: List<ImportedFile>,
        onProgress: (ImportProgress) -> Unit,
    ): ImportPlan = withContext(Dispatchers.Default) { plan(files, onProgress) }

    private suspend fun plan(files: List<ImportedFile>, onProgress: (ImportProgress) -> Unit): ImportPlan {
        val songFiles = mutableListOf<IncomingFile>()
        val setlistFiles = mutableListOf<IncomingFile>()
        val styleFiles = mutableListOf<StylePlanner.IncomingStyle>()
        val documentFiles = mutableListOf<IncomingFile>()
        val imageFiles = mutableListOf<ImportedFile>()
        val triage = ImportTriage()

        // What the import may still hold once everything is unpacked, shared by every archive and plain file of it.
        // The checks here are not redundant with the platform readers: they are what holds for a caller that did not
        // read its files through an ImportBudget.
        var remaining = ImportLimits.MAX_IMPORT_SIZE

        // Loose files share the null origin, and everything unpacked from the picked file at index i has origin i.
        fun sort(file: ImportedFile, origin: Int?) {
            val extension = file.name.substringAfterLast('.', "").lowercase()
            when {
                // Picked along with the songs it sits next to by a "select all" on a volume macOS has written to. It
                // carries the extension of the file it belongs to, and decoded as a song it would be a screen of binary.
                LibraryFiles.isHiddenFileName(file.name) -> triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
                file.unreadReason == ImportedFile.UnreadReason.COULD_NOT_READ -> triage.skip(file.name, SkippedFile.Reason.UNREADABLE_FILE)
                file.unreadReason == ImportedFile.UnreadReason.UNOPENED_ARCHIVE -> triage.skip(file.name, SkippedFile.Reason.UNOPENED_ARCHIVE)
                // Left unread for its size: said to be too large, rather than of a kind the import does not take.
                file.isTooLarge -> triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
                // Read only where it was chosen on its own (see ImportBudget): whether its bytes are a picture is asked
                // once the batch is sorted, and one that is not is skipped then.
                origin == null && file.bytes.isNotEmpty() && LibraryFiles.isImageFileName(file.name) -> imageFiles += file
                // Kept for reading as text under a name that says nothing (see ImportedFile.isPlainTextByContent), so
                // held to the text limit, and a song only where it has the structure of one: a README or a licence
                // next to the songs is not one, and as a text nobody chose it must not become prose that is.
                file.isPlainTextByContent -> when {
                    file.bytes.size > minOf(ImportLimits.MAX_TEXT_FILE_SIZE, remaining) -> triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
                    !ChordSheetStructure.hasSongStructure(file.bytes.decodeLibraryText()) -> triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
                    else -> {
                        remaining -= file.bytes.size
                        songFiles += IncomingFile(file = file, origin = origin)
                    }
                }
                extension !in SONG_EXTENSIONS && extension !in DOCUMENT_EXTENSIONS && extension != SETLIST_EXTENSION &&
                    extension != STYLE_EXTENSION -> triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
                file.bytes.size > minOf(ImportLimits.maxSizeOf(file.name), remaining) -> triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
                // Anything else a song's name was given to (a damaged file, a picture) would be a song of scrambled letters.
                extension in SONG_EXTENSIONS && !LibraryFiles.holdsText(file.bytes, isNamedAsSong = true) -> triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
                else -> {
                    remaining -= file.bytes.size
                    val incoming = IncomingFile(file = file, origin = origin)
                    when (extension) {
                        SETLIST_EXTENSION -> setlistFiles += incoming
                        STYLE_EXTENSION -> styleFiles += StylePlanner.IncomingStyle(file = file, isFromArchive = origin != null)
                        in DOCUMENT_EXTENSIONS -> documentFiles += incoming
                        else -> songFiles += incoming
                    }
                }
            }
        }

        // What the picked file at [origin], called [name], turned out to hold. One that held nothing at all (an empty
        // archive, or one of hidden files alone) is named itself, since nothing it held will be.
        fun sortHeld(held: List<ImportedFile>, name: String, origin: Int) =
            if (held.isEmpty()) triage.skip(name, SkippedFile.Reason.UNSUPPORTED) else held.forEach { sort(file = it, origin = origin) }

        val looseFiles = LooseSongFiles.of(files, songRepository, songContentRepository, imageRepository)
        if (looseFiles.taken.isNotEmpty()) {
            logger.log("Import: ${looseFiles.taken.size} loose files belong to songs, ${looseFiles.restoring.size} of them in the library.")
        }
        val unpacking = UnpackingProgress(files, onProgress)
        files.forEachIndexed { index, arrived ->
            yield()
            // A file a song names is that song's, neither a song of its own nor one the import skips.
            val file = if (index in looseFiles.taken) return@forEachIndexed else looseFiles.songs[index] ?: arrived
            unpacking.start(index)
            val isArchiveByName = LibraryFiles.isArchiveFileName(file.name)
            val staged = file.staged
            when {
                !file.isArchive -> {
                    // Another app's export that is no archive (a JSON document of songs) is the songs it holds, before a
                    // setlist is tried or its name is found unknown. They are numbered within it as an archive's entries
                    // are, since their names are unique only within it.
                    val songs = if (LibraryFiles.isHiddenFileName(file.name)) null else archiveRepository.songsIn(file)
                    if (songs == null) sort(file = file, origin = null) else sortHeld(held = songs, name = file.name, origin = index)
                }
                file.isTooLarge || (staged == null && file.bytes.size > ImportLimits.MAX_ARCHIVE_SIZE) -> triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
                // One that was not staged holds nothing to unpack: the intake and `ImportWork` stage every archive they
                // have bytes of, so it is one that could not be read under an archive's name.
                staged == null -> {
                    logger.log("Could not unpack \"${file.name}\": nothing was staged.")
                    triage.skip(file.name, SkippedFile.Reason.UNREADABLE_FILE)
                }
                else -> try {
                    // Its pictures and attachments are staged on disk, within the staging's budget. The received archive
                    // stays the request's, for Try again, until the request settles.
                    val entries = archiveRepository.unpack(archive = staged, maxSize = remaining, archiveName = file.name, onProgress = unpacking::read)
                    // Everyday document formats are zip archives too (an OpenDocument, a spreadsheet, an e-book), and
                    // their parts are not what anybody picked: one recognised by its bytes alone that holds nothing an
                    // import reads is reported as the one file it was, rather than as the names of its insides.
                    if (isArchiveByName || entries.any { it.isImportable() }) {
                        sortHeld(held = entries, name = file.name, origin = index)
                    } else {
                        triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    // A device without room for what the archive unpacks into is no fault of this file, and a later one
                    // would only run into it again: the whole import ends, saying so rather than skipping files. An
                    // archive past 4 GB that its tool wrapped around has a sentence of its own, which skipping it
                    // would never say.
                    if (exception.isOutOfSpace() || exception is WrappedArchiveException) throw exception
                    logger.log("Could not unpack \"${file.name}\": ${exception.message}")
                    triage.skip(file.name, if (exception is ArchiveLimitException) SkippedFile.Reason.OVERSIZED else SkippedFile.Reason.UNOPENED_ARCHIVE)
                }
            }
            unpacking.finish()
        }

        unpacking.end()
        val pictures = imageFiles.filter { file ->
            val intake = imageRepository.libraryNameOf(file.bytes)
            (intake != ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE)).also { isPicture -> if (!isPicture) triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED) }
        }
        val linkedImages = pictureLinks.planned(files = songFiles.map { it.file }, remainingImageSize = ImportLimits.MAX_IMPORT_IMAGES_SIZE, onProgress = onProgress)
        val parsedSetlists = parseSetlists(setlistFiles, triage, BatchSongNames((songFiles + documentFiles).map { it.origin to it.file.name }))
        val setlistSongs = parsedSetlists.filter { it.origin != null }
            .groupBy({ it.origin!! }) { incoming -> incoming.parsed.setlist.entries.mapTo(hashSetOf()) { it.songFileName } }
        val songs = planSongs(songFiles, documentFiles, setlistSongs, triage, linkedImages, onProgress) + looseFiles.restoring
        return ImportPlan(
            songs = songs,
            setlists = planSetlists(parsedSetlists, songs),
            styles = StylePlanner.plan(
                files = styleFiles,
                libraryStyles = if (styleFiles.isEmpty()) emptyList() else styleRepository.loadStylesIfNeeded().orEmpty(),
                parse = styleRepository::parseStyle,
                onSkipped = { triage.skip(it, SkippedFile.Reason.UNSUPPORTED) },
            ),
            skippedFiles = triage.skipped,
            sourceNames = files.map { it.name },
            imageFiles = pictures,
        )
    }

    /**
     * Every song of the batch under the name its own header gives it, held against the library by [ImportPlanner], with
     * the pictures it brings, its file's and those of [linkedImages] (by address, [IncomingPictureLinks]) it names, and
     * its file's attachments.
     */
    private suspend fun planSongs(
        files: List<IncomingFile>,
        documents: List<IncomingFile>,
        setlistSongs: Map<Int, List<Set<String>>>,
        triage: ImportTriage,
        linkedImages: Map<String, ImportPlan.SongImage>,
        onProgress: (ImportProgress) -> Unit,
    ): List<ImportPlan.SongEntry> {
        val incoming = (files + documents).flatMapIndexed { index, (file, origin) ->
            onProgress(ImportProgress(ImportProgress.Phase.READING, index, files.size + documents.size, file.name))
            // The web's default dispatcher is a queue on its only thread, so yielding between files and songs, and between
            // the pieces of the conversion and of the page model, keeps the page painting and lets a preparation nobody
            // awaits any more notice cancellation. The queue lets the page in once in sixteen yields, so a piece is worth
            // a few milliseconds at most.
            yield()
            try {
                songsOf(incoming = IncomingFile(file, origin), isDocument = index >= files.size, triage = triage, linkedImages = linkedImages)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: ChordSheetTooLargeException) {
                triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
                emptyList()
            } catch (exception: Exception) {
                // A text nothing expected to be unreadable is one file left out, never the end of the whole batch.
                if (exception.isOutOfSpace()) throw exception
                logger.log("Could not read \"${file.name}\": ${exception.message}")
                triage.skip(file.name, SkippedFile.Reason.UNREADABLE_FILE)
                emptyList()
            }
        }
        onProgress(ImportProgress(ImportProgress.Phase.READING, files.size + documents.size, files.size + documents.size))
        onProgress(ImportProgress(ImportProgress.Phase.COMPARING))
        return ImportPlanner.planSongs(
            incoming = incoming,
            // The names come from the scan the app already made, so finding numbered siblings needs no directory
            // listing — on the web a listing opens every file — and only those siblings are read.
            libraryFileNames = songRepository.loadSongsIfNeeded().orEmpty().map { it.fileName },
            setlistSongs = setlistSongs,
            // Past the cache: what matters is the file as it is now, and an import walks files the library has no
            // other reason to hold on to.
            readLibraryText = { fileName -> songContentRepository.loadSongContent(fileName, useCache = false)?.text },
        )
    }

    /** The songs one file of the batch holds, converted, split, and named; none where [triage] is told why it is left out. */
    private suspend fun songsOf(
        incoming: IncomingFile,
        isDocument: Boolean,
        triage: ImportTriage,
        linkedImages: Map<String, ImportPlan.SongImage>,
    ): List<ImportPlanner.IncomingSong> {
        val (file, origin) = incoming
        if (file.leftOutPartCount > 0) logger.log("Import: ${file.leftOutPartCount} parts of a score left out.")
        val original = if (isDocument) null else file.bytes.decodeImportedSongText()
        original?.let(ChordSheetLimits::requireReadable)
        var wholePage: List<String>? = null
        var croppedPage: PageTextCrop.ConvertedPage? = null
        var cutAfterLines: Int? = null
        var unreadPages: String? = null
        val converted = when {
            isDocument -> {
                val extracted = try {
                    documentRepository.extract(file)
                } catch (_: ProtectedDocumentException) {
                    logger.log("Import: a document is protected")
                    triage.skip(file.name, SkippedFile.Reason.PROTECTED_DOCUMENT)
                    return emptyList()
                } catch (_: SheetMusicException) {
                    logger.log("Import: a document is sheet music")
                    triage.skip(file.name, SkippedFile.Reason.SHEET_MUSIC)
                    return emptyList()
                } catch (_: DamagedDocumentException) {
                    logger.log("Import: a document is damaged")
                    triage.skip(file.name, SkippedFile.Reason.UNREADABLE_FILE)
                    return emptyList()
                }
                if (extracted == null) {
                    triage.skip(file.name, SkippedFile.Reason.UNREADABLE_DOCUMENT)
                    return emptyList()
                }
                unreadPages = extracted.unreadPagesOf(file.name)
                ChordSheetConverter.convertInSteps(extracted, String::normalizedToNfc, pageScores = { PageDocumentCrop.scoresOf(extracted, pageCropper, logger) }, pause = ::yield)
            }
            file.name.endsWith(LibraryFiles.TEXT_EXTENSION, true) || file.isPlainTextByContent -> if (AbcText.isAbc(original!!)) {
                // Asked first: the chord sheet converter would read ABC's bracketed note groups (`[CEG]`) as chords
                // and the rest as prose, where each tune is a song with a chord grid and the tune kept whole.
                AbcTunes.split(original).map { tune -> AbcToChordPro.convert(tune).text }
            } else {
                val read = ChordSheetConverter.convertInSteps(ChordSheet.ofPlainText(original, PageDirection.of(original, file.pageMarks)), String::normalizedToNfc, isPage = file.pageMarks != null, pause = ::yield)
                val isChordPro = read == listOf(original) || ChordSheetConverter.isWritten(original)
                val whole = if (read == listOf(original)) listOf(ChordSheetConverter.withPlainHeader(original)) else read
                val tunes = if (file.pageMarks != null) tunesAmong(original) else null
                // A page's clutter is cropped before the converter reads it, but never from pasted ChordPro, which is a
                // song somebody wrote; a page the app read by its address has the site around it all the same. A crop the
                // converter finds nothing in is no crop, so the whole page stands, as it does for one that leaves out
                // only the header the converter reads.
                val cropped = if (tunes == null && file.isPageText && (!isChordPro || file.pageMarks != null)) PageTextCrop.cropped(original, file.pageMarks, pageCropper, logger, isChordPro, file.pageTitle, file.statedSongs) else null
                cropped?.let(PageTextCrop::converted)
                    ?.takeUnless { converted ->
                        PageTextCrop.isOnlyTheHeaderDropped(whole, cropped, converted).also { if (it) logger.log("Page crop: only the header left out, converted whole") }
                    }
                    ?.also { wholePage = whole; croppedPage = it; cutAfterLines = cropped.cutAfterLines }?.songs
                    ?: tunes?.map { tune -> AbcToChordPro.convert(tune).text }?.also { wholePage = read }
                    ?: whole
            }
            else -> listOf(original!!)
        }
        if (converted.sumOf { it.encodeToByteArray().size.toLong() } > ImportLimits.MAX_TEXT_FILE_SIZE) {
            triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
            return emptyList()
        }
        val isConverted = isDocument || converted != listOf(original)
        val parts = converted.flatMap(ChordProSplitter::split)
        if (parts.isEmpty()) {
            triage.skip(file.name, if (isDocument) SkippedFile.Reason.UNREADABLE_DOCUMENT else SkippedFile.Reason.UNSUPPORTED)
            return emptyList()
        }
        // Offered only to a page that is one song, which is what opens the editor where Use the whole page is.
        val wholePageText = wholePage?.takeIf { parts.size == 1 }?.flatMap(ChordProSplitter::split)?.joinToString("\n") { it.prettified() }
        val (arrivedAttachments, arrivedPictures) = file.images.partition { it.isAttachment }
        val images = linkedImages + IncomingImages.planned(arrivedPictures, imageRepository)
        val attachments = IncomingImages.planned(arrivedAttachments, imageRepository)
        val songs = parts.map { part ->
            yield()
            // Every song is named by its own header, whichever file it arrived in. The name a file came under is
            // only worth anything where the song inside it declares no title: then it is what titles the song,
            // and a collection's parts do not even have that, since the file they came from named none of them.
            val fallbackTitle = if (parts.size == 1) file.baseName else ""
            // All sources share the same formatter after conversion and splitting, and before naming or
            // comparing. The editor's manual action uses it too. Notation conversion still precedes formatting.
            val (text, songImages) = IncomingImages.rewritten(
                text = (if (isConverted && !file.isPageText) part.titledIfUntitled(fallbackTitle) else part).prettified(),
                planned = images,
                plannedAttachments = attachments,
            )
            val metadata = ChordProParser.parseMetadata(text)
            ImportPlanner.IncomingSong(
                fileName = songRepository.importFileName(fallbackTitle = fallbackTitle, text = text),
                text = text,
                sourceFileName = file.name.takeIf { parts.size == 1 },
                isConverted = isConverted,
                origin = origin,
                title = metadata.displayTitle(fallback = fallbackTitle),
                artist = metadata.artist.orEmpty(),
                images = songImages,
                wholePageText = wholePageText?.takeIf { it != text },
                pageTitle = croppedPage?.title?.takeIf { parts.size == 1 },
                pageArtist = croppedPage?.artist?.takeIf { parts.size == 1 },
                cutAfterLines = cutAfterLines,
                leftOutPartCount = file.leftOutPartCount,
            )
        }
        // Formatting adds section separators and a final newline; keep the resulting text within the same
        // limit as converted input, so a file at the boundary is not written too large to read back.
        if (songs.sumOf { it.text.encodeToByteArray().size.toLong() } > ImportLimits.MAX_TEXT_FILE_SIZE) {
            triage.skip(file.name, SkippedFile.Reason.OVERSIZED)
            return emptyList()
        }
        unreadPages?.let { triage.skip(it, SkippedFile.Reason.UNREADABLE_FILE) }
        return songs
    }

    /**
     * The ABC tunes the [text] of a page the app read prints among lines that are no song themselves, which ChordPro
     * holding a tune, or chord rows over lyrics beside one, are; null for none. Never asked of a paste, whose words beside
     * a tune are what somebody chose to bring.
     */
    private fun tunesAmong(text: String): List<String>? {
        val tunes = AbcTunes.among(text).ifEmpty { return null }
        val tuneLines = tunes.flatMap { it.lines() }.toSet()
        val rest = text.lines().filterNot { it in tuneLines }.joinToString("\n")
        return tunes.takeUnless { ChordSheetConverter.isWritten(rest) || ChordSheetStructure.hasSongStructure(rest) }
    }

    /** A setlist file of the batch as it was read, before the songs it names are known. */
    private class SetlistFile(val file: ImportedFile, val origin: Int?, val parsed: ParsedSetlist)

    private suspend fun parseSetlists(files: List<IncomingFile>, triage: ImportTriage, songNames: BatchSongNames) = files.mapNotNull { (file, origin) ->
        yield()
        val parsed = try {
            setlistRepository.parseSetlist(file.bytes.decodeLibraryText())
        } catch (_: NewerSetlistException) {
            triage.skip(file.name, SkippedFile.Reason.NEWER_VERSION)
            return@mapNotNull null
        }
        if (parsed == null) triage.skip(file.name, SkippedFile.Reason.UNSUPPORTED)
        parsed?.let { SetlistFile(file = file, origin = origin, parsed = it.copy(setlist = songNames.respelled(it.setlist, origin))) }
    }

    /**
     * Every setlist of the batch held against the library by [ImportPlanner], one translated from another app's set with
     * its songs found by title first ([SetlistSongTitles]).
     */
    private suspend fun planSetlists(
        setlists: List<SetlistFile>,
        songs: List<ImportPlan.SongEntry>,
    ): List<ImportPlan.SetlistEntry> {
        val songFileNames = ImportPlanner.plannedSongFileNames(songs)
        // Read only for a setlist that has songs to find by title, which no setlist of Campfire's own has.
        var librarySongs: List<Song>? = null
        val incoming = setlists.map { incoming ->
            yield()
            val titles = incoming.file.setlistSongTitles
            if (titles.isNotEmpty() && librarySongs == null) librarySongs = songRepository.loadSongsIfNeeded().orEmpty()
            val setlist = SetlistSongTitles.resolved(
                setlist = incoming.parsed.setlist,
                titles = titles,
                origin = incoming.origin,
                batchFileNames = songFileNames.forOrigin(incoming.origin),
                songs = songs,
                librarySongs = librarySongs.orEmpty(),
            )
            ImportPlanner.IncomingSetlist(setlist = setlist, sourceFileName = incoming.file.name, origin = incoming.origin, isDated = incoming.parsed.isDated)
        }
        return ImportPlanner.planSetlists(
            incoming = incoming,
            librarySetlists = setlistRepository.loadSetlistsIfNeeded().orEmpty(),
            songFileNames = songFileNames,
        )
    }

    private fun String.prettified() = ChordProPrettifier.prettify(ChordProNotation.convertText(this, ChordNotation.STANDARD, ChordNotation.STANDARD))

    /**
     * Whether this is a file an import would read anything from: not hidden, a song, a document, a setlist, or a style by
     * its name, and actually read. A bare `.json` does not count, since inside another app's container it is that app's
     * configuration, and neither does an entry handed over unread, or an empty one, which holds nothing to import. A
     * text kept for its bytes, and a `.txt`, count only with the structure of a song (or a `.txt` too large to tell):
     * an e-book's chapters and a licence are texts too, and the container they came in is the one file that was picked.
     */
    private fun ImportedFile.isImportable(): Boolean {
        val extension = name.substringAfterLast('.', "")
        return !LibraryFiles.isHiddenFileName(name) && (bytes.isNotEmpty() || isTooLarge) && when {
            isPlainTextByContent -> ChordSheetStructure.hasSongStructure(bytes.decodeLibraryText())
            extension.equals(LibraryFiles.TEXT_EXTENSION.removePrefix("."), ignoreCase = true) ->
                isTooLarge || ChordSheetStructure.hasSongStructure(bytes.decodeLibraryText())
            else -> extension.lowercase() in SONG_EXTENSIONS || extension.lowercase() in DOCUMENT_EXTENSIONS ||
                name.endsWith(LibraryFiles.SETLIST_EXTENSION, ignoreCase = true) || extension.lowercase() == STYLE_EXTENSION
        }
    }

    /** The files of the batch that are left out, by why, as the preparation comes across them. */
    private class ImportTriage {
        val skipped = mutableListOf<SkippedFile>()

        fun skip(name: String, reason: SkippedFile.Reason) {
            skipped += SkippedFile(name, reason)
        }
    }

    /** A file of the batch and which picked file it came out of, see [ImportPlan.SongEntry.origin]. */
    private data class IncomingFile(val file: ImportedFile, val origin: Int?)

    private companion object {
        /** The ChordPro family plus plain text, without the dots, which is how a file name is asked for its type. */
        val SONG_EXTENSIONS = (LibraryFiles.SONG_EXTENSIONS + LibraryFiles.TEXT_EXTENSION).mapTo(mutableSetOf()) { it.removePrefix(".") }
        val DOCUMENT_EXTENSIONS = (LibraryFiles.DOCUMENT_EXTENSIONS + LibraryFiles.LEGACY_DOCUMENT_EXTENSION).mapTo(mutableSetOf()) { it.removePrefix(".") }

        /** ".setlist.json" ends in this, and a plain ".json" is worth trying to parse as a setlist too. */
        const val SETLIST_EXTENSION = "json"

        val STYLE_EXTENSION = LibraryFiles.STYLE_EXTENSION.removePrefix(".")
    }
}
