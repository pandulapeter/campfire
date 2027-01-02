/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

import com.pandulapeter.campfire.data.model.importing.ImportLimits

/**
 * What the files of the library are called. This is vocabulary rather than a storage detail: a song's identity is its
 * file name, so the import rules, the storage layer and the file types registered with each operating system all have
 * to agree about what a song file looks like.
 */
object LibraryFiles {

    /** What Campfire writes, and the one it asks each system to open with it by default. */
    const val SONG_EXTENSION = ".cho"

    /**
     * Every extension a ChordPro song is found under, the preferred one first. These are read from the library
     * folder, offered by the pickers and registered as file types.
     *
     * The list is the one the ChordPro project itself names; Campfire recognises all of them but only ever writes
     * [SONG_EXTENSION].
     */
    val SONG_EXTENSIONS = listOf(SONG_EXTENSION, ".chopro", ".chordpro", ".crd", ".chord", ".pro")

    /** A file that holds several songs separated by `{new_song}` is just as often a plain text file. */
    const val TEXT_EXTENSION = ".txt"

    const val SETLIST_EXTENSION = ".setlist.json"

    /**
     * A style of the library, one backing style per file. An extension of its own rather than [SONG_EXTENSION], although
     * the text is ChordPro: an import files a `.cho` entry as a song, so the extension is what keeps a library backup's
     * styles out of this and later versions' songs. 5.8.2 and earlier, not knowing it, read an entry of an unknown name
     * by its content, and so still offer a backup's styles as songs.
     */
    const val STYLE_EXTENSION = ".style"

    /** What its reader put on one song for themselves, see `SongNotes`. */
    const val NOTES_EXTENSION = ".notes.json"

    const val ARCHIVE_EXTENSION = ".zip"

    /**
     * The folder an archive keeps the pictures and attachments of its songs in, at its root: where Campfire's export and
     * a shared copy write them, and where an import looks for them first.
     */
    const val ARCHIVE_FILES_FOLDER = "images/"

    /** ABC notation's tunes, one song per tune; see [FOREIGN_SONG_EXTENSIONS]. */
    const val ABC_EXTENSION = ".abc"

    /** ChordPro Manager's songs, ChordPro under the program's own layout directives; see [FOREIGN_SONG_EXTENSIONS]. */
    const val CHORDPRO_MANAGER_EXTENSION = ".cpm"

    /**
     * MusicXML scores, what every notation program exports: text under [SCORE_EXTENSION] (or under `.xml`, told by its
     * root element, see [FOREIGN_SONG_EXTENSIONS]), and a zip archive of one under [SCORE_ARCHIVE_EXTENSION], which is
     * unpacked as any archive is. Each score is one song.
     */
    const val SCORE_EXTENSION = ".musicxml"
    const val SCORE_ARCHIVE_EXTENSION = ".mxl"

    /**
     * The song files of other apps that are text of a format of their own: OnSong's `.onsong`, ChordPro Manager's `.cpm`,
     * ABC notation's `.abc`, and MusicXML's `.musicxml`.
     * Read with the text limit and translated into ChordPro by the import, never part of the library. Only `.abc` and
     * `.musicxml` are registered as Open with types (with [SCORE_ARCHIVE_EXTENSION]), and never as their default handler:
     * they are formats of their own rather than another app's, and Campfire is no editor of them.
     */
    val FOREIGN_SONG_EXTENSIONS = listOf(".onsong", CHORDPRO_MANAGER_EXTENSION, ABC_EXTENSION, SCORE_EXTENSION)

    /**
     * The setlists of other apps that are text of a format of their own: OpenSongApp's `.osts`, one set's XML, which
     * OpenSong itself keeps without an extension. Read with the text limit and translated into a setlist by the import.
     */
    val FOREIGN_SETLIST_EXTENSIONS = listOf(".osts")

    /**
     * The exports of other apps that are JSON under a name of their own: JustChords' `.justchords`, which OpenSongApp
     * exports its sets as too. Read with the text limit and as JSON by their name, never sniffed: the songs they hold
     * become songs, their playlists nothing. JSON in general belongs to everyone, but these are one app's own format,
     * so on iOS they are an imported type the share extension takes.
     */
    val FOREIGN_JSON_EXTENSIONS = listOf(".justchords")

