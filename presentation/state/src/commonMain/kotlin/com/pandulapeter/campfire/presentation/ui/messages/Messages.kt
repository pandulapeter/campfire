/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import com.pandulapeter.campfire.presentation.resources.midi_allow
import com.pandulapeter.campfire.presentation.ui.midi.midiNotReachedText
import com.pandulapeter.campfire.presentation.resources.midi_send_again
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cut
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cropped
import com.pandulapeter.campfire.presentation.resources.audience_screen_gone
import com.pandulapeter.campfire.presentation.resources.audience_window_blocked
import com.pandulapeter.campfire.presentation.resources.both_versions_kept
import com.pandulapeter.campfire.presentation.resources.error_link_not_opened
import com.pandulapeter.campfire.presentation.resources.error_operation_failed
import com.pandulapeter.campfire.presentation.resources.error_storage_full
import com.pandulapeter.campfire.presentation.resources.drawing_nothing_here
import com.pandulapeter.campfire.presentation.resources.drawing_not_kept
import com.pandulapeter.campfire.presentation.resources.export_failed
import com.pandulapeter.campfire.presentation.resources.export_library_saved
import com.pandulapeter.campfire.presentation.resources.export_library_too_large
import com.pandulapeter.campfire.presentation.resources.export_log_saved
import com.pandulapeter.campfire.presentation.resources.backing_style_saved
import com.pandulapeter.campfire.presentation.resources.backing_nothing_to_play
import com.pandulapeter.campfire.presentation.resources.export_pdf_saved
import com.pandulapeter.campfire.presentation.resources.export_setlist_saved
import com.pandulapeter.campfire.presentation.resources.export_skipped_files
import com.pandulapeter.campfire.presentation.resources.export_song_saved
import com.pandulapeter.campfire.presentation.resources.export_songs_saved
import com.pandulapeter.campfire.presentation.resources.export_too_large_to_import
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.resources.followed_already
import com.pandulapeter.campfire.presentation.resources.followed_follow_failed
import com.pandulapeter.campfire.presentation.resources.followed_save_copy
import com.pandulapeter.campfire.presentation.resources.recently_deleted_not_kept
import com.pandulapeter.campfire.presentation.resources.setlists_setlist_deleted
import com.pandulapeter.campfire.presentation.resources.songs_restore_song_partly
import com.pandulapeter.campfire.presentation.resources.songs_song_deleted
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import com.pandulapeter.campfire.presentation.ui.sync.providerString
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_disconnected
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_failed
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_interrupted
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_refused
import com.pandulapeter.campfire.presentation.resources.metronome_stopped_silent
import com.pandulapeter.campfire.presentation.resources.import_failed
import com.pandulapeter.campfire.presentation.resources.import_files_not_read
import com.pandulapeter.campfire.presentation.resources.import_interrupted
import com.pandulapeter.campfire.presentation.resources.import_preview_imported
import com.pandulapeter.campfire.presentation.resources.import_converted
import com.pandulapeter.campfire.presentation.resources.import_details
import com.pandulapeter.campfire.presentation.resources.import_status_stopped
import com.pandulapeter.campfire.presentation.resources.import_waits_for_editor
import com.pandulapeter.campfire.presentation.resources.import_preview_already_there
import com.pandulapeter.campfire.presentation.resources.import_result_setlists_already_there
import com.pandulapeter.campfire.presentation.resources.import_result_files_restored
import com.pandulapeter.campfire.presentation.resources.import_result_songs_already_there
import com.pandulapeter.campfire.presentation.resources.import_result_nothing
import com.pandulapeter.campfire.presentation.resources.import_result_styles
import com.pandulapeter.campfire.presentation.resources.import_result_setlists
import com.pandulapeter.campfire.presentation.resources.import_result_skipped
import com.pandulapeter.campfire.presentation.resources.import_review_attachments_left_out
import com.pandulapeter.campfire.presentation.resources.import_review_images_left_out
import com.pandulapeter.campfire.presentation.resources.import_result_songs
import com.pandulapeter.campfire.presentation.resources.onboarding_clipboard_link_open
import com.pandulapeter.campfire.presentation.resources.onboarding_clipboard_link_question
import com.pandulapeter.campfire.presentation.resources.paste_clipboard_empty
import com.pandulapeter.campfire.presentation.resources.page_links_switched_off
import com.pandulapeter.campfire.presentation.resources.page_not_copied_yet
import com.pandulapeter.campfire.presentation.resources.paste_only_links
import com.pandulapeter.campfire.presentation.resources.paste_too_large
import com.pandulapeter.campfire.presentation.resources.shared_link_from_newer_version
import com.pandulapeter.campfire.presentation.resources.clipboard_not_campfire_link
import com.pandulapeter.campfire.presentation.resources.shared_link_not_imported
import com.pandulapeter.campfire.presentation.resources.share_authorization
import com.pandulapeter.campfire.presentation.resources.share_authorization_google_drive
import com.pandulapeter.campfire.presentation.resources.share_link_copied
import com.pandulapeter.campfire.presentation.resources.share_link_not_copied
import com.pandulapeter.campfire.presentation.resources.share_qr_code_saved
import com.pandulapeter.campfire.presentation.resources.share_drawings_failed
import com.pandulapeter.campfire.presentation.resources.share_network
import com.pandulapeter.campfire.presentation.resources.share_network_google_drive
import com.pandulapeter.campfire.presentation.resources.share_newer_version
import com.pandulapeter.campfire.presentation.resources.share_newer_version_google_drive
import com.pandulapeter.campfire.presentation.resources.share_remote_full
import com.pandulapeter.campfire.presentation.resources.share_remote_full_google_drive
import com.pandulapeter.campfire.presentation.resources.share_too_large_to_update
import com.pandulapeter.campfire.presentation.resources.share_scope_missing
import com.pandulapeter.campfire.presentation.resources.share_scope_missing_google_drive
import com.pandulapeter.campfire.presentation.resources.share_stop_all_failed
import com.pandulapeter.campfire.presentation.resources.share_stop_all_failed_network
import com.pandulapeter.campfire.presentation.resources.share_stop_all_failed_network_google_drive
import com.pandulapeter.campfire.presentation.resources.share_stop_failed
import com.pandulapeter.campfire.presentation.resources.share_stop_failed_network
import com.pandulapeter.campfire.presentation.resources.share_stop_failed_network_google_drive
import com.pandulapeter.campfire.presentation.resources.song_editor_draft_lost
import com.pandulapeter.campfire.presentation.resources.song_editor_backing_made
import com.pandulapeter.campfire.presentation.resources.song_editor_draft_restored
import com.pandulapeter.campfire.presentation.resources.song_editor_file_gone
import com.pandulapeter.campfire.presentation.resources.song_editor_untitled
import com.pandulapeter.campfire.presentation.resources.song_attachment_not_opened
import com.pandulapeter.campfire.presentation.resources.song_attachment_pick_lost
import com.pandulapeter.campfire.presentation.resources.song_attachment_refused_format
import com.pandulapeter.campfire.presentation.resources.song_attachment_refused_too_large
import com.pandulapeter.campfire.presentation.resources.song_image_refused_format
import com.pandulapeter.campfire.presentation.resources.song_image_refused_not_image
import com.pandulapeter.campfire.presentation.resources.song_image_converted
import com.pandulapeter.campfire.presentation.resources.picture_link_missing
import com.pandulapeter.campfire.presentation.resources.picture_link_not_picture
import com.pandulapeter.campfire.presentation.resources.picture_link_unreachable
import com.pandulapeter.campfire.presentation.resources.song_image_refused_too_large
import com.pandulapeter.campfire.presentation.resources.song_image_refused_too_large_to_read
import com.pandulapeter.campfire.presentation.resources.song_image_shrunk
import com.pandulapeter.campfire.presentation.resources.song_image_refused_too_many_pixels
import com.pandulapeter.campfire.presentation.resources.songs_paste_chordpro
import com.pandulapeter.campfire.presentation.resources.songs_paste_converted
import com.pandulapeter.campfire.presentation.resources.songs_paste_no_chords
import com.pandulapeter.campfire.presentation.resources.songs_paste_notation_without_chords
import com.pandulapeter.campfire.presentation.resources.song_editor_save_failed
import com.pandulapeter.campfire.presentation.resources.song_details_move_undo_gone
import com.pandulapeter.campfire.presentation.resources.song_details_song_file_not_written
import com.pandulapeter.campfire.presentation.resources.song_details_moved_to_file
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_delete_song_partly
import com.pandulapeter.campfire.presentation.resources.songs_selection_failed
import com.pandulapeter.campfire.presentation.resources.songs_update_file_name_partly
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_page_links
import com.pandulapeter.campfire.presentation.resources.settings_sync_move_note_failed
import com.pandulapeter.campfire.presentation.resources.settings_sync_reconnect_failed
import com.pandulapeter.campfire.presentation.resources.settings_sync_reconnect_failed_google_drive
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.library_newer_version
import com.pandulapeter.campfire.presentation.resources.setlists_break
import com.pandulapeter.campfire.presentation.resources.setlists_break_removed
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.updatePageUrl
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController

