/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One place of the screen tour: [stack] put on the back stack (the home screen under it), and [dialog] opened over it
 * where it is a dialog's place. A stack holding [CampfireDestination.ImportReport] needs an import under review first.
 */
internal data class ScreenTourStop(
    val stack: List<CampfireDestination>,
    val dialog: DialogType? = null,
) {
    val name get() = dialog?.let { it::class.simpleName } ?: stack.last()::class.simpleName
}

/**
 * Every destination and every dialog of the app, one of each kind, about [song] and [setlist] of the library: what the
 * screen tour opens. A kind left out here fails the tour itself where it is a destination ([untouredDestinations]), and
 * the UI test that runs the tour where it is a dialog, which reads [DialogType]'s subclasses by reflection.
 */
internal fun screenTourStops(song: Song, setlist: Setlist): List<ScreenTourStop> {
    val details = CampfireDestination.SongDetails(songFileNames = listOf(song.fileName), setlistFileName = null, initialIndex = 0)
    val editor = listOf(details, CampfireDestination.SongEditor(fileName = song.fileName))
    val destinations = CampfireDestination.TopLevel.entries.map { listOf(it) } + listOf(
        listOf(details),
        editor,
        listOf(CampfireDestination.Onboarding(isOpenedFromSettings = true)),
        listOf(CampfireDestination.ImportReport),
    )
    val target = SongEditTarget.File(song.fileName)
    val overSong = listOf(details)
    val dialogs = listOf(
        DialogType.Export(song = song) to emptyList(),
        DialogType.NewSetlist to emptyList(),
        DialogType.NewSong to emptyList(),
        DialogType.DuplicateSong(song = song, values = emptyMap()) to emptyList(),
        DialogType.SongFilters to emptyList(),
        DialogType.SetlistPicker(song = song) to emptyList(),
        DialogType.SongPicker(setlist = setlist) to emptyList(),
        DialogType.SelectionSetlists(songFileNames = listOf(song.fileName)) to emptyList(),
        DialogType.SelectionTags(songFileNames = listOf(song.fileName)) to emptyList(),
        DialogType.SelectionLanguages(songFileNames = listOf(song.fileName)) to emptyList(),
        DialogType.DeleteSetlist(setlist = setlist) to emptyList(),
        DialogType.Unfollow(key = "", title = setlist.title, isSetlist = true) to emptyList(),
        DialogType.FollowHeldLink(checkNotNull(ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SONG, "k3jq7abcdz2m5x6y", listOf("1a2B3c4D5e6F7g8H9i0J1k2L3m4N5o6P7"), song.title))) to emptyList(),
        DialogType.RemoveSongFromSetlist(songFileName = song.fileName, songTitle = song.title, setlistFileName = setlist.fileName) to emptyList(),
        DialogType.EditSetlist(setlist = setlist) to emptyList(),
        DialogType.SetlistDate(setlist = setlist) to emptyList(),
        DialogType.DuplicateSetlist(setlist = setlist) to emptyList(),
        DialogType.SetlistBreak(setlistFileName = setlist.fileName) to emptyList(),
        DialogType.SetlistNote(setlistFileName = setlist.fileName, songFileName = song.fileName, songTitle = song.title, note = "") to emptyList(),
        DialogType.DeleteSong(song = song) to emptyList(),
        DialogType.SongInfo(song = song, target = target) to overSong,
        // The sheet closes itself on a chord its song does not hold, so it is given a text that holds it.
        DialogType.ChordShape(song = song, setlistFileName = null, chordName = TOUR_CHORD, previewText = "[$TOUR_CHORD]") to overSong,
        DialogType.ChordReference(chord = SongChord(name = TOUR_CHORD, chord = checkNotNull(ChordProChords.parse(TOUR_CHORD)))) to emptyList(),
        DialogType.Scale(scaleId = TOUR_SCALE, rootName = TOUR_CHORD.take(1)) to overSong,
        DialogType.Instrument to emptyList(),
        DialogType.Tuning to emptyList(),
        DialogType.Notation to emptyList(),
        DialogType.Preferences(context = PreferencesContext.SONG_DETAILS, page = PreferencesPage.GENERAL) to overSong,
        DialogType.ChordNames(capo = 0) to overSong,
        DialogType.Playing(song = song, setlistFileName = null) to overSong,
        DialogType.Tempo(song = song, setlistFileName = null) to overSong,
        DialogType.Midi(song = song) to overSong,
        DialogType.MidiDeviceName(deviceId = "", name = TOUR_DEVICE) to listOf(CampfireDestination.Settings),
        DialogType.RemoveMidiDevice(deviceId = "", name = TOUR_DEVICE) to listOf(CampfireDestination.Settings),
        DialogType.ChangeMidiDevice(deviceId = "", changed = MidiDevice(name = TOUR_DEVICE), songCount = 2) to listOf(CampfireDestination.Settings),
        DialogType.SetlistSongs(setlistFileName = setlist.fileName) to listOf(CampfireDestination.SongDetails(songFileNames = setlist.entries.map { it.songFileName }, setlistFileName = setlist.fileName, initialIndex = 0)),
        DialogType.Tuner to overSong,
        DialogType.AudienceScreen to overSong,
        DialogType.SongTags(song = song, target = target) to overSong,
        DialogType.SongMetadata(song = song, values = emptyMap(), target = target) to overSong,
        DialogType.SongLinks(song = song, links = emptyList(), target = target) to overSong,
        DialogType.SongAttachments(song = song, attachments = emptyList(), target = target) to overSong,
        DialogType.SongLanguages(song = song, target = target) to overSong,
        DialogType.SongPlaying(song = song, setlistFileName = null, target = target, values = emptyMap()) to overSong,
        DialogType.CoverArtSearch(song = song, target = target) to overSong,
        DialogType.RemoveSongCoverArt(song = song, target = target) to overSong,
        DialogType.RemoveSongFile(song = song, target = target, source = TOUR_PICTURE, name = TOUR_PICTURE, isPicture = true) to overSong,
        DialogType.SongDetailsLookup(song = song, target = target, values = emptyMap(), draft = emptyMap(), formFillCount = 0) to overSong,
        DialogType.DisconnectSync(accountName = TOUR_ACCOUNT, providerId = SyncProviderId.DROPBOX) to emptyList(),
        DialogType.PreferenceSync to emptyList(),
        DialogType.ExportLibrary(extras = ChordProExtra.entries.toSet()) to emptyList(),
        DialogType.ClearCoverArtCache to emptyList(),
        DialogType.RecentlyDeleted to emptyList(),
        DialogType.ForgetDeleted(id = null, title = "") to emptyList(),
        DialogType.DeleteLibrary to emptyList(),
        DialogType.UnsavedChanges to editor,
        DialogType.SetAsideDraft to emptyList(),
        DialogType.UnsavedDrawing(onAnswered = {}) to overSong,
        DialogType.LeaveForLink(isImport = true, onConfirmed = {}) to listOf(CampfireDestination.ImportReport),
        DialogType.LeaveForLink(isImport = false, onConfirmed = {}) to emptyList(),
        DialogType.ConfirmExit to emptyList(),
        DialogType.StopImportBeforeExit to emptyList(),
        DialogType.ConfirmImportReplace(count = 2) to listOf(CampfireDestination.ImportReport),
        DialogType.ImportTags to listOf(CampfireDestination.ImportReport),
        DialogType.RevertChanges to editor,
        DialogType.UseWholePage to editor,
        DialogType.PictureLink(editorKey = CampfireDestination.SongEditor(song.fileName).contentKey, place = EditorImagePlace.Caret) to editor,
        DialogType.PageLink(address = TOUR_PAGE_ADDRESS) to emptyList(),
        DialogType.WhatsNew to emptyList(),
        DialogType.SpreadTheWord to emptyList(),
        DialogType.AppLanguage to emptyList(),
        DialogType.KeyboardShortcuts to emptyList(),
        DialogType.OpenSourceLicenses to emptyList(),
        DialogType.OpenSourceLicense(componentName = TOUR_COMPONENT, texts = null) to emptyList(),
        DialogType.SendProcessLog(isAfterCrash = false) to emptyList(),
    )
    return destinations.map { ScreenTourStop(stack = it) } + dialogs.map { (dialog, stack) -> ScreenTourStop(stack = stack, dialog = dialog) }
}