    /**
     * The library backups of other apps that are zip archives under a name of their own: SongbookPro's whole-library
     * `.sbpbackup` and the `.sbp` it shares a set or a song as, and OpenSongApp's `.osb` of its song folders, `.osbs` of
     * its sets, and `.ossb` of one set with its songs. Named so that an archive is looked inside when it holds one; a file
     * under any other unknown name is still unpacked when its bytes are a zip archive (see [isZipArchive]), as OnSong's
     * `.backup` is: other programs use that extension too, so its name says nothing.
     */
    val LIBRARY_BACKUP_EXTENSIONS = listOf(".sbpbackup", ".sbp", ".osb", ".osbs", ".ossb")

    /** Document inputs converted locally to ChordPro, never registered as system Open with file types. */
    val DOCUMENT_EXTENSIONS = listOf(".pdf", ".docx")

    /** Read only far enough to report the obsolete binary Word format as an unreadable document. */
    const val LEGACY_DOCUMENT_EXTENSION = ".doc"

    /**
     * Everything an import will look inside, whether or not Campfire registers itself for it. Documents, plain text,
     * zip and JSON belong to everyone: the app happily reads one that is handed to it, but claiming them system wide would
     * put Campfire in the way of every archive and note on the device. A style is Campfire's own, but read only out of a
     * library backup or a file picked in the app, never offered to the system either.
     */
    val IMPORTABLE_EXTENSIONS = SONG_EXTENSIONS + DOCUMENT_EXTENSIONS + LIBRARY_BACKUP_EXTENSIONS + FOREIGN_SONG_EXTENSIONS +
        FOREIGN_SETLIST_EXTENSIONS + FOREIGN_JSON_EXTENSIONS +
        listOf(STYLE_EXTENSION, TEXT_EXTENSION, ARCHIVE_EXTENSION, SCORE_ARCHIVE_EXTENSION, ".json", LEGACY_DOCUMENT_EXTENSION)

    /** Whether a file called [name] is unpacked for what it holds by its name alone: a zip, another app's backup, or a compressed score. */
    fun isArchiveFileName(name: String) = (LIBRARY_BACKUP_EXTENSIONS + ARCHIVE_EXTENSION + SCORE_ARCHIVE_EXTENSION).any { name.endsWith(it, ignoreCase = true) }