/**
 * The one line of text the app has to say after something it was asked to do has finished: the queue, composed once at
 * the root rather than inside a screen, because the screen an import was started from is often not the one the user is
 * looking at when it ends. It draws nothing itself; the [MessagesPresenter] of the place the user is looking at
 * ([MessagePlaces]) does.
 */
@Composable
fun Messages(
    places: MessagePlaces,
    messageSink: MessageSink,
    importController: ImportController,
    firstRunController: FirstRunController,
    sharedLinkFollowing: SharedLinkFollowing,
    followedLinksController: FollowedLinksController,
    urlOpener: (String) -> Unit,
) {
    // Only the head of the view model's queue is read: the text of a message can only be built in a composition
    // (string resources are composable), and two identical results in a row are still two messages - which is what
    // the numbering is for. Two failed exports are the same object, and an effect keyed on the message alone would not
    // restart for the second one: it would sit at the head of the queue forever, unshown, with everything after it
    // stuck behind it. A message that was on screen as the composition was recreated is shown again from the start,
    // since it was cut short.
    val queue by messageSink.messageQueue.collectAsStateWithLifecycle()
    val head = queue.firstOrNull()
    val text = messageText(head?.value)
    val importFinished = head?.value as? Message.ImportFinished
    val isClipboardLinkOffer = head?.value == Message.ClipboardLinkOffered
    val alreadyFollowed = head?.value as? Message.AlreadyFollowed
    val undo = when (val current = head?.value) {
        is Message.MovedToSongFile -> current.undo
        is Message.SongDeleted -> current.undo
        is Message.SetlistDeleted -> current.undo
        is Message.SetlistBreakRemoved -> current.undo
        else -> null
    }
    val midiNotReached = head?.value as? Message.MidiDevicesNotReached
    val updateUrl = if (head?.value == Message.NewerVersionNeeded) updatePageUrl(appBuild) else null
    val unfollowableKeys by sharedLinkFollowing.unfollowableKeys.collectAsStateWithLifecycle()
    val linkToFollow = (head?.value as? Message.AlreadyInLibrary)?.followableLink?.takeIf { FollowedName.keyOf(it) !in unfollowableKeys }
    val actionLabel = when {
        importFinished?.hasDetails == true -> stringResource(Res.string.import_details)
        isClipboardLinkOffer -> stringResource(Res.string.onboarding_clipboard_link_open)
        undo != null -> stringResource(Res.string.song_editor_undo)
        alreadyFollowed != null -> stringResource(Res.string.followed_save_copy)
        updateUrl != null -> stringResource(Res.string.app_update_update)
        midiNotReached != null && !midiNotReached.isRefused -> stringResource(if (midiNotReached.isAccessMissing) Res.string.midi_allow else Res.string.midi_send_again)
        else -> null
    }
    LaunchedEffect(head?.index) {
        if (head != null && linkToFollow != null) {
            // A question rather than a line with a button, which is gone before it is read.
            sharedLinkFollowing.askToFollowHeld(linkToFollow)
            messageSink.onMessageShown(head)
        } else if (head != null && text != null) {
            val result = places.showSnackbar(
                message = text,
                actionLabel = actionLabel,
                duration = messageDurationOf(text, isActedOn = actionLabel != null || head.value is Message.ClipboardRefused || head.value == Message.PageLinksSwitchedOff),
            )
            if (result == SnackbarResult.ActionPerformed) {
                when {
                    importFinished != null -> importController.openImportReport(importFinished.result)
                    isClipboardLinkOffer -> firstRunController.openClipboardLink()
                    undo != null -> undo()
                    alreadyFollowed != null -> followedLinksController.saveCopy(alreadyFollowed.key)
                    updateUrl != null -> urlOpener(updateUrl)
                    midiNotReached != null -> midiNotReached.sendAgain()
                }
            } else if (isClipboardLinkOffer) {
                // Let go, the offer is not kept for anything to read the clipboard later.
                firstRunController.dropClipboardLinkOffer()
            }
            messageSink.onMessageShown(head)
        }
    }
}

