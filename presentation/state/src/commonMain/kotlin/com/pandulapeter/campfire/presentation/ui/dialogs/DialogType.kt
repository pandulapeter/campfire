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

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.chordpro.model.ChordProLink
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import com.pandulapeter.campfire.presentation.ui.state.online.CoverArtSearchController
import com.pandulapeter.campfire.presentation.ui.state.online.SongDetailsLookupController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
sealed interface DialogType {
    /**
     * The export screen over one [song], a [setlist], or [songs] ticked in the selection mode, which are several songs in
     * no running order of anyone's making. [format] is the format it opens on for this opening only, the user's own kept
     * for the next one; null for that one.
     */
    data class Export(
        val song: Song? = null,
        val setlist: Setlist? = null,
        val songSetlistFileName: String? = null,
        val songs: List<Song> = emptyList(),
        val format: PrintSettings.Format? = null,
    ) : DialogType, OfSetlist {
        // Of [song] alone: the screen starts over for another dialog, so a whole setlist's PDF would be dropped half made and
        // what its reader left out would be back in what is shared.
        override val setlistFileName get() = songSetlistFileName
        override fun followingTo(fileName: String) = copy(songSetlistFileName = fileName)
    }
    /** What the whole library's zip is saved with, asked where its songs hold any of [extras], which is what it can go without. */
    data class ExportLibrary(val extras: Set<ChordProExtra>) : DialogType
    data object NewSetlist : DialogType
    data object NewSong : DialogType

    /**
     * The New song form filled in with what [song] says about itself ([values], a snapshot of its details,
     * blank for nothing, those the form does not ask for included), which makes a copy of the song with whatever the user
     * changed there written over it, see [SongFilesController.duplicateSong].
     */
    data class DuplicateSong(val song: Song, val values: Map<ChordProMetadataFields.Field, String>) : DialogType

