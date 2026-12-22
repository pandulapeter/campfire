/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * What an import would do to the library, worked out before a single file is written.
 *
 * The file name is a song's identity, so a file whose name the library already has is the one thing an import
 * cannot decide on its own: it is either the same song arriving a second time, which nobody needs two copies of, or
 * a different song under a name that is taken, which is a question for whoever started the import. Working that out
 * up front is what lets the whole import be reviewed, entry by entry, before anything is written (see [ImportChoices]).
 */
data class ImportPlan(
    val songs: List<SongEntry> = emptyList(),
    val setlists: List<SetlistEntry> = emptyList(),
    val styles: List<StyleEntry> = emptyList(),
    /** The files that bring nothing in, each with why. */
    val skippedFiles: List<SkippedFile> = emptyList(),
    /** The names of the picked files, in the order [SongEntry.origin] and [SetlistEntry.origin] count them. */
    val sourceNames: List<String> = emptyList(),
    /**
     * Files that arrived on their own and are pictures by their bytes, the formats the library refuses included: no
     * song, but what the editor opens a new song on (one showing the picture), with its bytes. Never a picture out of an
     * archive or a folder, which comes only with a song naming it ([SongEntry.images]).
     */
    val imageFiles: List<ImportedFile> = emptyList(),
) {

    /** True while nothing about this import needs answering, which is every import into an untouched name. */
    val hasConflicts
        get() = songs.any { it.status == Status.CONFLICTING } || setlists.any { it.status == Status.CONFLICTING } ||
            styles.any { it.status == Status.CONFLICTING }

    val isEmpty get() = songs.isEmpty() && setlists.isEmpty() && styles.isEmpty()

    data class SongEntry(
        /**
         * The name it wants in the library, already derived the way the storage layer derives one — or, for an
         * [Status.IDENTICAL] entry, the name of the library file that already is this song, which may be a numbered
         * sibling of the name it would have wanted.
         */
        val fileName: String,
        val text: String,
        val status: Status,
        /**
         * The name of the file it arrived in, which is what a setlist travelling with it points at. Null for one
         * song of a collection, since the file it came from named none of them.
         */
        val sourceFileName: String?,
        /**
         * For an [Status.IDENTICAL] entry that repeats an earlier song of the same import rather than a library file:
         * the place of that song in [ImportPlan.songs]. Where it ends up is only known once it has been written, so
         * the plan can name the entry but not the file.
         */
        val repeatedEntryIndex: Int? = null,
        /**
         * For a [Status.CONFLICTING] entry whose name the library lists under another spelling of it -
         * `Wonderwall.cho` for `wonderwall.cho`, on a file system that does not tell the two apart: the file a
         * replacement writes over, so that the song keeps the name the library and its setlists know it by. Keeping
         * both still writes under [fileName], the name the app gives the song, which the storage layer numbers.
         */
        val replacesFileName: String? = null,
        val isConverted: Boolean = false,
        /**
         * Which picked file it came out of - the place of the archive it was unpacked from among the files picked, or
         * null for a file picked loose. File names are only unique within one archive, so a setlist's entries are
         * resolved among the songs of its own [SetlistEntry.origin] before the rest of the batch.
         */
        val origin: Int? = null,
        /** What the header says, or the name of the file it arrived in where the header names no title; what names [fileName]. */
        val title: String = "",
        val artist: String = "",
        /**
         * Every picture [text]'s image directives name, and every file its attachment lines name, as the import found
         * it. [text] already names each one it brings by the name the library keeps it under, which is the one change an
         * import makes to a song's text, and what it is compared by; a directive naming one it does not bring is left as
         * it arrived.
         */
        val images: List<SongImage> = emptyList(),
        /**
         * What the whole text converts to, for a text of [ImportedFile.isPageText] whose page clutter the import left
         * out of [text]: what the editor's Use the whole page puts back. Null where nothing was left out.
         */
        val wholePageText: String? = null,
        /**
         * For a page's text whose crop found the lines heading the song (a title line, an artist line) and left them out
         * of [text], which declares no title: the title and artist they name, which the editor opened on it suggests ahead
         * of the share's subject for what [text] does not declare.
         */
        val pageTitle: String? = null,
        val pageArtist: String? = null,
        /**
         * For every song of a page's text ([ImportedFile.isPageText]) the page model read only to its cap: the lines it
         * read, past which the rest of the text was left out unread. What the review and the new song's editor say; null
         * where nothing was cut.
         */
        val cutAfterLines: Int? = null,
        /** For a song written from a score, how many of its parts were left out ([ImportedFile.leftOutPartCount]), which only the review says. */
        val leftOutPartCount: Int = 0,
        /**
         * A song of the library's own, [Status.IDENTICAL], listed only because the batch brought files it names and the
         * library lacks ([images]), which the import puts back; nothing of the song itself arrived.
         */
        val isRestoringFiles: Boolean = false,
    )

    /**
     * A picture an incoming song names, or with [isAttachment] a file attached to it: brought under [name], the library's
     * name for [content], which the song's directive now names; or not brought, for [problem], its directive left naming
     * [source], so the song shows it as missing. [content] is in memory or a file of the staging folder, which Import
     * moves into the library.
     */
    class SongImage(
        /** The file the directive named as it arrived. */
        val source: String,
        val name: String?,
        val content: IncomingContent?,
        val problem: ImportedImage.Problem?,
        val isAttachment: Boolean = false,
    ) {

        /** A name is the file's content, so the content needs no comparing. */
        override fun equals(other: Any?) = this === other || (
            other is SongImage && source == other.source && name == other.name && problem == other.problem && isAttachment == other.isAttachment
            )

        override fun hashCode() = 31 * (31 * (31 * source.hashCode() + name.hashCode()) + problem.hashCode()) + isAttachment.hashCode()

        override fun toString() = "SongImage(source=$source, name=$name, problem=$problem, isAttachment=$isAttachment)"
    }

    data class SetlistEntry(
        val fileName: String,
        /**
         * The setlist as it arrived, its entries naming the song files of the import. Where those songs end up is
         * only known once they have been written, and the status is decided on the setlist pointing there.
         */
        val setlist: Setlist,
        val status: Status,
        /** The name of the file it arrived in, which the setlist is planned again under once the songs are written. */
        val sourceFileName: String,
        /** Which picked file it came out of, as [SongEntry.origin] says: the songs its entries look for first. */
        val origin: Int? = null,
        /** See [ParsedSetlist.isDated]: false where the date [setlist] carries is only the day it is imported on. */
        val isDated: Boolean = true,
        /**
         * For a [Status.CONFLICTING] entry that arrived as a numbered sibling of its title's name (`gig_2`) the library
         * lists: that file, which a replacement writes over. Keeping both still writes under [fileName], numbered.
         */
        val replacesFileName: String? = null,
    )

    /**
     * A backing style saved in the library. Nothing points at a style by its name (a song holds a copy of the
     * style), so unlike a setlist it is planned once, before anything is written, and compared by the style it holds.
     */
    data class StyleEntry(
        /** The name it wants in the library or, for an [Status.IDENTICAL] entry, the library file that already holds it. */
        val fileName: String,
        /** The style as it arrived, under the name it wants. */
        val style: LibraryStyle,
        val status: Status,
        /** The name of the file it arrived in. */
        val sourceFileName: String,
    )

    /** What the library already has under the name the entry wants. */
    enum class Status {
        /**
         * The name is free, taken only by an earlier file of the same import, or taken by a library file that the same
         * import brings back unchanged — which it is not the library's to give up — so the storage layer numbers it if needed.
         */
        NEW,

        /**
         * The library — under this name or a numbered sibling of it — or an earlier file of the same import already
         * is exactly this, so the import has nothing to do. Songs are compared by their text and setlists by their
         * fields, the entries pointing at the songs where the import puts them - never by the stored document, and
         * never by the date of a setlist that arrived with none, since the import dates such a setlist itself.
         */
        IDENTICAL,

        /**
         * The name is taken in the library by something else that the import does not bring back itself, which only the
         * user can decide about.
         */
        CONFLICTING,
    }
}

/**
 * What an import does with an entry whose name the library has given to something else. Leaving it out of the import
 * is not one of the answers: that is the entry left unticked, see [ImportChoices].
 */
enum class ImportConflictResolution {

    /**
     * The incoming file lands next to the one it collides with, numbered the way every name the app writes itself is:
     * `tukorfurogep-arviz_2`, rather than the " (2)" a file arriving under a name of someone else's making gets.
     */
    KEEP_BOTH,

    /** The incoming file is written over the one the library has. The only way anything is ever overwritten. */
    REPLACE,
}
