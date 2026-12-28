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

import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException

/**
 * A file of an import batch that brings nothing into the library, by [name], and the [reason] the report gives for it.
 * A document read but for some of its pages is one too, named with those (`songbook.pdf#page=3-5`).
 * One list of these, rather than one list per reason, so that what asks whether anything was skipped asks once.
 */
data class SkippedFile(
    val name: String,
    val reason: Reason,
) {

    enum class Reason {
        /** Neither a song, a setlist, nor a style, or held nothing to import. */
        UNSUPPORTED,

        /** One the import would have looked inside but did not read, because it is larger than [ImportLimits] allows. */
        OVERSIZED,

        /** A document of a format the import reads in which no readable text was found. */
        UNREADABLE_DOCUMENT,

        /** A document its author has encrypted, see [ProtectedDocumentException]. */
        PROTECTED_DOCUMENT,

        /** A document of engraved notes, see [SheetMusicException]. */
        SHEET_MUSIC,

        /** One that is there but could not be read, see [ImportedFile.UnreadReason.COULD_NOT_READ], a [DamagedDocumentException] too. */
        UNREADABLE_FILE,

        /** An archive that could not be opened: damaged, cut off as a broken download leaves one, or protected by a password. */
        UNOPENED_ARCHIVE,

        /** A setlist a later version of the app wrote, in a format this one cannot read, see [NewerSetlistException]. */
        NEWER_VERSION,
    }

    companion object {

        /** Each of [names] skipped for [reason]. */
        fun all(names: List<String>, reason: Reason) = names.map { SkippedFile(it, reason) }
    }
}

/** The names of the files skipped for [reason], in the order they were come across. */
fun List<SkippedFile>.namesOf(reason: SkippedFile.Reason) = mapNotNull { file -> file.name.takeIf { file.reason == reason } }