    data object SongFilters : DialogType
    /**
     * Every setlist with a box each, which is how a song is both put into one and taken out of another.
     * [setlistFileName] is the setlist the song is being read through, if any, whose box is shown but cannot be
     * changed: the song is taken out of a setlist from the setlist's own row, not from the screen reading it there.
     */
    data class SetlistPicker(val song: Song, override val setlistFileName: String? = null) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }
    /**
     * Every song of the library with a box each, which is how a setlist is filled from its own side rather than
     * one song at a time from the menu of each. [setlist] is the setlist the sheet was opened on, and only stands
     * in for the one in [LibraryState.setlists] until the library has caught up with it, which a setlist created a
     * moment ago may not have.
     */
    data class SongPicker(val setlist: Setlist) : DialogType, OfSetlist {
        override val setlistFileName get() = setlist.fileName
        override fun followingTo(fileName: String) = copy(setlist = setlist.copy(fileName = fileName))
    }
    /**
     * Every setlist with a three-state box for the songs ticked in the selection mode ([songFileNames], in the order the
     * songs screen sorts by), which only ever adds them and takes back only what it added.
     */
    data class SelectionSetlists(val songFileNames: List<String>) : DialogType

    /** The tags of the songs ticked in the selection mode, a row half ticked where only some of them carry it. */
    data class SelectionTags(val songFileNames: List<String>) : DialogType

    /** The languages of the songs ticked in the selection mode, the way [SelectionTags] asks about their tags. */
    data class SelectionLanguages(val songFileNames: List<String>) : DialogType
    data class DeleteSetlist(val setlist: Setlist) : DialogType, OfSetlist {
        override val setlistFileName get() = setlist.fileName
        override fun followingTo(fileName: String) = copy(setlist = setlist.copy(fileName = fileName))
    }

    /** What is asked about following a shared link. */
    sealed interface FollowedLinkQuestion : DialogType

    /** Whether to stop following the link [key], whose song or setlist ([isSetlist]) is called [title]. */
    data class Unfollow(val key: String, val title: String, val isSetlist: Boolean) : FollowedLinkQuestion

    /** Whether to follow [link] as well, opened while the library holds everything it brings. */
    data class FollowHeldLink(val link: SharedLink.CloudCopy) : FollowedLinkQuestion
    data class RemoveSongFromSetlist(val songFileName: String, val songTitle: String, override val setlistFileName: String) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }
    data class EditSetlist(val setlist: Setlist) : DialogType, OfSetlist {
        override val setlistFileName get() = setlist.fileName
        override fun followingTo(fileName: String) = copy(setlist = setlist.copy(fileName = fileName))
    }

    /** The calendar of [setlist]'s date alone, opened from its countdown, whose Save writes only the day. */
    data class SetlistDate(val setlist: Setlist) : DialogType, OfSetlist {
        override val setlistFileName get() = setlist.fileName
        override fun followingTo(fileName: String) = copy(setlist = setlist.copy(fileName = fileName))
    }

    /**
     * The form of a setlist's break: [setlistBreak] as it is, known by its [itemId] (`SetlistItem.id`), or a new one for null, which
     * goes after the row [afterItemId], the last one for null.
     */
    data class SetlistBreak(
        override val setlistFileName: String,
        val itemId: String? = null,
        val afterItemId: String? = null,
        val setlistBreak: Setlist.Break = Setlist.Break(),
    ) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    /** The form of the [note] on a song's place in a setlist. */
    data class SetlistNote(override val setlistFileName: String, val songFileName: String, val songTitle: String, val note: String) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    data class DuplicateSetlist(val setlist: Setlist) : DialogType, OfSetlist {
        override val setlistFileName get() = setlist.fileName
        override fun followingTo(fileName: String) = copy(setlist = setlist.copy(fileName = fileName))
    }
    data class DeleteSong(val song: Song) : DialogType
    /**
     * What a song says about itself beyond how it is played, and the one place it is edited: opened from the song
     * details app bar and its menu over the file, and from the editor's title and menu over the text being typed
     * ([target]). It reads that text as it is now rather than a snapshot, so that what its tiles edit is
     * there when it is opened again.
     */
    data class SongInfo(val song: Song, val target: SongEditTarget) : DialogType
    /**
     * One chord of a song and the other ways it can be played, opened by tapping its diagram in the Chords section,
     * which reads the song as the page plays it - in the setlist it was opened from, if any - and its text as it is
     * now, and finds the chord by the name the page shows it with ([chordName]).
     *
     * @param previewText The text of a song an import preview shows, which no library file holds, read in place of the
     *   library's.
     */
    data class ChordShape(val song: Song, override val setlistFileName: String?, val chordName: String, val previewText: String? = null) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    /**
     * One chord of the Chords tab and the other ways it can be played, the chord sheet without a song around it: the
     * shape it settles on is the player's for the chord, as the song's sheet writes it.
     *
     * @param showsScales Whether it ends in the scales to play over the chord: not where it was opened from a scale's
     *   sheet, which the player is already in, so that a chord and a scale are one hop apart and never a chain.
     */
    data class ChordReference(
        val chord: SongChord,
        val showsScales: Boolean = true,
    ) : DialogType

    /**
     * One scale in one key on the player's instrument, the one way a scale is shown: opened from the Scales tab's cells
     * and from both chord sheets' scales. It carries only what names the scale, [scaleId] (`Scale.id`) and [rootName] (a
     * note in the standard notation, spelled as whatever opened it spells it), and reads the instrument, the notation and
     * the labels as it is drawn, so that it depends on no screen and opens over any.
     *
     * @param showsChords Whether it lists the chords the scale stacks into: not where it was opened from a chord's sheet,
     *   for the reason [ChordReference.showsScales] gives.
     * @param capo The fret the song it was opened from is played above, whose frets below it the neck dims and whose
     *   chords are drawn as the shapes fingered above it, or the Scales tab's own capo (`scaleLibraryCapo`); 0 for none.
     *   Whatever the instrument: the sheet leaves it out for one without a capo (`shapeCapoOf`), as the instrument can be
     *   changed over it.
     * @param hasInstrumentPill Whether the instrument is changed in the sheet: only where nothing behind it does it, which
     *   what opens it knows (song details without an instrument card in its dock, `isDockInstrumentCardShown`).
     */
    data class Scale(
        val scaleId: String,
        val rootName: String,
        val showsChords: Boolean = true,
        val capo: Int = 0,
        val hasInstrumentPill: Boolean = false,
    ) : DialogType

    /**
     * The instrument in the player's hands and its tuning, opened from the instrument chip of every screen that depends on
     * it (song details' dock, or its tuner and scale sheets where the dock has no instrument card, the Tuner tab, the Chords tab, Settings, and the onboarding), so that
     * it is changed where its effect is seen.
     */
    data object Instrument : DialogType

    /** The tuning of the instrument in the player's hands, opened from the instrument pill's tuning half. */
    data object Tuning : DialogType

    /** The notation chords are written in, opened from its chip in Settings and in the [Preferences] sheet. */
    data object Notation : DialogType

    /**
     * The Preferences (`PreferencesContent`), opened from the screens they affect so that a reader changes them while
     * looking at what they change: the song details menu, the Chords and the Scales tabs, the song editor, the Backing
     * screen, and every read only mark ([forReadOnly]). The [context] decides which of the pages are there, and [page] is
     * the one it opens on: the one the screen is about, or General, where read only mode is, for a mark.
     */
    data class Preferences(
        val context: PreferencesContext,
        val page: PreferencesPage,
        val isReadOnlyHighlighted: Boolean = false,
    ) : DialogType {

        companion object {

            /** What every read only mark opens: General, its read only switch pointed out for a moment. */
            fun forReadOnly(context: PreferencesContext) = Preferences(context = context, page = PreferencesPage.GENERAL, isReadOnlyHighlighted = true)
        }
    }

    /**
     * Whether a capoed song's chords are named by the shapes or by what sounds, asked over the first song it matters on,
     * see `AskForChordNamesOnce`. The question's example: [capo] is that song's (the one it was stepped from, where it was
     * just stepped to none), and [shapesChords] and [soundingChords] its first chords both ways, empty where it has none
     * to show.
     */
    data class ChordNames(
        val capo: Int,
        val shapesChords: List<String> = emptyList(),
        val soundingChords: List<String> = emptyList(),
    ) : DialogType

    /**
     * How [song] is played where it is read, in the setlist [setlistFileName] or from the library for null: the instrument
     * and its tuning, the tuner, the transposition, and the capo, opened from the key chip of song details' dock.
     */
    data class Playing(val song: Song, override val setlistFileName: String?) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    /**
     * The tempo [song] is played at where it is read, as [Playing] is for the rest, and its own accents, opened from the
     * tempo chip of song details' dock.
     */
    data class Tempo(val song: Song, override val setlistFileName: String?) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    /** Which sound of each MIDI device goes with [song], opened from the song's menu. */
    data class Midi(val song: Song) : DialogType

    /** What the MIDI device [deviceId], now [name], is called. */
    data class MidiDeviceName(val deviceId: String, val name: String) : DialogType

    /** Asked before the MIDI device [deviceId] is removed, wherever the library is synced to. */
    data class RemoveMidiDevice(val deviceId: String, val name: String) : DialogType

    /** Asked before the MIDI device [deviceId] is set up as [changed], which has the [songCount] songs with a number for it pick other sounds. */
    data class ChangeMidiDevice(val deviceId: String, val changed: MidiDevice, val songCount: Int) : DialogType

    /** The songs of the setlist [setlistFileName] being read, opened from its place in song details' pager bar to go to another of them. */
    data class SetlistSongs(override val setlistFileName: String) : DialogType, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }

    /**
     * The tuner over the song being read, opened from the Playing sheet, the song's tuner button where the dock has no key
     * chip, or its overflow menu; it listens while it is up.
     */
    data object Tuner : DialogType

    /** Which screen to show the song on to an audience, opened from the song's menu; what is shown there is the app bar's to choose. */
    data object AudienceScreen : DialogType

    /**
     * Opened from the song details overflow menu, and offers the song's own tags and
     * the rest of the library's.
     */
    data class SongTags(override val song: Song, override val target: SongEditTarget) : SongEdit
    /**
     * A snapshot of what the song says for each field the metadata editor offers, blank for nothing, and the [draft] the
     * form opens with in its own spelling (see `toSongMetadataDraft`): null for [values] as they are, and otherwise
     * what the form held when the song details lookup was put up over it, with what the lookup filled in. [fillCount] is
     * how many times the song details lookup has filled this form in, so that a fill equal to the one before still puts
     * its draft back into the fields. [focusedField] is the field it opens on, where one was pressed; null for none.
     */
    data class SongMetadata(
        override val song: Song,
        val values: Map<ChordProMetadataFields.Field, String>,
        override val target: SongEditTarget,
        val draft: Map<ChordProMetadataFields.Field, String>? = null,
        val fillCount: Int = 0,
        val focusedField: ChordProMetadataFields.Field? = null,
    ) : SongEdit
    /** A snapshot of the links offered by the overflow menu's link editor. */
    data class SongLinks(override val song: Song, val links: List<ChordProLink>, override val target: SongEditTarget) : SongEdit
    /** A snapshot of the attachments the song carried as its Attachments sheet opened, see `SongAttachmentEditing.save`. */
    data class SongAttachments(override val song: Song, val attachments: List<ChordProAttachment>, override val target: SongEditTarget) : SongEdit
    /** Opened from the same menu, and asking about every language at once rather than one at a time. */
    data class SongLanguages(override val song: Song, override val target: SongEditTarget) : SongEdit

    /**
     * What the song's file declares for the four values it is played by, opened from the song details editing
     * menu or from the editor's: a snapshot of each as the sheet offers it, blank for nothing (see
     * `SongMetadataEditing.showSongPlayingDialog`). [setlistFileName] is the setlist the song is read through, whose overrides the
     * sheet names, or null for the library's on this device, and always null for the editor's draft.
     */
    data class SongPlaying(
        override val song: Song,
        override val setlistFileName: String?,
        override val target: SongEditTarget,
        val values: Map<ChordProMetadataFields.Field, String>,
    ) : SongEdit, OfSetlist {
        override fun followingTo(fileName: String) = copy(setlistFileName = fileName)
    }
    /**
     * The records the song may have come out on, whose front cover can be made the song's, see
     * [CoverArtSearchController.searchCoverArt].
     */
    data class CoverArtSearch(override val song: Song, override val target: SongEditTarget) : SongEdit
    /** Removing a cover rewrites the file, so the cover art sheet asks before doing it. */
    data class RemoveSongCoverArt(override val song: Song, override val target: SongEditTarget) : SongEdit

    /**
     * Asked before the song stops naming the file [source], which this device lacks: another device may still have it, and
     * lets go of it once no song names it. [name] is what the file is shown as, and [isPicture] tells a picture drawn in
     * the song from an attachment.
     */
    data class RemoveSongFile(
        override val song: Song,
        override val target: SongEditTarget,
        val source: String,
        val name: String,
        val isPicture: Boolean,
    ) : SongEdit
    /**
     * The recordings the song's title names in the music catalogues, put up over the metadata editor, whose [values]
     * and [draft] it carries so that it can put the form back as it was — or with what the user picked filled into the
     * draft, see [SongDetailsLookupController.searchSongDetails]. [formFillCount] is that form's [SongMetadata.fillCount].
     */
    data class SongDetailsLookup(
        override val song: Song,
        override val target: SongEditTarget,
        val values: Map<ChordProMetadataFields.Field, String>,
        val draft: Map<ChordProMetadataFields.Field, String>,
        val formFillCount: Int,
    ) : SongEdit

    /**
     * A dialog that edits the metadata of one song, opened from the song details overflow menu or from the editor's.
     * Opened from the editor, it changes the text being typed there rather than the file (see
     * `EditorSession.requests`), since nothing but Save writes the file the editor is open on.
     */
    sealed interface SongEdit : DialogType {
        val song: Song
        val target: SongEditTarget
    }
    /**
     * Asked before the connected account is forgotten. Nothing is deleted either way, but reconnecting means
     * going through the consent page again, which is not something to end up in by mistapping a list row. Asked of a failed
     * connection whose credentials are stored too, since its disconnect forgets the shared links' mirror and the stops
     * not yet told to the account as well; its [accountName] is null, a failed connection having never read it.
     */
    data class DisconnectSync(val accountName: String?, val providerId: SyncProviderId) : DialogType
    /** Which preferences the devices of the connected cloud folder share, opened from the Sync section and once an account is connected. */
    data object PreferenceSync : DialogType
    /** Asked before the copies of the covers are deleted, which costs a download of each one shown again. */
    data object ClearCoverArtCache : DialogType
    /** The songs and setlists deleted on this device that can still be restored, opened from the Library section. */
    data object RecentlyDeleted : DialogType
    /** Asked over [RecentlyDeleted] before one of its entries is deleted for good, or all of them where [id] is null. */
    data class ForgetDeleted(val id: String?, val title: String) : DialogType
    /**
     * Asked before every song and setlist is deleted, and answered by typing a word rather than by a tap, since it
     * is the one thing in the app that loses the user's own work wholesale.
     */
    data object DeleteLibrary : DialogType
    /**
     * Asked before the editor is left with something in it that has not been written yet, see
     * `Navigator.navigateBack`.
     */
    data object UnsavedChanges : DialogType

    /** What becomes of the unsaved text the editor failed on, which no start reopens by itself (`EditorReopening`). */
    data object SetAsideDraft : DialogType
    /** Asked before drawing on a song ends with strokes the reader has not saved; [onAnswered] is told whether to save them. */
    data class UnsavedDrawing(val onAnswered: (isSaved: Boolean) -> Unit) : DialogType
    /**
     * Asked before an app link takes the app elsewhere over an import not written yet ([isImport]), or else over a sheet
     * with something typed or picked that is not saved, see `LinkRefusal`.
     */
    data class LeaveForLink(val isImport: Boolean, val onConfirmed: () -> Unit) : DialogType
    /** Asked before a key that otherwise only goes back closes the application, see `AppExitController.confirmExit`. */
    data object ConfirmExit : DialogType
    /**
     * Asked before the application closes while an import is still being received, downloaded, or unpacked, which
     * closing would cancel, see `AppExitController.requestExit`.
     */
    data object StopImportBeforeExit : DialogType

    /**
     * Asked over the import screen before its answer overwrites [count] files of the library, which is the one
     * answer to its question that cannot be taken back.
     */
    data class ConfirmImportReplace(val count: Int) : DialogType

    /** The tags the import under review puts on every song it writes. */
    data object ImportTags : DialogType

    /** Asked before the editor throws away everything typed since the last save, see `EditorSession.revertEditorChanges`. */
    data object RevertChanges : DialogType

    /** Asked before the whole page takes the place of a cropped one edited since, see `WholePageOffer`. */
    data object UseWholePage : DialogType

    /**
     * The editor's Image menu's From a link: the address of a picture to download and write into the editor of
     * [editorKey] at [place], as a picked one is (`EditorImages.downloadImage`).
     */
    data class PictureLink(val editorKey: String, val place: EditorImagePlace) : DialogType

    /**
     * A web page's [address] that Campfire cannot read itself (no web view on the platform, or the page not read), with
     * the steps for bringing the song over from the browser by copy and paste, and on the web, the app offered.
     */
    data class PageLink(val address: String) : DialogType

    /** The current version's introduction, shown once after the first installed version. */
    data object WhatsNew : DialogType

    /** The developer's note asking a regular user to tell a friend about Campfire, shown once, see `SpreadTheWordController`. */
    data object SpreadTheWord : DialogType

    /**
     * The languages of the interface, opened from the onboarding's first page so that it can be read from the start, and from
     * the language chip of the Preferences' General page.
     */
    data object AppLanguage : DialogType

    /** Every keyboard shortcut that works here, opened with Ctrl / Cmd + slash or `?`, and from Settings → About. */
    data object KeyboardShortcuts : DialogType

    /** What Campfire is built with and under which licenses, opened from Settings → About. */
    data object OpenSourceLicenses : DialogType

    /**
     * One entry of [OpenSourceLicenses], put over it: the links, NOTICE, and license of the component named
     * [componentName] (`OpenSourceComponent.name`). [texts] are those texts
     * as the list had read them, in pieces (`licenseTextChunks`), so that the sheet opens whole on its first frame; null
     * when the entry was selected before the list had read them, and the sheet reads them itself.
     */
    data class OpenSourceLicense(
        val componentName: String,
        val texts: List<String>?,
    ) : DialogType

    /**
     * What the process log holds, asked before it goes anywhere: from Settings, or on the launch after a crash
     * ([isAfterCrash]), where the question is also whether to send it at all.
     */
    data class SendProcessLog(val isAfterCrash: Boolean) : DialogType
}