/** How long [text] stays: the longer time where it names or offers something to do ([isActedOn]), and where it is more than is read at a glance. */
internal fun messageDurationOf(text: String, isActedOn: Boolean) =
    if (isActedOn || '\n' in text || text.length > MAX_GLANCED_LENGTH) SnackbarDuration.Long else SnackbarDuration.Short

/** More characters than are read in the four seconds a short message stays. */
private const val MAX_GLANCED_LENGTH = 100

/** What [current] says, or null for no message; built here because string resources can only be read in a composition. */
@Composable
private fun messageText(current: Message?): String? =
    when (current) {
        is Message.ImportFinished -> listOfNotNull(
            if (current.result.isFailed) stringResource(Res.string.import_status_stopped) else null,
            if (current.result.failure == ImportResult.Failure.NO_SPACE) stringResource(Res.string.error_storage_full) else null,
            importCounts(current.result),
            if (current.result.convertedSongFileNames.isNotEmpty()) plainTextResource(Res.string.import_converted, current.result.convertedSongFileNames.size.grouped()) else null,
        ).joinToString("\n")

        Message.ImportFailed -> stringResource(Res.string.import_failed)
        Message.ImportWaitsForEditor -> stringResource(Res.string.import_waits_for_editor)
        Message.ImportInterrupted -> stringResource(Res.string.import_interrupted)
        Message.PreviewedSongImported -> stringResource(Res.string.import_preview_imported)
        is Message.AlreadyInLibrary -> stringResource(Res.string.import_preview_already_there)
        Message.FollowFailed -> stringResource(Res.string.followed_follow_failed)
        is Message.AlreadyFollowed -> stringResource(Res.string.followed_already)
        Message.ExportFailed -> stringResource(Res.string.export_failed)
        Message.PdfSaved -> stringResource(Res.string.export_pdf_saved)
        Message.StyleSaved -> stringResource(Res.string.backing_style_saved)
        Message.BackingNothingToPlay -> stringResource(Res.string.backing_nothing_to_play)
        Message.NothingToDrawOn -> stringResource(Res.string.drawing_nothing_here)
        Message.DrawingNotKept -> stringResource(Res.string.drawing_not_kept)
        is Message.MidiDevicesNotReached -> midiNotReachedText(current)
        Message.AudienceScreenGone -> stringResource(Res.string.audience_screen_gone)
        Message.AudienceWindowBlocked -> stringResource(Res.string.audience_window_blocked)
        Message.SongExported, Message.SongSaved -> stringResource(Res.string.export_song_saved)
        is Message.PageCropped -> current.cutAfterLines?.let { pluralTextResource(Res.plurals.song_editor_page_cut, it, it.grouped()) } ?: stringResource(Res.string.song_editor_page_cropped)
        Message.SongsExported -> stringResource(Res.string.export_songs_saved)
        Message.SetlistExported -> stringResource(Res.string.export_setlist_saved)
        Message.LibraryExported -> stringResource(Res.string.export_library_saved)
        Message.ProcessLogSaved -> stringResource(Res.string.export_log_saved)
        Message.ExportTooLargeToImport -> stringResource(Res.string.export_too_large_to_import)
        Message.LibraryTooLargeToExport -> stringResource(Res.string.export_library_too_large)
        is Message.ExportSkippedFiles -> pluralTextResource(
            Res.plurals.export_skipped_files,
            current.fileNames.size,
            current.fileNames.size.grouped(),
            namedFiles(current.fileNames),
        )

        Message.SaveFailed -> stringResource(Res.string.song_editor_save_failed)
        is Message.OtherVersionKept -> pluralTextResource(Res.plurals.both_versions_kept, 1, 1.grouped(), current.fileName)
        Message.EditorDraftLost -> stringResource(Res.string.song_editor_draft_lost)
        Message.EditorDraftRestored -> stringResource(Res.string.song_editor_draft_restored)
        Message.BackingMade -> stringResource(Res.string.song_editor_backing_made)
        Message.EditedSongFileGone -> stringResource(Res.string.song_editor_file_gone)
        Message.NewSongUntitled -> stringResource(Res.string.song_editor_untitled)
        // Lyrics alone may well come through the conversion unchanged, so the chords are asked about first.
        is Message.NewSongFromText -> stringResource(
            when {
                !current.hasChords && current.hasNotation -> Res.string.songs_paste_notation_without_chords
                !current.hasChords -> Res.string.songs_paste_no_chords
                current.isConverted -> Res.string.songs_paste_converted
                else -> Res.string.songs_paste_chordpro
            }
        )
        Message.OperationFailed -> stringResource(Res.string.error_operation_failed)
        is Message.MovedToSongFile -> stringResource(Res.string.song_details_moved_to_file)
        Message.MoveToSongFileUndoGone -> stringResource(Res.string.song_details_move_undo_gone)
        Message.SongFileNotWritten -> stringResource(Res.string.song_details_song_file_not_written)
        Message.StorageFull -> stringResource(Res.string.error_storage_full)
        is Message.ImageNotAdded -> stringResource(imageRefusalText(current.reason))
        Message.ImageCouldNotBeRead -> pluralTextResource(Res.plurals.import_files_not_read, 1, 1.grouped())
        Message.ImageTooLargeToRead -> stringResource(Res.string.song_image_refused_too_large_to_read)
        is Message.AttachmentNotAdded -> stringResource(
            if (current.reason == ImageRefusal.TOO_LARGE) Res.string.song_attachment_refused_too_large else Res.string.song_attachment_refused_format
        )
        Message.AttachmentNotOpened -> stringResource(Res.string.song_attachment_not_opened)
        Message.AttachmentPickLost -> stringResource(Res.string.song_attachment_pick_lost)
        Message.ImageShrunk -> stringResource(Res.string.song_image_shrunk)
        Message.ImageConverted -> stringResource(Res.string.song_image_converted)
        Message.PictureLinkMissing -> stringResource(Res.string.picture_link_missing)
        Message.PictureLinkNotPicture -> stringResource(Res.string.picture_link_not_picture)
        Message.PictureLinkUnreachable -> stringResource(Res.string.picture_link_unreachable)
        is Message.SongsNotUpdated -> pluralTextResource(Res.plurals.songs_selection_failed, current.count, current.count.grouped())
        Message.SongFileRenamedPartly -> stringResource(Res.string.songs_update_file_name_partly)
        is Message.SongDeleted -> when {
            !current.isKept -> textResource(Res.string.recently_deleted_not_kept, current.title)
            current.haveReferencesBeenRemoved -> textResource(Res.string.songs_song_deleted, current.title)
            else -> stringResource(Res.string.songs_delete_song_partly)
        }
        Message.SongRestoredPartly -> stringResource(Res.string.songs_restore_song_partly)
        is Message.SetlistDeleted -> textResource(if (current.isKept) Res.string.setlists_setlist_deleted else Res.string.recently_deleted_not_kept, current.title)
        is Message.SetlistBreakRemoved -> textResource(Res.string.setlists_break_removed, current.title.ifBlank { stringResource(Res.string.setlists_break) })
        Message.NewerVersionNeeded -> stringResource(Res.string.library_newer_version)
        is Message.LinkNotOpened -> textResource(Res.string.error_link_not_opened, current.url)
        is Message.MetronomeStopped -> stringResource(
            when (current.reason) {
                MetronomeStopReason.AUDIO_REFUSED -> Res.string.metronome_stopped_refused
                MetronomeStopReason.AUDIO_INTERRUPTED, MetronomeStopReason.PAUSED_REMOTELY -> Res.string.metronome_stopped_interrupted
                MetronomeStopReason.OUTPUT_DISCONNECTED -> Res.string.metronome_stopped_disconnected
                MetronomeStopReason.OUTPUT_FAILED -> Res.string.metronome_stopped_failed
            }
        )
        Message.SilentMetronomeStopped -> stringResource(Res.string.metronome_stopped_silent)
        Message.ClipboardEmpty -> stringResource(Res.string.paste_clipboard_empty)
        is Message.ClipboardRefused -> stringResource(current.text)
        Message.PastedOnlyLinks -> stringResource(Res.string.paste_only_links)
        Message.PageLinksSwitchedOff -> pageLinksSwitchedOffText()
        Message.PastedTextTooLarge -> stringResource(Res.string.paste_too_large)
        Message.SharedLinkNotImported -> stringResource(Res.string.shared_link_not_imported)
        Message.PageNotCopiedYet -> stringResource(Res.string.page_not_copied_yet)
        Message.SharedLinkFromNewerVersion -> stringResource(Res.string.shared_link_from_newer_version)
        Message.LinkCopied -> stringResource(Res.string.share_link_copied)
        Message.LinkNotCopied -> stringResource(Res.string.share_link_not_copied)
        Message.QrCodeSaved -> stringResource(Res.string.share_qr_code_saved)
        is Message.StopSharingFailed -> stringResource(stopSharingFailureText(current.reason, current.provider, isEverything = false))
        is Message.ShareDrawingsFailed -> stringResource(shareDrawingsFailureText(current.reason, current.provider))
        is Message.StopSharingEverythingFailed -> stringResource(stopSharingFailureText(current.reason, current.provider, isEverything = true))
        Message.ClipboardLinkOffered -> stringResource(Res.string.onboarding_clipboard_link_question)
        Message.ClipboardNotCampfireLink -> stringResource(Res.string.clipboard_not_campfire_link)
        is Message.ReconnectFailed -> stringResource(
            providerString(current.provider, Res.string.settings_sync_reconnect_failed, Res.string.settings_sync_reconnect_failed_google_drive),
        )
        Message.LibraryMovedNoteFailed -> stringResource(Res.string.settings_sync_move_note_failed)
        null -> null
    }

