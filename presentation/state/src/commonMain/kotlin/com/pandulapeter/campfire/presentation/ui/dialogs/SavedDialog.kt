/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import kotlinx.serialization.Serializable

/**
 * The form sheet that was up as Android saved the process's state, by kind and file names only: [DialogType] carries
 * domain models and snapshots taken as the sheet opened, which are neither serializable nor worth saving, since the
 * sheet is reopened through its ordinary opener and its own saved fields find it again.
 *
 * Only the sheets something is typed or picked into have one. Every confirmation is left out, since putting back a
 * question nobody answered is worse than losing it, and `DeleteLibrary` above all, whose typed answer must never outlive
 * the moment; so are the export screen, which has a pipeline of its own, the tuner, which only ever listens from a tap,
 * what's new, which the start decides on by itself, and the sheets that hold nothing typed (Song info, a chord's shapes,
 * the song filters). The onboarding is a screen rather than a dialog, saved with the back stack.
 */
@Serializable
sealed interface SavedDialog {

    @Serializable
    data object NewSong : SavedDialog

    @Serializable
    data class DuplicateSong(val songFileName: String) : SavedDialog

    @Serializable
    data object NewSetlist : SavedDialog

    @Serializable
    data class EditSetlist(val setlistFileName: String) : SavedDialog

    /** [DialogType.SetlistBreak], whose break is [title] and [lengthSeconds] long. */
    @Serializable
    data class SetlistBreak(val setlistFileName: String, val itemId: String?, val afterItemId: String?, val title: String, val lengthSeconds: Long?) : SavedDialog

    @Serializable
    data class SetlistNote(val setlistFileName: String, val songFileName: String, val songTitle: String, val note: String) : SavedDialog

    @Serializable
    data class DuplicateSetlist(val setlistFileName: String) : SavedDialog

    @Serializable
    data class SongPicker(val setlistFileName: String) : SavedDialog

    @Serializable
    data class SetlistPicker(val songFileName: String, val setlistFileName: String?) : SavedDialog

    /** A link's [place] defaults to the caret, as one saved before pictures were added after a line names none. */
    @Serializable
    data class PictureLink(val editorKey: String, val place: EditorImagePlace = EditorImagePlace.Caret) : SavedDialog

    /**
     * One of the [DialogType.SongEdit] sheets.
     *
     * @param editorKey The editor whose text it edits ([SongEditTarget.EditorDraft]), null where it edits the file.
     * @param setlistFileName The setlist a Song defaults sheet names the overrides of, see [DialogType.SongPlaying].
     */
    @Serializable
    data class SongEdit(
        val kind: Kind,
        val songFileName: String,
        val editorKey: String?,
        val setlistFileName: String?,
    ) : SavedDialog {

        enum class Kind { TAGS, LANGUAGES, METADATA, LINKS, ATTACHMENTS, PLAYING, COVER_ART }

        val target: SongEditTarget
            get() = if (editorKey == null) SongEditTarget.File(songFileName) else SongEditTarget.EditorDraft(songFileName, editorKey)
    }
}

/**
 * The sheet of [openDialogs] (bottom first) a restored process should reopen: the topmost one worth reopening rather
 * than the one on top, so that a sheet with a question over it is what comes back.
 */
internal fun savedDialogOf(openDialogs: List<DialogType>): SavedDialog? = openDialogs.asReversed().firstNotNullOfOrNull { it.toSavedDialog() }

/** What of this dialog is worth reopening in a restored process, see [SavedDialog]; null for everything else. */
internal fun DialogType.toSavedDialog(): SavedDialog? = when (this) {
    DialogType.NewSong -> SavedDialog.NewSong
    is DialogType.DuplicateSong -> SavedDialog.DuplicateSong(song.fileName)
    DialogType.NewSetlist -> SavedDialog.NewSetlist
    is DialogType.EditSetlist -> SavedDialog.EditSetlist(setlist.fileName)
    is DialogType.SetlistBreak -> SavedDialog.SetlistBreak(setlistFileName, itemId, afterItemId, setlistBreak.title, setlistBreak.length?.inWholeSeconds)
    is DialogType.SetlistNote -> SavedDialog.SetlistNote(setlistFileName, songFileName, songTitle, note)
    is DialogType.DuplicateSetlist -> SavedDialog.DuplicateSetlist(setlist.fileName)
    is DialogType.SongPicker -> SavedDialog.SongPicker(setlist.fileName)
    is DialogType.SetlistPicker -> SavedDialog.SetlistPicker(songFileName = song.fileName, setlistFileName = setlistFileName)
    is DialogType.PictureLink -> SavedDialog.PictureLink(editorKey, place)
    is DialogType.SongTags -> savedSongEdit(SavedDialog.SongEdit.Kind.TAGS)
    is DialogType.SongLanguages -> savedSongEdit(SavedDialog.SongEdit.Kind.LANGUAGES)
    is DialogType.SongMetadata -> savedSongEdit(SavedDialog.SongEdit.Kind.METADATA)
    is DialogType.SongLinks -> savedSongEdit(SavedDialog.SongEdit.Kind.LINKS)
    is DialogType.SongAttachments -> savedSongEdit(SavedDialog.SongEdit.Kind.ATTACHMENTS)
    is DialogType.SongPlaying -> savedSongEdit(SavedDialog.SongEdit.Kind.PLAYING, setlistFileName)
    is DialogType.CoverArtSearch -> savedSongEdit(SavedDialog.SongEdit.Kind.COVER_ART)
    else -> null
}

private fun DialogType.SongEdit.savedSongEdit(kind: SavedDialog.SongEdit.Kind, setlistFileName: String? = null) = SavedDialog.SongEdit(
    kind = kind,
    songFileName = target.fileName,
    editorKey = (target as? SongEditTarget.EditorDraft)?.editorKey,
    setlistFileName = setlistFileName,
)