/**
 * The kinds of [CampfireDestination] none of [toured] is, by their serial names, which the serializer of the back stack
 * lists from the code: a new destination is in it without anybody naming it.
 */
internal fun untouredDestinations(toured: List<CampfireDestination>): Set<String> {
    val all = CampfireDestination.serializer().descriptor.getElementDescriptor(1).elementNames.toSet()
    val json = Json { encodeDefaults = true }
    return all - toured.mapTo(mutableSetOf()) { json.encodeToJsonElement(CampfireDestination.serializer(), it).jsonObject.getValue("type").jsonPrimitive.content }
}

/** Two songs, so that importing them is reviewed on the import screen rather than previewed or written. */
internal val screenTourImport = listOf("one", "two").map { name ->
    "screen_tour-$name.cho" to "{title: Screen tour $name}\n\n[$TOUR_CHORD]La la la\n"
}

private const val TOUR_DEVICE = "Korg Pa1000"
private const val TOUR_CHORD = "Am"
private const val TOUR_SCALE = "natural_minor"
private const val TOUR_PICTURE = "screen_tour.png"
private const val TOUR_ACCOUNT = "Screen tour"
private const val TOUR_COMPONENT = "Campfire"
private const val TOUR_PAGE_ADDRESS = "https://example.com/screen-tour"