/**
 * What a stop of sharing that failed says, one link's or [isEverything]'s. A connection without the permission to make
 * links, or one the service no longer takes, is told as Share tells it, since connecting again is what lets a stop
 * through too.
 */
private fun stopSharingFailureText(reason: SharingFailure, provider: SyncProviderId?, isEverything: Boolean) = when (reason) {
    SharingFailure.NETWORK -> if (isEverything) {
        providerString(provider, Res.string.share_stop_all_failed_network, Res.string.share_stop_all_failed_network_google_drive)
    } else {
        providerString(provider, Res.string.share_stop_failed_network, Res.string.share_stop_failed_network_google_drive)
    }
    SharingFailure.SCOPE_MISSING -> providerString(provider, Res.string.share_scope_missing, Res.string.share_scope_missing_google_drive)
    SharingFailure.AUTHORIZATION -> providerString(provider, Res.string.share_authorization, Res.string.share_authorization_google_drive)
    else -> if (isEverything) Res.string.share_stop_all_failed else Res.string.share_stop_failed
}

private fun imageRefusalText(reason: ImageRefusal) = when (reason) {
    ImageRefusal.TOO_LARGE -> Res.string.song_image_refused_too_large
    ImageRefusal.TOO_MANY_PIXELS -> Res.string.song_image_refused_too_many_pixels
    ImageRefusal.UNSUPPORTED_FORMAT -> Res.string.song_image_refused_format
    ImageRefusal.NOT_AN_IMAGE -> Res.string.song_image_refused_not_image
}