    /** Whether an import knows a file called [name] by its extension, and so never has to look at its bytes to decide. */
    fun isImportableFileName(name: String) = IMPORTABLE_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }

    /** Whether a file called [name] is a document by its extension, the obsolete binary Word format included. */
    fun isDocumentFileName(name: String) = (DOCUMENT_EXTENSIONS + LEGACY_DOCUMENT_EXTENSION).any { name.endsWith(it, ignoreCase = true) }

    /**
     * Whether [bytes] start the way a zip archive does: with a local file header, or with the end of the central
     * directory where the archive is empty. Asked of every file but a document, whatever its name says: the other
     * apps' library backups are mostly zip archives under a name of their own, and a backup renamed `.txt` or `.json`
     * on its way over is still one, where no text starts with these bytes. A `.docx` is a zip archive too, and is read
     * as the document its name says it is.
     */
    fun isZipArchive(bytes: ByteArray) = bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
        ((bytes[2] == 3.toByte() && bytes[3] == 4.toByte()) || (bytes[2] == 5.toByte() && bytes[3] == 6.toByte()))

    /**
     * Whether [bytes] start as Apple's binary property list does, which a set shared from OnSong is, as an `.archive` or an
     * `.onsongarchive`. The first is other programs' extension too, so it is told by its bytes, and what it holds by reading it.
     */
    fun isBinaryPropertyList(bytes: ByteArray) = bytes.startsWith(PROPERTY_LIST_SIGNATURE)

    /**
     * Whether [bytes], a file or its first bytes, hold text as [decodeLibraryText] reads them, UTF-16 without a byte order
     * mark included: none of its first [ImportLimits.SNIFF_LENGTH] bytes is a NUL, after decoding (no text holds one, and
     * every binary format of a library's neighbourhood does, a PNG, a database, and a zip within their headers), nor is it
     * a PDF, whose first page may be all text, and at most one in fifty of those characters is a control character no text
     * needs (tab, line and page breaks aside, the vertical tab included, which a slide or a document puts on the clipboard
     * for every line broken within a paragraph). One such character is always allowed in bytes holding no NUL: a DOS end of
     * file in a song of a few words. The NULs ending a file that [isNamedAsSong] are an old tool's padding, not counted;
     * under any other name they are the start of a binary file's. An empty file holds none to object to.
     *
     * A file that [isNamedAsSong] and is well-formed UTF-8 with a word in it is a text whatever else is in it: every song the
     * library writes is, so what it exported is never refused for what somebody once pasted into it, and the bytes
     * of a picture or a compressed file are not UTF-8.
     */
    fun holdsText(bytes: ByteArray, isNamedAsSong: Boolean = false): Boolean {
        val prefix = if (bytes.size > ImportLimits.SNIFF_LENGTH) bytes.copyOf(ImportLimits.SNIFF_LENGTH) else bytes
        if (prefix.startsWith(PDF_SIGNATURE)) return false
        var controls = 0
        val decoded = prefix.decodeLibraryText()
        val text = if (isNamedAsSong) decoded.trimEnd('\u0000') else decoded
        if (text.isEmpty()) return decoded.isEmpty()
        if (isNamedAsSong && text.any(Char::isLetterOrDigit) && bytes.isUtf8()) return true
        for (character in text) {
            if (character == '\u0000') return false
            if (character < ' ' && character != '\t' && character != '\n' && character != '\r' && character != '\u000B' && character != '\u000C') controls++
        }
        // Allowed one only where no byte is a NUL: bytes taken for UTF-16 by their NULs, a binary header, are held to the share.
        return (controls <= 1 && prefix.none { it == ZERO }) || controls * 50 <= text.length
    }

    private fun ByteArray.startsWith(signature: ByteArray) = size >= signature.size && signature.indices.all { this[it] == signature[it] }

    private val PROPERTY_LIST_SIGNATURE = "bplist00".encodeToByteArray()

    private val PDF_SIGNATURE = "%PDF-".encodeToByteArray()

    private const val ZERO: Byte = 0

    /**
     * The extensions of what sits next to songs in a folder or an archive and is never text: images, recordings,
     * videos, databases, programs and fonts. A file of such a name is left unread without even a peek at its bytes.
     */
    val BINARY_EXTENSIONS = listOf(
        ".png", ".jpg", ".jpeg", ".gif", ".heic", ".heif", ".webp", ".bmp", ".tif", ".tiff", ".ico",
        ".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg", ".opus", ".aif", ".aiff", ".mid", ".midi",
        ".mp4", ".m4v", ".mov", ".avi", ".mkv", ".webm",
        ".db", ".sqlite", ".sqlite3", ".hive",
        ".exe", ".dll", ".so", ".apk", ".jar",
        ".ttf", ".otf", ".woff", ".woff2",
    )

    /** Whether a file called [name] is one of the [BINARY_EXTENSIONS]. */
    fun isBinaryFileName(name: String) = BINARY_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }

    /**
     * The extensions of the pictures a song can show, one per format, which is the extension Campfire names a picture
     * with: the one its bytes say, never the one it arrived with.
     */
    val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".gif", ".webp")

    /**
     * The names a picture arrives under on its own (picked, dropped, shared, or opened with), the formats the library
     * refuses included, so that the import can say why it was not taken rather than call it unsupported. Read only where
     * somebody chose the file itself: in a folder or an archive a picture is read only for a song that names it. Not
     * `.svg`, which is text: the folder walks peek at it as they do at any text, and would then read it whole.
     */
    val IMAGE_FILE_EXTENSIONS = IMAGE_EXTENSIONS + listOf(".jpeg", ".heic", ".heif", ".avif")

    /** Whether a file called [name] is one of the [IMAGE_FILE_EXTENSIONS]. */
    fun isImageFileName(name: String) = IMAGE_FILE_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }

    /**
     * The extensions a file attached to a song may have, lowercase, as it arrived: documents, recordings, videos,
     * pictures (kept as they are, never re-encoded as a song's picture is), and other programs' music formats. Nothing
     * that runs or a browser executes: an attachment arrives from a shared link or another person's synced song too, and
     * opening one must never run anything.
     */
    val ATTACHMENT_EXTENSIONS = listOf(
        ".pdf", ".txt", ".md", ".rtf", ".doc", ".docx", ".odt", ".xls", ".xlsx", ".ods", ".ppt", ".pptx", ".odp",
        ".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg", ".opus", ".aif", ".aiff", ".mid", ".midi",
        ".mp4", ".m4v", ".mov", ".webm", ".mkv",
        ".png", ".jpg", ".jpeg", ".gif", ".webp", ".heic", ".tif", ".tiff",
        ".gp", ".gp3", ".gp4", ".gp5", ".gpx", ".mscz", ".musicxml", ".mxl", ".abc",
    )

    /** Whether a file called [name] is of a type a song can attach. */
    fun isAttachmentFileName(name: String) = ATTACHMENT_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }

    /** The fewest and the most hex digits of its SHA-256 a library file is named by, see [isLibraryImageName]. */
    const val MIN_IMAGE_NAME_DIGITS = 16
    const val MAX_IMAGE_NAME_DIGITS = 64

    /**
     * Whether [name] is a picture of the library: lowercase hex digits of its content's SHA-256 (at least
     * [MIN_IMAGE_NAME_DIGITS], more where another picture already took the shorter name) and one of the
     * [IMAGE_EXTENSIONS]. Nothing else in the files folder is the library's: a name of this shape cannot collide
     * across case or Unicode form, is never normalized, and says what the file holds, so no rule that keeps two
     * spellings of a song apart is needed for it, and a file somebody put into the folder by hand is left alone.
     */
    fun isLibraryImageName(name: String) = isContentName(name, IMAGE_EXTENSIONS)

    /**
     * Whether [name] is a file attached to a song, named as a picture is ([isLibraryImageName]) but with one of the
     * [ATTACHMENT_EXTENSIONS], lowercase. A picture's name is an attachment's too: identical bytes are one file, whether
     * one song shows them and another attaches them.
     */
    fun isLibraryAttachmentName(name: String) = isContentName(name, ATTACHMENT_EXTENSIONS)

    /** Whether [name] is a file of `library/files`: a picture or an attachment, see [LibraryCollections.FILES]. */
    fun isLibraryFileName(name: String) = isLibraryImageName(name) || isLibraryAttachmentName(name)

    /** Whether [name] is a picture of `library/note-pictures`: always the whole SHA-256, which one of `library/files` hardly ever is. */
    fun isNotePictureName(name: String) = isLibraryImageName(name) && name.indexOf('.') == MAX_IMAGE_NAME_DIGITS

    /**
     * Whether a library file called [name] holds content whose SHA-256 is [contentHashHex] (lowercase hex): what tells a
     * file that is what its name says from one damaged or put there by hand, which nothing copies anywhere.
     */
    fun isLibraryFileNamedFor(name: String, contentHashHex: String) =
        isLibraryFileName(name) && contentHashHex.startsWith(name.substringBeforeLast('.'))

    private fun isContentName(name: String, extensions: List<String>): Boolean {
        val extension = extensions.firstOrNull { name.endsWith(it) } ?: return false
        val digits = name.length - extension.length
        return isHex(name, length = digits, lengths = MIN_IMAGE_NAME_DIGITS..MAX_IMAGE_NAME_DIGITS)
    }

    /** Whether the first [length] characters of [name] are lowercase hex digits, as many as [lengths] allows. */
    private fun isHex(name: String, length: Int, lengths: IntRange) =
        length in lengths && (0 until length).all { name[it] in '0'..'9' || name[it] in 'a'..'f' }

    /**
     * Whether [name] is a file some tool wrote for itself rather than one somebody put there: macOS leaves an
     * AppleDouble `._name.cho` next to every file it copies to a volume that cannot hold extended attributes, under
     * the extension of the file it belongs to, and a `.DS_Store` in every folder it has shown. Every system marks
     * these the same way, with a leading dot, and no name the app writes starts with one.
     */
    fun isHiddenFileName(name: String) = name.startsWith(HIDDEN_NAME_PREFIX)

    /**
     * Whether a file called [name] in the songs folder is a song. Campfire writes [SONG_EXTENSION], but a folder the
     * user can also open in a file manager will hold whatever they put in it, and every ChordPro extension names the
     * same thing. The library scan and the listing sync works from both ask this, which is what keeps them agreeing
     * about which files exist: one that only sync saw would be uploaded without ever being shown, and one that only
     * the scan saw would never leave the device.
     */
    fun isSongFileName(name: String) = !isHiddenFileName(name) && SONG_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }

    /** The same question about the setlists folder. */
    fun isSetlistFileName(name: String) = !isHiddenFileName(name) && name.endsWith(SETLIST_EXTENSION, ignoreCase = true)

    /** The same question about the styles folder. */
    fun isStyleFileName(name: String) = !isHiddenFileName(name) && name.endsWith(STYLE_EXTENSION, ignoreCase = true)

    /**
     * The same question about the notes folder, whose files are named by the whole SHA-256 of the song they are about in
     * lowercase hex (`SongNotes.fileNameFor`), or so and then numbered by [conflictCopyName]: one version of a document changed
     * on two devices, which would be lost if it were not listed. Anything else there was put there by hand and is left alone.
     */
    fun isNotesFileName(name: String): Boolean {
        val unnumbered = withoutConflictCopyNumbers(name)
        return unnumbered.endsWith(NOTES_EXTENSION) && isHex(unnumbered, length = unnumbered.length - NOTES_EXTENSION.length, lengths = 64..64)
    }

    /**
     * What stands between the artist and the title in a song's normalized file name, the one piece of a library name
     * that is structure rather than the user's own text, which has no spaces around it to hold it apart from the
     * words: `tukorfurogep-arviz`. Each half is normalized on its own and the dash is put back between them, so the
     * name still says where the artist ends instead of reading as one run of underscored words.
     */
    private const val NORMALIZED_ARTIST_TITLE_SEPARATOR = "-"

    /**
     * The longest a name may be before its extension. Long enough for any title somebody actually writes, short
     * enough to survive the path limits of every file system the library can end up on.
     */
    const val MAX_NAME_BYTES = 120

    /**
     * [base] reduced to what every file system, shell and cloud service agrees about: lowercase unaccented words
     * joined with underscores, capped at [MAX_NAME_BYTES] and never empty. The extension is the caller's to add.
     *
     * Every name the app writes is built this way, which is why the rule is vocabulary rather than any one caller's
     * own business. It is the name a file leaves the app under, where whatever is on the other side reads it instead
     * of Campfire — a shell that needs every space escaped, a service that lowercases a name behind one's back, a
     * file system that cannot store an "ő" — and it is equally the name a song is stored under, so that a library
     * assembled out of imports, hand written files and songs written in the app reads as one set rather than as the
     * spelling habits of everywhere its files have been.
     *
     * Three of the rules are about the same thing: the same song, written down by two people, has to arrive at one
     * name. A title is as readily typed "&" as "and" and a credit "feat." as "ft", and neither difference is one the
     * library should file under two names.
     */
    fun normalizedName(base: String): String {
        val folded = StringBuilder()
        var isAfterForeignCharacter = false
        // Composed first, and before the case is folded, which does not commute with it for every script: the same
        // name is decomposed on macOS and iOS and composed everywhere else, and the fold below keeps a mark that follows
        // a non-Latin letter, so the two forms would be two names. Composing is also what keeps the rule idempotent
        // across platforms - a name this produced on a Mac is handed back to it by the file system in the other form.
        val text = base.normalizedToNfc().lowercase()
        var index = 0
        while (index < text.length) {
            val character = text[index]
            val low = text.getOrNull(index + 1)
            // A letter outside the Basic Multilingual Plane is two surrogates, neither of which is a letter to Char, so
            // the pair is weighed as the one character it is.
            if (character.isHighSurrogate() && low != null && low.isLowSurrogate()) {
                val isKept = isSupplementaryLetter(SUPPLEMENTARY_START + ((character.code - HIGH_SURROGATE_START) shl 10) + (low.code - LOW_SURROGATE_START))
                if (isKept) folded.append(character).append(low) else folded.append(NAME_SEPARATOR)
                isAfterForeignCharacter = isKept
                index += 2
                continue
            }
            index++
            if (character in APOSTROPHES) continue
            val isForeignCharacter = when {
                character.isMark() -> isAfterForeignCharacter
                character.isLatin() -> false
                else -> character.isLetterOrDigit()
            }
            when {
                isForeignCharacter -> folded.append(character)
                character.isCombiningMark() -> Unit
                character in AND_SIGNS -> folded.append(NAME_SEPARATOR).append("and").append(NAME_SEPARATOR)
                else -> when (val plain = character.withoutAccent()) {
                    'ß' -> folded.append("ss")
                    'æ', 'ǣ', 'ǽ' -> folded.append("ae")
                    'œ' -> folded.append("oe")
                    'þ' -> folded.append("th")
                    'ĳ' -> folded.append("ij")
                    'ǆ', 'ǳ' -> folded.append("dz")
                    'ǉ' -> folded.append("lj")
                    'ǌ' -> folded.append("nj")
                    // Letters of their own rather than letters with marks, so withoutAccent does not know them, spelled
                    // the way a keyboard without them spells them: Azerbaijani ə, the open ɛ and ɔ of Twi, Ewe and
                    // Lingala, and the ŋ of those and of Sámi. Left out, each would become a hole in the name.
                    'ə', 'ɛ' -> folded.append('e')
                    'ɔ' -> folded.append('o')
                    'ŋ' -> folded.append('n')
                    else -> folded.append(if (plain in 'a'..'z' || plain in '0'..'9') plain else NAME_SEPARATOR)
                }
            }
            isAfterForeignCharacter = isForeignCharacter
        }
        val words = folded.split(NAME_SEPARATOR).filter { it.isNotEmpty() }.map { word -> ABBREVIATIONS[word] ?: word }
        // Capped by whole words rather than by characters: a word cut short can become a different word on the next
        // pass ("feather" cut to "feat" is filed as "ft"), and the name would then not survive being normalized again.
        // Only a first word that is longer than the cap on its own is cut, and no abbreviation is anywhere near that long.
        val name = StringBuilder()
        var nameBytes = 0
        for (word in words) {
            val addedBytes = (if (name.isEmpty()) 0 else NAME_SEPARATOR.length) + word.encodeToByteArray().size
            if (nameBytes + addedBytes > MAX_NAME_BYTES) break
            if (name.isNotEmpty()) name.append(NAME_SEPARATOR)
            name.append(word)
            nameBytes += addedBytes
        }
        if (name.isEmpty() && words.isNotEmpty()) name.append(words.first().takeBytes(MAX_NAME_BYTES))
        // Composed again, since a dropped apostrophe can leave a letter and a mark of another script side by side, which
        // the next pass would compose into a different name.
        return name.toString().normalizedToNfc().ifEmpty { FALLBACK_NAME }
    }

    /**
     * The name a song's own header gives it, without an extension: [artist] and [title] normalized one at a time
     * ([normalizedName]) and joined by [NORMALIZED_ARTIST_TITLE_SEPARATOR], so that the dash survives as structure
     * (`tukorfurogep-arviz`); a song with a blank artist is named after its title alone. The library stores a song under
     * it, every export hands it out under it, and the PDF of a song is named after it.
     */
    fun songBaseName(title: String, artist: String): String {
        val name = normalizedName(title)
        return if (artist.isBlank()) name else normalizedName(artist) + NORMALIZED_ARTIST_TITLE_SEPARATOR + name
    }

    /** What a [normalizedName] is made of, and what a collision suffix is joined to it with. */
    const val NAME_SEPARATOR = "_"

    /**
     * [name] — a file name without its extension — without the number a collision added to it, or null where it
     * carries none. Both shapes are recognised: the `_2` of a name the app derived itself, and the ` (2)` sync gives
     * the copy of a file that changed on both sides. `route_66` reads as a numbered `route`, which is harmless to
     * everyone who asks: a family is only ever where to look for a file, never proof that one belongs to it.
     */
    fun withoutCollisionSuffix(name: String): String? = COLLISION_SUFFIX.find(name)
        ?.let { name.substring(startIndex = 0, endIndex = it.range.first) }
        ?.takeIf { it.isNotEmpty() }

    /**
     * The one key under which two spellings of a library name are the same file: composed to NFC, then every character
     * mapped through `uppercaseChar().lowercaseChar()` - exactly what `String.equals(ignoreCase = true)` compares - so
     * the key and [isSameLibraryName] always agree. The simple case mappings come from Kotlin's own tables, so the key is
     * the same on every platform, unlike a full `lowercase()`, which changes the length of `İ` and applies the Greek
     * final sigma rule wherever the runtime does.
     *
     * A cased letter above U+FFFF (Deseret, Osage, Vithkuqi, Old Hungarian, Warang Citi, Medefaidrin, Adlam) is folded
     * as one code point rather than as two surrogates, which Kotlin cannot case: the JVM's `equalsIgnoreCase` folds
     * them, and the key has to be the same on Kotlin/Native and Kotlin/Wasm, which compare `Char` by `Char`.
     */
    fun identityKey(name: String): String {
        val composed = name.normalizedToNfc()
        return buildString(composed.length) {
            var index = 0
            while (index < composed.length) {
                val high = composed[index]
                val low = composed.getOrNull(index + 1)
                if (high.isHighSurrogate() && low != null && low.isLowSurrogate()) {
                    val codePoint = (((high.code - 0xD800) shl 10) or (low.code - 0xDC00)) + 0x10000
                    val folded = lowercaseSupplementary(codePoint) - 0x10000
                    append(Char(0xD800 + (folded shr 10)))
                    append(Char(0xDC00 + (folded and 0x3FF)))
                    index += 2
                } else {
                    append(high.uppercaseChar().lowercaseChar())
                    index++
                }
            }
        }
    }

    /** Whether [first] and [second] name one library file, see [identityKey]. */
    fun isSameLibraryName(first: String, second: String) = identityKey(first) == identityKey(second)

    private const val FALLBACK_NAME = "untitled"

    private const val HIDDEN_NAME_PREFIX = "."

    /** Both shapes a colliding name is numbered in, anchored to the end of the name. */
    private val COLLISION_SUFFIX = Regex("""(_\d+| \(\d+\))$""")

    /** Straight, curly and the modifier letter, since all three reach a title as the same key on somebody's keyboard. */
    private const val APOSTROPHES = "'’ʼ"

    /** Both signs a title writes "and" with. */
    private const val AND_SIGNS = "&+"

    private fun Char.isLatin() = this < '\u0370' || this in '\u1E00'..'\u1EFF' || this in '\u2C60'..'\u2C7F' ||
        this in '\uA720'..'\uA7FF' || this in '\uAB30'..'\uAB6F'

    private fun Char.isMark() = category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK

    private const val SUPPLEMENTARY_START = 0x10000
    private const val HIGH_SURROGATE_START = 0xD800
    private const val LOW_SURROGATE_START = 0xDC00

    /**
     * Spellings that are one word once the name is filed. Applied per word and after the folding, so what is matched
     * is the bare `feat` a "feat." has already become, and a name that has been through here once is left alone by a
     * second pass — which it has to be, since an exported name is normalized again on its way back in.
     */
    private val ABBREVIATIONS = mapOf(
        "feat" to "ft",
        "featuring" to "ft",
    )
}
