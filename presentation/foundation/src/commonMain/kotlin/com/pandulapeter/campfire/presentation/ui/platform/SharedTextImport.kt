/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * Text that was shared to Campfire rather than a file - a chord sheet selected on a web page, a note - which is
 * a song that has no file yet. It is given a name and sent down the same way a file is, so everything the import
 * does for a file it does for this: the song is named by its own header, a text the library already holds is
 * disregarded, and a name that is taken is asked about.
 *
 * @param subject What the sender called it, which stands in as the file name and so titles the song where the
 *   text declares no `{title}`.
 */
fun sharedTextsToImportedFiles(texts: List<String>, subject: String?): List<ImportedFile> =
    // The user picked Campfire in a share sheet, so a share with nothing in it is still answered: an empty
    // file is one the import reports as skipped.
    texts.ifEmpty { listOf("") }.mapIndexed { index, sharedText ->
        val text = withoutSourceLink(sharedText)
        val name = sharedTextName(subject)?.let { if (texts.size > 1) "${it}_${index + 1}" else it } ?: text.firstPlainLine()
        ImportedFile(
            name = (name ?: UNTITLED) + LibraryFiles.TEXT_EXTENSION,
            // A link by itself is not a song. Importing it as one would leave a file to find and delete, and
            // fetching what it points at is not something this app does. Nor is a page's title beside its address, which
            // is how many apps share a page, and which would be a song of one line.
            bytes = if (text.isOnlyLinks() || sharedText.isLinkWithTitle()) ByteArray(0) else text.encodeToByteArray(),
        )
    }

/**
 * The text without the address of the page it was selected on. A browser that shares a highlight (Chrome's Share of a
 * selection, a copy with its link) puts the page's address on a line of its own after it, and often wraps the selection
 * in quotation marks: where the last line that is not blank is only a link and the one before it is not, that line is
 * the source rather than part of the song, and goes, with the quotation marks around what is left. A text that is
 * nothing but links, or ends in several of them, is left as it is: there is no telling which of those is the page.
 */
internal fun withoutSourceLink(text: String): String {
    val lines = text.lines().dropLastWhile { it.isBlank() }
    val lastLine = lines.lastOrNull()?.trim() ?: return text
    val previousLine = lines.dropLast(1).lastOrNull { it.isNotBlank() }?.trim() ?: return text
    if (!LINK.matches(lastLine) || LINK.matches(previousLine)) return text
    val remaining = lines.dropLast(1).joinToString("\n").trim()
    val opening = remaining.first()
    val closing = remaining.last()
    return if (remaining.length >= 2 && QUOTATION_MARKS[opening]?.contains(closing) == true) remaining.substring(1, remaining.length - 1).trim() else remaining
}

/** The line is an address and nothing else, which is not part of a song. */
internal fun String.isLink() = LINK.matches(trim())

/** Every line that is not blank is an address, which is not a song and is never fetched. */
fun String.isOnlyLinks() = lineSequence().filter { it.isNotBlank() }.let { lines -> lines.any() && lines.all { LINK.matches(it.trim()) } }

/**
 * A page's address beside a one-line title, as many apps share a page: what is left once [withoutSourceLink] has taken
 * the address is a single line, which is the page's name rather than a song, and the page is never fetched.
 */
fun String.isLinkWithTitle() = withoutSourceLink(this).let { remaining ->
    remaining != this && remaining.lineSequence().count { it.isNotBlank() } == 1
}

/**
 * The web page a pasted, dropped, or shared text stands for, or null where it is anything else: one address, alone or
 * among a few short lines of a site's call to action or the page's title ("Check out this song on …: https://…"), the
 * punctuation closing a sentence after it left off. Two different addresses, or more words than a call to action has,
 * are a text of their own, as is anything on Campfire's own site: a Campfire link is its own import (`sharedLinkIn`),
 * never a page to read.
 */
fun pageAddressIn(text: String): String? {
    val address = PAGE_ADDRESS.findAllInOnePass(text).map { it.value.trimEnd(*TRAILING_PUNCTUATION) }.distinct().singleOrNull() ?: return null
    val words = PAGE_ADDRESS.replace(text, " ").lines().map { it.trim() }.filter { it.isNotEmpty() }
    return address.takeIf {
        words.size <= MAX_CALL_TO_ACTION_LINES && words.sumOf { it.length } <= MAX_CALL_TO_ACTION_LENGTH &&
            !CAMPFIRE_ADDRESS.containsMatchIn(it)
    }
}

/**
 * Whether the text is within what an import reads of one text file, counted in UTF-8 bytes as the file would be: a
 * text over it is refused before anything is prepared rather than reported as an oversized file.
 */
fun String.fitsImport() = encodeToByteArray().size <= ImportLimits.MAX_TEXT_FILE_SIZE

/** Each opening quotation mark with the closing ones that end it, in the conventions the app's languages use. */
private val QUOTATION_MARKS = mapOf(
    '"' to "\"",
    '\'' to "'",
    '“' to "”",
    '„' to "”“",
    '«' to "»",
    '»' to "«",
    '‘' to "’",
)
private val LINK = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private val PAGE_ADDRESS = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
private val CAMPFIRE_ADDRESS = Regex("""^https?://(?:www\.)?campfire-songbook\.com(?:[/?#:]|$)""", RegexOption.IGNORE_CASE)
private val TRAILING_PUNCTUATION = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"', '»', '”', '’')

/** A site's call to action and a page's title together take a few short lines; a chord sheet takes more. */
private const val MAX_CALL_TO_ACTION_LINES = 3
private const val MAX_CALL_TO_ACTION_LENGTH = 200
private const val UNTITLED = "untitled"