/** What a change of a share's drawings that failed says: why, where Share has words for it. */
private fun shareDrawingsFailureText(reason: SharingFailure, provider: SyncProviderId?) = when (reason) {
    SharingFailure.NETWORK -> providerString(provider, Res.string.share_network, Res.string.share_network_google_drive)
    SharingFailure.SCOPE_MISSING -> providerString(provider, Res.string.share_scope_missing, Res.string.share_scope_missing_google_drive)
    SharingFailure.AUTHORIZATION -> providerString(provider, Res.string.share_authorization, Res.string.share_authorization_google_drive)
    SharingFailure.REMOTE_STORAGE_FULL -> providerString(provider, Res.string.share_remote_full, Res.string.share_remote_full_google_drive)
    SharingFailure.NEWER_VERSION -> providerString(provider, Res.string.share_newer_version, Res.string.share_newer_version_google_drive)
    SharingFailure.TOO_LARGE -> Res.string.share_too_large_to_update
    else -> Res.string.share_drawings_failed
}

/** The counts of an import that are not zero, so that a batch of new songs is not read out next to a row of nothing. */
@Composable
private fun importCounts(result: ImportResult) = listOf(
    Res.plurals.import_result_songs to result.importedSongFileNames.size,
    Res.plurals.import_result_setlists to result.importedSetlistFileNames.size,
    Res.plurals.import_result_styles to result.importedStyleFileNames.size,
    // One list holds both, and a bare count beside "1 setlist imported" would read as that many setlists.
    Res.plurals.import_result_files_restored to result.restoredFileCount,
    Res.plurals.import_result_songs_already_there to result.duplicateFileNames.count { !LibraryFiles.isSetlistFileName(it) && !LibraryFiles.isStyleFileName(it) },
    Res.plurals.import_result_setlists_already_there to result.duplicateFileNames.count(LibraryFiles::isSetlistFileName),
    Res.plurals.import_result_skipped to result.skippedFiles.count { it.reason in PLAINLY_SKIPPED },
    Res.plurals.import_review_images_left_out to result.songsWithFilesLeftOut.sumOf { it.pictureCount },
    Res.plurals.import_review_attachments_left_out to result.songsWithFilesLeftOut.sumOf { it.attachmentCount },
).filter { (_, count) -> count > 0 }
    .map { (resource, count) -> pluralTextResource(resource, count, count.grouped()) }
    .ifEmpty { listOf(stringResource(Res.string.import_result_nothing)) }
    .joinIsolated(" · ")

/** Names the switch and where it is by their own labels, so the sentence cannot drift from what Settings shows. */
@Composable
private fun pageLinksSwitchedOffText() = textResource(
    Res.string.page_links_switched_off,
    stringResource(Res.string.settings_page_links),
    stringResource(Res.string.settings),
    stringResource(Res.string.settings_features),
)

/** The reasons a file is left out for that [importCounts] counts as skipped. */
private val PLAINLY_SKIPPED = setOf(SkippedFile.Reason.UNSUPPORTED, SkippedFile.Reason.UNREADABLE_FILE, SkippedFile.Reason.NEWER_VERSION)
